package com.music.cue.org.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.music.cue.org.MainActivity
import com.music.cue.org.R
import com.music.cue.org.utils.AppSettings
import com.music.cue.org.utils.OutputPrecision
import com.music.cue.org.utils.UserPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var currentPlayer: ExoPlayer? = null
    private var audioController: PlaybackAudioController? = null
    private val balanceProcessor = StereoBalanceAudioProcessor()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var userPrefs: UserPrefs
    private lateinit var rawPrefs: SharedPreferences
    private var currentSettings: AppSettings = AppSettings()
    private var userExplicitlyPaused: Boolean = false
    private var isFadingVolume: Boolean = false
    private var fadeJob: Job? = null
    private var crossfadeMonitorJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var stopAfterCurrentTrack: Boolean = false
    private var lastUsbDeviceKey: String? = null

    // Seek timing & crossfade safety state
    private var lastSeekStartMs: Long = 0L
    private var allowTrackIntroFadeIn: Boolean = false

    private val prefsChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != null && key.startsWith("r6_")) {
            serviceScope.launch {
                val updated = userPrefs.getAppSettings()
                if (updated != currentSettings) {
                    applySettingsLive(updated)
                }
            }
        }
    }

    private fun playbackStateName(state: Int): String = when (state) {
        Player.STATE_IDLE -> "STATE_IDLE"
        Player.STATE_BUFFERING -> "STATE_BUFFERING"
        Player.STATE_READY -> "STATE_READY"
        Player.STATE_ENDED -> "STATE_ENDED"
        else -> "STATE_$state"
    }

    private val isDebuggableBuild: Boolean
        get() = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private fun logSeekState(event: String, player: ExoPlayer?) {
        if (!isDebuggableBuild || player == null) return
        val now = SystemClock.elapsedRealtime()
        val delta = if (lastSeekStartMs > 0L) "+${now - lastSeekStartMs}ms" else "n/a"
        val title = player.mediaMetadata.title?.toString().orEmpty()
        Log.d(
            SEEK_LOG_TAG,
            "$event t=$now delta=$delta state=${playbackStateName(player.playbackState)} " +
                "pwr=${player.playWhenReady} playing=${player.isPlaying} " +
                "supp=${player.playbackSuppressionReason} session=${player.audioSessionId} " +
                "pos=${player.currentPosition} title=\"$title\""
        )
    }

    private val seekAnalyticsListener = object : AnalyticsListener {
        override fun onAudioUnderrun(
            eventTime: AnalyticsListener.EventTime,
            bufferSize: Int,
            bufferSizeMs: Long,
            elapsedSinceLastFeedMs: Long
        ) {
            if (!isDebuggableBuild) return
            Log.d(
                SEEK_LOG_TAG,
                "AUDIO_UNDERRUN t=${SystemClock.elapsedRealtime()} bufBytes=$bufferSize " +
                    "bufMs=$bufferSizeMs sinceFeedMs=$elapsedSinceLastFeedMs"
            )
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (isDebuggableBuild) {
                Log.d(SEEK_LOG_TAG, "AUDIO_SESSION_CHANGED session=$audioSessionId")
            }
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                audioController?.rebindEffects(audioSessionId)
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            logSeekState("onPlayWhenReadyChanged(reason=$reason)", currentPlayer)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            logSeekState("onIsPlayingChanged($isPlaying)", currentPlayer)
            if (isPlaying) {
                userExplicitlyPaused = false
                if (!isFadingVolume) {
                    currentPlayer?.volume = baseVolumeScale()
                }
                if (lastSeekStartMs > 0L) {
                    lastSeekStartMs = 0L
                }
                startCrossfadeMonitor()
            } else {
                crossfadeMonitorJob?.cancel()
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                lastSeekStartMs = SystemClock.elapsedRealtime()
                allowTrackIntroFadeIn = false
                // Ensure manual seek never stays ducked by crossfade or pause fade
                cancelFadeAndRestoreVolume()
                logSeekState(
                    "onPositionDiscontinuity(SEEK ${oldPosition.positionMs}->${newPosition.positionMs})",
                    currentPlayer
                )
            }
        }

        override fun onAudioAttributesChanged(audioAttributes: AudioAttributes) {
            if (isDebuggableBuild) {
                Log.d(
                    SEEK_LOG_TAG,
                    "AUDIO_ATTRS_CHANGED usage=${audioAttributes.usage} contentType=${audioAttributes.contentType}"
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (stopAfterCurrentTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                stopAfterCurrentTrack = false
                PlaybackEngineState.updateStopAfterCurrentTrack(false)
                cancelFadeAndRestoreVolume()
                currentPlayer?.pause()
                userExplicitlyPaused = true
                return
            }
            // Immediately restore full volume on track change
            cancelFadeAndRestoreVolume()
            allowTrackIntroFadeIn = (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
            val fmt = currentPlayer?.audioFormat
            audioController?.updateDecodedFormat(fmt)
            updateBalanceBypass()
            logSeekState("onMediaItemTransition(reason=$reason)", currentPlayer)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            logSeekState("onPlaybackStateChanged(${playbackStateName(playbackState)})", currentPlayer)
            if (playbackState == Player.STATE_READY) {
                audioController?.updateDecodedFormat(currentPlayer?.audioFormat)
            } else if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
                audioController?.clearPreferredMixerAttributesSafe()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (isDebuggableBuild) {
                Log.w(SEEK_LOG_TAG, "onPlayerError code=${error.errorCodeName}", error)
            }
            // If 32-bit float AudioTrack init fails, gracefully fall back to 16-bit PCM.
            if (currentSettings.outputPrecision == OutputPrecision.FLOAT_32) {
                val fallback = currentSettings.copy(outputPrecision = OutputPrecision.PCM_16)
                currentSettings = fallback
                userPrefs.saveAppSettings(fallback)
                audioController?.updateDecodedFormat(
                    format = currentPlayer?.audioFormat,
                    floatFallbackNote = "fallback to 16-bit"
                )
                rebuildPlayer(fallback)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        userPrefs = UserPrefs(this)
        rawPrefs = getSharedPreferences("cue_prefs", Context.MODE_PRIVATE)
        rawPrefs.registerOnSharedPreferenceChangeListener(prefsChangeListener)
        currentSettings = userPrefs.getAppSettings()

        ensurePlaybackNotificationChannel()
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_music)
            }
        setMediaNotificationProvider(notificationProvider)

        audioController = PlaybackAudioController(
            context = this,
            onPreferredDeviceChanged = { usb ->
                runCatching {
                    currentPlayer?.setPreferredAudioDevice(usb)
                }
            },
            onBluetoothConnectedForAutoPlay = {
                if (!userExplicitlyPaused && currentPlayer?.isPlaying == false &&
                    (currentPlayer?.mediaItemCount ?: 0) > 0
                ) {
                    cancelFadeAndRestoreVolume()
                    currentPlayer?.play()
                }
            },
            onRouteChanged = {
                syncUsbDacVolumeMemory()
                updateBalanceBypass()
                audioController?.applySettings(
                    currentSettings,
                    currentPlayer?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET
                )
            },
            onBaseVolumeChanged = { scale ->
                if (!isFadingVolume) {
                    currentPlayer?.volume = scale.coerceIn(0f, 1f)
                }
            }
        ).also { it.start() }

        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val player = buildPlayer(currentSettings)
        currentPlayer = player
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
        audioController?.applySettings(currentSettings, player.audioSessionId)
        updateBalanceBypass()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = currentPlayer
        val keepAlive = player != null &&
            player.playWhenReady &&
            player.playbackState != Player.STATE_IDLE &&
            player.playbackState != Player.STATE_ENDED
        if (!keepAlive) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        runCatching { rawPrefs.unregisterOnSharedPreferenceChangeListener(prefsChangeListener) }
        fadeJob?.cancel()
        crossfadeMonitorJob?.cancel()
        sleepTimerJob?.cancel()
        serviceScope.cancel()
        audioController?.stop()
        audioController = null
        mediaSession?.run {
            (player as? ExoPlayer)?.removeAnalyticsListener(seekAnalyticsListener)
            player.removeListener(playerListener)
            player.release()
            release()
            mediaSession = null
        }
        currentPlayer = null
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    private fun ensurePlaybackNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            // Only create on fresh installs; never override user channel state.
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Now Playing",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Playback controls and status"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun applySettingsLive(newSettings: AppSettings) {
        val old = currentSettings
        currentSettings = newSettings

        val needsRebuild = old.outputPrecision != newSettings.outputPrecision ||
            old.smartTrackBuffering != newSettings.smartTrackBuffering

        if (needsRebuild) {
            rebuildPlayer(newSettings)
        } else {
            currentPlayer?.let { player ->
                runCatching {
                    player.skipSilenceEnabled = newSettings.skipSilence
                    player.playbackParameters = PlaybackParameters(newSettings.playbackSpeed.coerceIn(0.5f, 2.0f))
                }
                player.setAudioAttributes(buildMedia3AudioAttributes(newSettings), true)
            }
            PlaybackEngineState.updatePlaybackSpeed(newSettings.playbackSpeed)
            audioController?.applySettings(
                newSettings,
                currentPlayer?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET
            )
            updateBalanceBypass()
            if (newSettings.crossfadeSeconds > 0 && currentPlayer?.isPlaying == true) {
                startCrossfadeMonitor()
            } else {
                crossfadeMonitorJob?.cancel()
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        currentSettings = currentSettings.copy(playbackSpeed = clamped)
        userPrefs.saveAppSettings(currentSettings)
        currentPlayer?.let { player ->
            runCatching { player.playbackParameters = PlaybackParameters(clamped) }
        }
        PlaybackEngineState.updatePlaybackSpeed(clamped)
    }

    fun startSleepTimerMinutes(minutes: Int) {
        val totalSec = (minutes.coerceIn(1, 240)) * 60
        sleepTimerJob?.cancel()
        stopAfterCurrentTrack = false
        PlaybackEngineState.updateStopAfterCurrentTrack(false)
        PlaybackEngineState.updateSleepTimerRemaining(totalSec)

        sleepTimerJob = serviceScope.launch {
            var remaining = totalSec
            val fadeStartSec = 30
            while (remaining > 0) {
                PlaybackEngineState.updateSleepTimerRemaining(remaining)
                val player = currentPlayer
                if (player != null && remaining <= fadeStartSec && player.isPlaying) {
                    isFadingVolume = true
                    val frac = (remaining.toFloat() / fadeStartSec.toFloat()).coerceIn(0f, 1f)
                    player.volume = (baseVolumeScale() * frac).coerceIn(0f, 1f)
                }
                delay(1_000L)
                remaining--
            }
            PlaybackEngineState.updateSleepTimerRemaining(null)
            isFadingVolume = false
            currentPlayer?.let { player ->
                player.pause()
                player.volume = baseVolumeScale()
            }
            userExplicitlyPaused = true
        }
    }

    fun setStopAfterCurrentTrack(enabled: Boolean) {
        if (enabled) {
            cancelSleepTimer()
        }
        stopAfterCurrentTrack = enabled
        PlaybackEngineState.updateStopAfterCurrentTrack(enabled)
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        stopAfterCurrentTrack = false
        PlaybackEngineState.updateSleepTimerRemaining(null)
        PlaybackEngineState.updateStopAfterCurrentTrack(false)
        cancelFadeAndRestoreVolume()
    }

    private fun syncUsbDacVolumeMemory() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return
        val isFixed = runCatching { am.isVolumeFixed }.getOrDefault(false)
        if (isFixed || audioController?.isBitPerfectCurrentlyActive() == true) return
        val route = PlaybackEngineState.outputRouteStatus.value
        val currentUsbKey = if (route.isUsbDevice) route.activeDeviceName.takeIf { it.isNotBlank() } else null
        val previousUsbKey = lastUsbDeviceKey
        if (previousUsbKey != null && previousUsbKey != currentUsbKey) {
            runCatching {
                val vol = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
                userPrefs.saveUsbDacVolume(previousUsbKey, vol)
            }
        }
        if (currentUsbKey != null && currentUsbKey != previousUsbKey) {
            val saved = userPrefs.getUsbDacVolume(currentUsbKey)
            if (saved != null) {
                runCatching {
                    val maxVol = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                    am.setStreamVolume(
                        android.media.AudioManager.STREAM_MUSIC,
                        saved.coerceIn(0, maxVol),
                        0
                    )
                }
            }
        }
        lastUsbDeviceKey = currentUsbKey
    }

    private fun baseVolumeScale(): Float =
        (audioController?.baseVolumeScale() ?: 1f).coerceIn(0f, 1f)

    fun updateTrackReplayGain(gainDb: Double?, peak: Double?, source: String?) {
        audioController?.updateTrackReplayGain(gainDb, peak, source)
        if (!isFadingVolume) {
            currentPlayer?.volume = baseVolumeScale()
        }
    }

    /** Refreshes live ExoPlayer telemetry snapshot on demand (called only when Stats sheet opens). */
    fun publishTelemetry() {
        val player = currentPlayer ?: return
        val controller = audioController ?: return
        val buffered = (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)
        PlaybackEngineState.updateTelemetry(controller.snapshotTelemetry(buffered))
    }

    /** Toggles ExoPlayer scrubbing mode cleanly during scrubber drags without calling prepare(). */
    fun setScrubbingModeEnabled(enabled: Boolean) {
        runCatching {
            currentPlayer?.setScrubbingModeEnabled(enabled)
        }
    }

    /**
     * Handles pause with optional snappy volume fade-out (~1-2s).
     * Never forces a long freeze; restores ReplayGain base volume immediately on resume.
     */
    fun pauseWithOptionalFade() {
        val player = currentPlayer ?: return
        userExplicitlyPaused = true
        if (!currentSettings.fadeOutBeforePause || !player.isPlaying) {
            cancelFadeAndRestoreVolume()
            player.pause()
            return
        }
        fadeJob?.cancel()
        isFadingVolume = true
        val durationMs = currentSettings.fadeOutDurationMs.coerceIn(500, 3000)
        val steps = 16
        val stepDelay = (durationMs / steps).toLong().coerceAtLeast(25L)
        val startVol = player.volume
        fadeJob = serviceScope.launch {
            for (i in 1..steps) {
                val frac = 1f - (i.toFloat() / steps.toFloat())
                player.volume = (startVol * frac).coerceIn(0f, 1f)
                delay(stepDelay)
            }
            player.pause()
            player.volume = baseVolumeScale()
            isFadingVolume = false
        }
    }

    fun resumeImmediately() {
        userExplicitlyPaused = false
        cancelFadeAndRestoreVolume()
        currentPlayer?.play()
    }

    private fun cancelFadeAndRestoreVolume() {
        fadeJob?.cancel()
        fadeJob = null
        isFadingVolume = false
        currentPlayer?.volume = baseVolumeScale()
    }

    private fun updateBalanceBypass() {
        balanceProcessor.balance = currentSettings.channelBalance
        balanceProcessor.bypass =
            currentSettings.outputPrecision == OutputPrecision.FLOAT_32 ||
                (audioController?.isBitPerfectCurrentlyActive() == true)
    }

    private fun startCrossfadeMonitor() {
        crossfadeMonitorJob?.cancel()
        val fadeSec = currentSettings.crossfadeSeconds
        if (fadeSec <= 0 || audioController?.isBitPerfectCurrentlyActive() == true) return

        crossfadeMonitorJob = serviceScope.launch {
            while (true) {
                val player = currentPlayer ?: break
                if (!player.isPlaying) break
                val dur = player.duration
                val pos = player.currentPosition
                val fadeMs = fadeSec * 1000L
                val baseVol = baseVolumeScale()
                val recentlySeeked = lastSeekStartMs > 0L || !allowTrackIntroFadeIn
                if (dur > fadeMs * 2L && pos > 0L) {
                    val remaining = dur - pos
                    if (remaining in 1..fadeMs && player.hasNextMediaItem() && lastSeekStartMs == 0L) {
                        val frac = (remaining.toFloat() / fadeMs.toFloat()).coerceIn(0.08f, 1f)
                        if (!isFadingVolume) {
                            player.volume = (baseVol * frac).coerceIn(0f, 1f)
                        }
                    } else if (!recentlySeeked && pos < fadeMs && !isFadingVolume) {
                        val frac = (pos.toFloat() / fadeMs.toFloat()).coerceIn(0.15f, 1f)
                        player.volume = (baseVol * frac).coerceIn(0f, 1f)
                    } else if (!isFadingVolume && player.volume != baseVol) {
                        player.volume = baseVol
                        if (pos >= fadeMs) {
                            allowTrackIntroFadeIn = false
                        }
                    }
                }
                delay(120L)
            }
        }
    }

    private fun buildMedia3AudioAttributes(settings: AppSettings): AudioAttributes {
        val builder = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            val behavior = if (settings.spatialAudio) {
                C.SPATIALIZATION_BEHAVIOR_AUTO
            } else {
                C.SPATIALIZATION_BEHAVIOR_NEVER
            }
            builder.setSpatializationBehavior(behavior)
        }
        return builder.build()
    }

    private fun buildPlayer(settings: AppSettings): ExoPlayer {
        val enableFloat = settings.outputPrecision == OutputPrecision.FLOAT_32
        val bufferSizeProvider = DefaultAudioTrackBufferSizeProvider.Builder()
            .setMinPcmBufferDurationUs(250_000)
            .setMaxPcmBufferDurationUs(750_000)
            .build()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloat)
                    .setAudioTrackBufferSizeProvider(bufferSizeProvider)
                    .setAudioProcessors(arrayOf(balanceProcessor))
                    .build()
            }
        }

        // Fast local-file seek thresholds even when smartTrackBuffering is enabled.
        val loadControl = if (settings.smartTrackBuffering) {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 15_000,
                    /* maxBufferMs = */ 60_000,
                    /* bufferForPlaybackMs = */ 350,
                    /* bufferForPlaybackAfterRebufferMs = */ 500
                )
                .setBackBuffer(/* backBufferDurationMs = */ 30_000, /* retainBackBufferFromKeyframe = */ true)
                .build()
        } else {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 5_000,
                    /* maxBufferMs = */ 20_000,
                    /* bufferForPlaybackMs = */ 350,
                    /* bufferForPlaybackAfterRebufferMs = */ 500
                )
                .setBackBuffer(/* backBufferDurationMs = */ 15_000, /* retainBackBufferFromKeyframe = */ true)
                .build()
        }

        val player: ExoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(buildMedia3AudioAttributes(settings), true)
            .build()
        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        player.skipSilenceEnabled = settings.skipSilence
        runCatching { player.playbackParameters = PlaybackParameters(settings.playbackSpeed.coerceIn(0.5f, 2.0f)) }
        PlaybackEngineState.updatePlaybackSpeed(settings.playbackSpeed)
        player.addListener(playerListener)
        player.addAnalyticsListener(seekAnalyticsListener)
        return player
    }

    private fun rebuildPlayer(settings: AppSettings) {
        val oldPlayer = currentPlayer ?: return
        val session = mediaSession ?: return

        val itemCount = oldPlayer.mediaItemCount
        val items = List(itemCount) { i -> oldPlayer.getMediaItemAt(i) }
        val index = oldPlayer.currentMediaItemIndex.coerceAtLeast(0)
        val pos = oldPlayer.currentPosition.coerceAtLeast(0L)
        val shuffle = oldPlayer.shuffleModeEnabled
        val repeat = oldPlayer.repeatMode
        val playWhenReady = oldPlayer.playWhenReady
        val vol = oldPlayer.volume

        val newPlayer = buildPlayer(settings)
        newPlayer.shuffleModeEnabled = shuffle
        newPlayer.repeatMode = repeat
        newPlayer.volume = vol
        if (items.isNotEmpty()) {
            newPlayer.setMediaItems(items, index.coerceIn(0, items.lastIndex), pos)
            newPlayer.prepare()
            newPlayer.playWhenReady = playWhenReady
        }

        oldPlayer.removeAnalyticsListener(seekAnalyticsListener)
        oldPlayer.removeListener(playerListener)
        session.player = newPlayer
        currentPlayer = newPlayer

        val newSessionId = newPlayer.audioSessionId
        if (newSessionId != C.AUDIO_SESSION_ID_UNSET && newSessionId > 0) {
            audioController?.rebindEffects(newSessionId)
        }
        audioController?.applySettings(settings, newSessionId)
        updateBalanceBypass()

        oldPlayer.release()
    }

    companion object {
        const val CHANNEL_ID = "cue_playback"
        private const val SEEK_LOG_TAG = "SeekPerf"

        @Volatile
        var instance: PlaybackService? = null
            private set
    }
}
