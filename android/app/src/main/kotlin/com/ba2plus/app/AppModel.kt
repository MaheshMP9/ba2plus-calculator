package com.ba2plus.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import com.ba2plus.core.Calculator
import com.ba2plus.core.Key
import com.ba2plus.core.Lesson
import com.ba2plus.core.Outcome
import com.ba2plus.core.lessons

enum class Screen { CALCULATOR, LEARN, LESSON }

/** The user's calculator, settings and lesson progress. Everything is kept on the device. */
class AppModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("ba2plus", Context.MODE_PRIVATE)
    private val calculator = Calculator().apply { prefs.getString("memory", null)?.let(::restore) }

    var screen by mutableStateOf(Screen.CALCULATOR)
    var lesson by mutableStateOf<LessonRun?>(null)
        private set
    var display by mutableStateOf(calculator.display)
        private set
    var skin by mutableStateOf(Skin.entries.firstOrNull { it.name == prefs.getString("skin", null) } ?: Skin.CLASSIC)
        private set
    var haptics by mutableStateOf(prefs.getBoolean("haptics", true))
        private set
    var finished by mutableStateOf(prefs.getStringSet("finished", emptySet()).orEmpty().toSet())
        private set
    var welcome by mutableStateOf(!prefs.contains("welcomed"))
        private set

    fun press(key: Key): Outcome = calculator.press(key).also { display = calculator.display }

    fun chooseSkin(value: Skin) {
        skin = value
        prefs.edit { putString("skin", value.name) }
    }

    fun chooseHaptics(on: Boolean) {
        haptics = on
        prefs.edit { putBoolean("haptics", on) }
    }

    fun dismissWelcome() {
        welcome = false
        prefs.edit { putBoolean("welcomed", true) }
    }

    fun start(target: Lesson) {
        lesson = LessonRun(target)
        screen = Screen.LESSON
    }

    fun nextLesson(): Lesson? = lesson?.let { lessons.getOrNull(lessons.indexOf(it.lesson) + 1) }

    fun lessonKey(key: Key): Outcome {
        val run = lesson ?: return Outcome.IGNORED
        return run.press(key).also { if (run.isDone) markFinished(run.lesson) }
    }

    private fun markFinished(lesson: Lesson) {
        if (lesson.id in finished) return
        finished = finished + lesson.id
        prefs.edit { putStringSet("finished", finished) }
    }

    fun save() = prefs.edit { putString("memory", calculator.save()) }
}

/** A lesson in progress. It has its own calculator, so practice never touches the user's numbers. */
class LessonRun(val lesson: Lesson) {
    private var calculator = Calculator()

    var display by mutableStateOf(calculator.display)
        private set
    var stepIndex by mutableIntStateOf(0)
        private set
    var keyIndex by mutableIntStateOf(0)
        private set
    var lastWrong by mutableStateOf<Key?>(null)
        private set

    val isDone get() = stepIndex == lesson.steps.size
    val step get() = lesson.steps.getOrNull(stepIndex)
    val nextKey get() = step?.keys?.get(keyIndex)

    /** Only the expected key goes through; anything else is reported as a mistake. */
    fun press(key: Key): Outcome {
        val expected = nextKey ?: return Outcome.IGNORED
        if (key != expected) {
            lastWrong = key
            return Outcome.FAILED
        }
        lastWrong = null
        val outcome = calculator.press(key)
        display = calculator.display
        if (keyIndex + 1 < step!!.keys.size) {
            keyIndex++
            return outcome
        }
        keyIndex = 0
        stepIndex++
        return Outcome.CONFIRMED
    }

    fun back() = replay((if (keyIndex == 0) stepIndex - 1 else stepIndex).coerceAtLeast(0))
    fun restart() = replay(0)

    private fun replay(target: Int) {
        calculator = Calculator()
        lesson.steps.take(target).forEach { it.keys.forEach(calculator::press) }
        stepIndex = target
        keyIndex = 0
        lastWrong = null
        display = calculator.display
    }
}
