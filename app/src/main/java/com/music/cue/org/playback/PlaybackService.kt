package com.music.cue.org.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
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

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                audioController?.rebindEffects(audioSessionId)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                userExplicitlyPaused = false
                if (!isFadingVolume) {
                    currentPlayer?.volume = 1f
                }
                startCrossfadeMonitor()
            } else {
                crossfadeMonitorJob?.cancel()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // Immediately restore full volume on track change
            cancelFadeAndRestoreVolume()
            val fmt = currentPlayer?.audioFormat
            audioController?.updateDecodedFormat(fmt)
            updateBalanceBypass()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                audioController?.updateDecodedFormat(currentPlayer?.audioFormat)
            } else if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
                audioController?.clearPreferredMixerAttributesSafe()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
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
                updateBalanceBypass()
                audioController?.applySettings(
                    currentSettings,
                    currentPlayer?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET
                )
            }
        ).also { it.start() }

        val player = buildPlayer(currentSettings)
        currentPlayer = player
        mediaSession = MediaSession.Builder(this, player).build()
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
        serviceScope.cancel()
        audioController?.stop()
        audioController = null
        mediaSession?.run {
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
                }
                player.setAudioAttributes(buildMedia3AudioAttributes(newSettings), true)
            }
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

    /**
     * Handles pause with optional snappy volume fade-out (~1-2s).
     * Never forces a long freeze; restores volume immediately on resume.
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
            player.volume = 1f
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
        currentPlayer?.volume = 1f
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
                if (dur > fadeMs * 2L && pos > 0L) {
                    val remaining = dur - pos
                    if (remaining in 1..fadeMs && player.hasNextMediaItem()) {
                        val frac = (remaining.toFloat() / fadeMs.toFloat()).coerceIn(0.08f, 1f)
                        if (!isFadingVolume) {
                            player.volume = frac
                        }
                    } else if (pos < fadeMs && !isFadingVolume) {
                        val frac = (pos.toFloat() / fadeMs.toFloat()).coerceIn(0.15f, 1f)
                        player.volume = frac
                    } else if (!isFadingVolume && player.volume != 1f) {
                        player.volume = 1f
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
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloat)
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
        player.addListener(playerListener)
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

        @Volatile
        var instance: PlaybackService? = null
            private set
    }
}
