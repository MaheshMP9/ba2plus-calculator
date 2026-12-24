package com.ba2plus.app

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import com.ba2plus.core.Key
import com.ba2plus.core.Outcome

/**
 * One distinct touch for each kind of result, so the calculator can be used without watching every
 * press. Uses the system's own effects, which respect the phone's touch-vibration setting and need
 * no permission.
 */
class Haptics(private val view: View, private val enabled: Boolean) {
    fun onPress(key: Key, outcome: Outcome) = play(
        when (outcome) {
            Outcome.FAILED ->
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
            Outcome.CONFIRMED ->
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
            Outcome.PRESSED, Outcome.IGNORED ->
                // Digits get a light tap, all other keys a firmer one.
                if (key.digit != null || key == Key.DOT) HapticFeedbackConstants.KEYBOARD_TAP
                else HapticFeedbackConstants.VIRTUAL_KEY
        },
    )

    fun onRelease() {
        if (Build.VERSION.SDK_INT >= 27) play(HapticFeedbackConstants.KEYBOARD_RELEASE)
    }

    private fun play(effect: Int) {
        if (enabled) view.performHapticFeedback(effect)
    }
}
