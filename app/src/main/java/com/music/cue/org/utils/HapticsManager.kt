package com.music.cue.org.utils

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

/**
 * Centralized, One UI 9-reliable haptic feedback helper gated strictly by
 * [LocalAppSettings.current.hapticFeedback].
 *
 * Uses [View.performHapticFeedback] with API-gated constants (API 34+ toggles &
 * segment ticks, API 30+ confirm/reject) and safe fallbacks down to API 24.
 * Falls back to [VibrationEffect.createPredefined] on API 29+ only when the
 * view refuses feedback and a vibrator is present.
 */
class HapticsManager(
    private val view: View,
    context: Context,
    private val isEnabled: () -> Boolean
) {
    private val appContext = context.applicationContext

    private fun resolveVibrator(): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    private fun fire(
        constant: Int,
        predefinedEffectApi29: Int = VibrationEffect.EFFECT_TICK
    ) {
        if (!isEnabled()) return
        if (!view.isHapticFeedbackEnabled) {
            view.isHapticFeedbackEnabled = true
        }
        val performed = runCatching {
            view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
        }.getOrDefault(false)

        if (!performed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val vibrator = resolveVibrator()
                if (vibrator != null && vibrator.hasVibrator()) {
                    vibrator.vibrate(VibrationEffect.createPredefined(predefinedEffectApi29))
                }
            }
        }
    }

    /** Standard tap for Play/Pause, Next/Prev, Star, pills, and navigation tabs. */
    fun tap() {
        fire(
            constant = HapticFeedbackConstants.VIRTUAL_KEY,
            predefinedEffectApi29 = VibrationEffect.EFFECT_CLICK
        )
    }

    /** Crisp click for secondary actions, lyric-line seeks, and context buttons. */
    fun contextClick() {
        fire(
            constant = HapticFeedbackConstants.CONTEXT_CLICK,
            predefinedEffectApi29 = VibrationEffect.EFFECT_TICK
        )
    }

    /** Switch turned ON (API 34+ TOGGLE_ON, safe fallback on older APIs). */
    fun toggleOn() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.TOGGLE_ON
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        fire(constant, VibrationEffect.EFFECT_CLICK)
    }

    /** Switch turned OFF (API 34+ TOGGLE_OFF, safe fallback on older APIs). */
    fun toggleOff() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.TOGGLE_OFF
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        fire(constant, VibrationEffect.EFFECT_TICK)
    }

    /** Helper for boolean toggle switches. */
    fun toggle(checked: Boolean) {
        if (checked) toggleOn() else toggleOff()
    }

    /** Discrete detent tick for scrubber snaps or EQ band detents (API 34+). */
    fun segmentTick() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        fire(constant, VibrationEffect.EFFECT_TICK)
    }

    /** Lighter frequent tick while dragging sliders (API 34+). */
    fun segmentFrequentTick() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        fire(constant, VibrationEffect.EFFECT_TICK)
    }

    /** Positive confirmation (e.g., reset offset, save playlist). API 30+. */
    fun confirm() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        fire(constant, VibrationEffect.EFFECT_CLICK)
    }

    /** Rejection / boundary feedback. API 30+. */
    fun reject() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        fire(constant, VibrationEffect.EFFECT_HEAVY_CLICK)
    }
}

@Composable
fun rememberHapticsManager(): HapticsManager {
    val view = LocalView.current
    val context = LocalContext.current
    val settings = LocalAppSettings.current
    return remember(view, context, settings.hapticFeedback) {
        HapticsManager(
            view = view,
            context = context,
            isEnabled = { settings.hapticFeedback }
        )
    }
}
