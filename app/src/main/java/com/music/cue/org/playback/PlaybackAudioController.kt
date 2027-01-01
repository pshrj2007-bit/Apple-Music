package com.music.cue.org.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.media.Spatializer
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.music.cue.org.utils.AppSettings
import com.music.cue.org.utils.BitPerfectStatus
import com.music.cue.org.utils.EqBandCenterFreqHz
import com.music.cue.org.utils.OutputPrecision
import com.music.cue.org.utils.OutputRouteStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Shared in-process state bridge between PlaybackService and UI/ViewModel
 * for live audio engine status and route updates.
 */
object PlaybackEngineState {
    private val _bitPerfectStatus = MutableStateFlow(BitPerfectStatus())
    val bitPerfectStatus: StateFlow<BitPerfectStatus> = _bitPerfectStatus.asStateFlow()

    private val _outputRouteStatus = MutableStateFlow(OutputRouteStatus())
    val outputRouteStatus: StateFlow<OutputRouteStatus> = _outputRouteStatus.asStateFlow()

    internal fun updateBitPerfect(status: BitPerfectStatus) {
        _bitPerfectStatus.value = status
    }

    internal fun updateOutputRoute(status: OutputRouteStatus) {
        _outputRouteStatus.value = status
    }
}

/**
 * Lightweight custom BaseAudioProcessor for honest Left/Right stereo balance.
 * Processes PCM 16-bit stereo samples only when neither 32-bit float nor
 * bit-perfect mode is active.
 */
@OptIn(UnstableApi::class)
class StereoBalanceAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var balance: Float = 0f // -1f (full left) .. 0f (center) .. +1f (full right)

    @Volatile
    var bypass: Boolean = false

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount == 2) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val b = balance.coerceIn(-1f, 1f)

        if (bypass || b == 0f) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val leftGain = if (b > 0f) (1f - b).coerceIn(0f, 1f) else 1f
        val rightGain = if (b < 0f) (1f + b).coerceIn(0f, 1f) else 1f

        val src = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        val dst = outputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        while (src.remaining() >= 4) {
            val l = (src.short * leftGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            val r = (src.short * rightGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            dst.putShort(l.toShort())
            dst.putShort(r.toShort())
        }
        while (src.hasRemaining()) {
            dst.put(src.get())
        }
        outputBuffer.flip()
    }
}

/**
 * Manages audio routing, USB DAC preference, API 34+ bit-perfect mixer requests,
 * DynamicsProcessing (API 28+) / Equalizer (API 24-27), LoudnessEnhancer,
 * Spatializer capability checks (API 32+), and BT A2DP connect callbacks.
 */
class PlaybackAudioController(
    context: Context,
    private val onPreferredDeviceChanged: (AudioDeviceInfo?) -> Unit,
    private val onBluetoothConnectedForAutoPlay: () -> Unit,
    private val onRouteChanged: () -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var activeSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private var lastAppliedMixerDevice: AudioDeviceInfo? = null
    private var activeSettings: AppSettings = AppSettings()
    private var lastDecodedFormat: Format? = null
    private var lastFloatFallbackNote: String? = null
    private var isBitPerfectActive: Boolean = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            val hasBt = addedDevices.any {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
            refreshRouteAndBitPerfect(activeSettings)
            onRouteChanged()
            if (hasBt && activeSettings.autoPlayOnBluetoothConnect) {
                // Safe without BLUETOOTH_CONNECT: AudioDeviceCallback uses audio framework routing only.
                onBluetoothConnectedForAutoPlay()
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            val removedUsb = removedDevices.any {
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            if (removedUsb) {
                clearPreferredMixerAttributesSafe()
            }
            refreshRouteAndBitPerfect(activeSettings)
            onRouteChanged()
        }
    }

    fun start() {
        runCatching {
            audioManager.registerAudioDeviceCallback(deviceCallback, null)
        }
        refreshRouteAndBitPerfect(activeSettings)
    }

    fun stop() {
        runCatching {
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
        }
        clearPreferredMixerAttributesSafe()
        releaseEffects()
    }

    fun isBitPerfectCurrentlyActive(): Boolean = isBitPerfectActive

    fun updateDecodedFormat(format: Format?, floatFallbackNote: String? = null) {
        lastDecodedFormat = format
        lastFloatFallbackNote = floatFallbackNote
        refreshRouteAndBitPerfect(activeSettings)
    }

    fun applySettings(settings: AppSettings, sessionId: Int = activeSessionId) {
        activeSettings = settings
        if (sessionId != activeSessionId && sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId > 0) {
            rebindEffects(sessionId)
        } else if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) {
            activeSessionId = sessionId
        }
        refreshRouteAndBitPerfect(settings)
        applyEffects(settings)
    }

    fun rebindEffects(sessionId: Int) {
        releaseEffects()
        activeSessionId = sessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        applyEffects(activeSettings)
    }

    private fun refreshRouteAndBitPerfect(settings: AppSettings) {
        val outputs = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrDefault(emptyArray())

        val usbDevice = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val btDevice = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        val wiredDevice = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }
        val speakerDevice = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        }

        val activeDevice = when {
            settings.preferUsbDac && usbDevice != null -> usbDevice
            usbDevice != null -> usbDevice
            btDevice != null -> btDevice
            wiredDevice != null -> wiredDevice
            speakerDevice != null -> speakerDevice
            else -> outputs.firstOrNull()
        }

        onPreferredDeviceChanged(if (settings.preferUsbDac) usbDevice else null)

        val deviceName = when (activeDevice?.type) {
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET ->
                activeDevice.productName?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: "USB Audio DAC"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO ->
                activeDevice.productName?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: "Bluetooth Audio"
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES ->
                activeDevice.productName?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: "Wired Headphones"
            else -> "Phone speaker"
        }

        val isUsb = activeDevice?.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            activeDevice?.type == AudioDeviceInfo.TYPE_USB_HEADSET
        val isSpeaker = activeDevice == null || activeDevice.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER

        val sampleRate = lastDecodedFormat?.sampleRate?.takeIf { it > 0 } ?: 48000
        val encodingLabel = when {
            settings.outputPrecision == OutputPrecision.FLOAT_32 && lastFloatFallbackNote == null -> "PCM 32-bit float"
            lastDecodedFormat?.pcmEncoding == C.ENCODING_PCM_24BIT -> "PCM 24-bit"
            lastDecodedFormat?.pcmEncoding == C.ENCODING_PCM_32BIT -> "PCM 32-bit"
            lastDecodedFormat?.pcmEncoding == C.ENCODING_PCM_FLOAT -> "PCM 32-bit float"
            else -> "PCM 16-bit"
        }

        val spatialSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            runCatching {
                audioManager.spatializer.immersiveAudioLevel != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
            }.getOrDefault(false)
        } else {
            false
        }

        PlaybackEngineState.updateOutputRoute(
            OutputRouteStatus(
                model = Build.MODEL.orEmpty().ifBlank { "Android" },
                sampleRateHz = sampleRate,
                encodingLabel = encodingLabel,
                activeDeviceName = deviceName,
                isUsbDevice = isUsb,
                isSpeaker = isSpeaker,
                floatFallbackNote = lastFloatFallbackNote,
                spatializerSupported = spatialSupported
            )
        )

        evaluateBitPerfect(settings, usbDevice, sampleRate, isSpeaker)
    }

    private fun evaluateBitPerfect(
        settings: AppSettings,
        usbDevice: AudioDeviceInfo?,
        trackSampleRate: Int,
        isSpeaker: Boolean
    ) {
        if (!settings.bitPerfectEnabled) {
            isBitPerfectActive = false
            clearPreferredMixerAttributesSafe()
            PlaybackEngineState.updateBitPerfect(
                BitPerfectStatus(
                    active = false,
                    title = "Bit-perfect output is off",
                    detail = "Standard Android mixer is active.",
                    deviceName = usbDevice?.productName?.toString()
                )
            )
            return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            isBitPerfectActive = false
            PlaybackEngineState.updateBitPerfect(
                BitPerfectStatus(
                    active = false,
                    title = "Android 14+ (API 34) required",
                    detail = "Direct USB bit-perfect mixer attributes are only available on Android 14 and newer. Using standard Android mixer.",
                    deviceName = if (isSpeaker) "Phone speaker" else usbDevice?.productName?.toString()
                )
            )
            return
        }

        if (usbDevice == null) {
            isBitPerfectActive = false
            clearPreferredMixerAttributesSafe()
            PlaybackEngineState.updateBitPerfect(
                BitPerfectStatus(
                    active = false,
                    title = "Waiting for a lossless track on a supported output",
                    detail = "Connect a USB DAC (direct driver) to request bit-perfect PCM routing. Standard mixer is active.",
                    deviceName = if (isSpeaker) "Phone speaker" else null
                )
            )
            return
        }

        // API 34+ USB DAC path using android.media.AudioAttributes (NOT Media3 AudioAttributes)
        runCatching {
            val attrsList = audioManager.getSupportedMixerAttributes(usbDevice)
            val bitPerfectCandidates = attrsList.filter {
                it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
            }

            if (bitPerfectCandidates.isEmpty()) {
                isBitPerfectActive = false
                clearPreferredMixerAttributesSafe()
                PlaybackEngineState.updateBitPerfect(
                    BitPerfectStatus(
                        active = false,
                        title = "USB DAC does not expose bit-perfect mode",
                        detail = "Using standard Android mixer (resampling handled by Android).",
                        deviceName = usbDevice.productName?.toString()
                    )
                )
                return
            }

            val exactMatch = bitPerfectCandidates.firstOrNull {
                it.format.sampleRate == trackSampleRate
            }
            val chosen = exactMatch ?: if (settings.convertForLowerSpecDac) {
                bitPerfectCandidates.maxByOrNull { it.format.sampleRate }
            } else {
                null
            }

            if (chosen == null) {
                isBitPerfectActive = false
                clearPreferredMixerAttributesSafe()
                PlaybackEngineState.updateBitPerfect(
                    BitPerfectStatus(
                        active = false,
                        title = "Track sample rate not supported directly",
                        detail = "Enable \"Convert for lower-spec DACs\" to allow resampling fallback on this USB DAC.",
                        deviceName = usbDevice.productName?.toString()
                    )
                )
                return
            }

            val platformAttrs = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            val applied = audioManager.setPreferredMixerAttributes(platformAttrs, usbDevice, chosen)
            if (applied) {
                lastAppliedMixerDevice = usbDevice
                isBitPerfectActive = true
                val khz = String.format(java.util.Locale.US, "%.1f kHz", chosen.format.sampleRate / 1000.0)
                val enc = when (chosen.format.encoding) {
                    AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit"
                    AudioFormat.ENCODING_PCM_32BIT -> "32-bit"
                    AudioFormat.ENCODING_PCM_FLOAT -> "32-bit float"
                    else -> "16-bit"
                }
                val volNote = if (settings.allowDacWithoutVolumeControl) {
                    " · Fixed-volume DACs allowed"
                } else {
                    ""
                }
                PlaybackEngineState.updateBitPerfect(
                    BitPerfectStatus(
                        active = true,
                        title = "Bit-perfect USB DAC active",
                        detail = "USB DAC (direct driver) · $khz · $enc$volNote. EQ, loudness, and crossfade are bypassed.",
                        deviceName = usbDevice.productName?.toString(),
                        formatLabel = "$khz · $enc"
                    )
                )
            } else {
                isBitPerfectActive = false
                PlaybackEngineState.updateBitPerfect(
                    BitPerfectStatus(
                        active = false,
                        title = "Bit-perfect request declined by system",
                        detail = "Standard Android mixer is handling playback.",
                        deviceName = usbDevice.productName?.toString()
                    )
                )
            }
        }.onFailure { err ->
            isBitPerfectActive = false
            PlaybackEngineState.updateBitPerfect(
                BitPerfectStatus(
                    active = false,
                    title = "Bit-perfect unavailable",
                    detail = err.message ?: "Standard Android mixer is active.",
                    deviceName = usbDevice.productName?.toString()
                )
            )
        }
    }

    fun clearPreferredMixerAttributesSafe() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val dev = lastAppliedMixerDevice ?: return
            runCatching {
                val platformAttrs = android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                audioManager.clearPreferredMixerAttributes(platformAttrs, dev)
            }
            lastAppliedMixerDevice = null
        }
    }

    private fun applyEffects(settings: AppSettings) {
        if (activeSessionId == C.AUDIO_SESSION_ID_UNSET || activeSessionId <= 0) return

        val bypassAll = isBitPerfectActive || settings.outputPrecision == OutputPrecision.FLOAT_32
        val isSpeaker = PlaybackEngineState.outputRouteStatus.value.isSpeaker

        // Loudness normalization (conservative +3 dB via LoudnessEnhancer)
        runCatching {
            val shouldEnableNorm = settings.loudnessNormalization &&
                !bypassAll &&
                !(settings.disableNormalizationOnSpeaker && isSpeaker)
            if (shouldEnableNorm) {
                if (loudnessEnhancer == null) {
                    loudnessEnhancer = LoudnessEnhancer(activeSessionId)
                }
                loudnessEnhancer?.setTargetGain(300) // +3.0 dB in millibels
                loudnessEnhancer?.enabled = true
            } else {
                loudnessEnhancer?.enabled = false
            }
        }.onFailure { err ->
            android.util.Log.w("PlaybackAudioCtrl", "LoudnessEnhancer failed on session=$activeSessionId", err)
        }

        // 7-band Equalizer (DynamicsProcessing on API 28+, Equalizer fallback on API 24-27)
        val shouldEnableEq = settings.eqEnabled && !bypassAll
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                if (shouldEnableEq) {
                    if (dynamicsProcessing == null) {
                        val config = DynamicsProcessing.Config.Builder(
                            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                            2,
                            false, 0,
                            true, EqBandCenterFreqHz.size,
                            false, 0,
                            false
                        ).build()
                        dynamicsProcessing = DynamicsProcessing(0, activeSessionId, config)
                        android.util.Log.d("PlaybackAudioCtrl", "Bound DynamicsProcessing to session=$activeSessionId")
                    }
                    dynamicsProcessing?.let { dp ->
                        dp.setInputGainAllChannelsTo(settings.eqPreampDb.coerceIn(-6f, 6f))
                        val eq = dp.getPostEqByChannelIndex(0)
                        EqBandCenterFreqHz.forEachIndexed { idx, freq ->
                            val gain = settings.eqBandsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
                            val band = DynamicsProcessing.EqBand(true, freq, gain)
                            eq.setBand(idx, band)
                        }
                        dp.setPostEqAllChannelsTo(eq)
                        dp.enabled = true
                    }
                } else {
                    dynamicsProcessing?.enabled = false
                }
            }.onFailure { err ->
                android.util.Log.w("PlaybackAudioCtrl", "DynamicsProcessing failed on session=$activeSessionId", err)
            }
        } else {
            runCatching {
                if (shouldEnableEq) {
                    if (legacyEqualizer == null) {
                        legacyEqualizer = Equalizer(0, activeSessionId)
                        android.util.Log.d("PlaybackAudioCtrl", "Bound legacy Equalizer to session=$activeSessionId")
                    }
                    legacyEqualizer?.let { eq ->
                        val bandCount = eq.numberOfBands.toInt().coerceAtLeast(1)
                        val range = eq.bandLevelRange
                        val minLevel = range[0].toFloat()
                        val maxLevel = range[1].toFloat()
                        for (b in 0 until bandCount) {
                            val mappedIdx = ((b.toFloat() / bandCount) * settings.eqBandsDb.size)
                                .toInt()
                                .coerceIn(0, settings.eqBandsDb.lastIndex)
                            val gainDb = (settings.eqBandsDb[mappedIdx] + settings.eqPreampDb)
                                .coerceIn(-12f, 12f)
                            val levelMb = (gainDb * 100f).coerceIn(minLevel, maxLevel).toInt().toShort()
                            eq.setBandLevel(b.toShort(), levelMb)
                        }
                        eq.enabled = true
                    }
                } else {
                    legacyEqualizer?.enabled = false
                }
            }.onFailure { err ->
                android.util.Log.w("PlaybackAudioCtrl", "Legacy Equalizer failed on session=$activeSessionId", err)
            }
        }
    }

    private fun releaseEffects() {
        runCatching { dynamicsProcessing?.release() }
        dynamicsProcessing = null
        runCatching { legacyEqualizer?.release() }
        legacyEqualizer = null
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
    }
}
