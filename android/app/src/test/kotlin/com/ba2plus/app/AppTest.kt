package com.ba2plus.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.ba2plus.core.Calculator
import com.ba2plus.core.Key
import com.ba2plus.core.Outcome
import com.ba2plus.core.keys
import com.ba2plus.core.lessons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h860dp-xxhdpi")
class AppTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var model: AppModel

    @Before fun setUp() {
        model = AppModel(ApplicationProvider.getApplicationContext<Application>())
        model.dismissWelcome()
    }

    private lateinit var root: View

    private fun show() = compose.setContent {
        root = LocalView.current
        App(model)
    }

    /** Saves what is on screen, for checking by eye. */
    private fun snap(name: String) {
        compose.waitForIdle()
        val dir = File("build/screens").apply { mkdirs() }
        compose.runOnUiThread {
            val image = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(image))
            File(dir, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun type(script: String) = keys(script).forEach { model.press(it) }

    @Test fun calculatorLooks() {
        type("30 @xP/Y N 8.5 I/Y 75000 PV CPT PMT")
        show()
        snap("classic")
        type("@QUIT 1234567890 PV")
        snap("classic_full")
        model.chooseSkin(Skin.PROFESSIONAL)
        type("CF 7000 +|− ENTER ↓ 3000 ENTER")
        snap("professional")
        type("1 ÷ 0 =")
        snap("error")
        type("CE @DATE CPT")
        type("ON")
        snap("off")
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi") fun smallPhone() {
        type("@FORMAT ↓ ↓")
        show()
        snap("small")
        model.start(lessons.first { it.id == "regression" })
        snap("small_lesson")
    }

    @Test @Config(qualifiers = "w411dp-h860dp-xxhdpi", fontScale = 1.6f) fun largeText() {
        model.start(lessons.first { it.id == "npv" })
        show()
        compose.mainClock.autoAdvance = false
        snap("large_text_lesson")
    }

    @Test @Config(qualifiers = "w900dp-h1200dp-xhdpi") fun tablet() {
        show()
        snap("tablet")
    }

    @Test fun touchingKeysCalculates() {
        show()
        listOf("6. With second: BRKEVN", "Plus. With second: nCr", "4. With second: DEPR", "Equals. With second: ANS")
            .forEach { compose.onNodeWithContentDescription(it).performTouchInput { down(center); up() } }
        compose.onNodeWithContentDescription("10.00").assertExists()
        assertEquals("10.00", model.display.text)
    }

    @Test fun everyLessonCanBeFinished() {
        for (lesson in lessons) {
            val run = LessonRun(lesson)
            while (!run.isDone) {
                val step = run.step!!
                step.keys.forEach { assertTrue(run.press(it) != Outcome.FAILED) }
                assertEquals(lesson.id, step.expect, run.display.text)
            }
            run.back()
            assertEquals(lesson.steps.size - 1, run.stepIndex)
        }
    }

    @Test fun lessonGuidesAndSavesProgress() {
        compose.mainClock.autoAdvance = false
        val lesson = lessons.first { it.id == "mortgage-payment" }
        model.start(lesson)
        show()
        lesson.steps.take(3).flatMap { it.keys }.forEach { model.lessonKey(it) }
        compose.mainClock.advanceTimeBy(600)
        snap("lesson")
        assertEquals(Outcome.FAILED, model.lessonKey(Key.FV))
        compose.mainClock.advanceTimeBy(600)
        snap("lesson_wrong")
        while (!model.lesson!!.isDone) model.lessonKey(model.lesson!!.nextKey!!)
        compose.mainClock.advanceTimeBy(600)
        snap("lesson_done")
        assertTrue(AppModel(ApplicationProvider.getApplicationContext()).finished.contains(lesson.id))
        assertEquals("0.00", model.display.text) // practice left the real calculator alone
    }

    @Test fun welcomeLeadsToTheFirstLesson() {
        model = AppModel(ApplicationProvider.getApplicationContext())
        ApplicationProvider.getApplicationContext<Application>()
            .getSharedPreferences("ba2plus", 0).edit().clear().commit()
        model = AppModel(ApplicationProvider.getApplicationContext())
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(1000)
        compose.onNodeWithText("Start first lesson").performClick()
        compose.mainClock.advanceTimeBy(1000)
        assertEquals(Screen.LESSON, model.screen)
        assertEquals(lessons.first(), model.lesson?.lesson)
        compose.onNodeWithText("Show me this step").performClick()
        compose.mainClock.advanceTimeBy(6000)
        assertEquals(1, model.lesson?.stepIndex)
        assertTrue(!AppModel(ApplicationProvider.getApplicationContext()).welcome)
    }

    @Test fun settingsAreKept() {
        show()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Professional").performClick()
        compose.onNodeWithText("Vibrate on key press").performClick()
        compose.waitForIdle()
        val again = AppModel(ApplicationProvider.getApplicationContext())
        assertEquals(Skin.PROFESSIONAL, again.skin)
        assertEquals(false, again.haptics)
    }

    @Test fun learnPages() {
        lessons.take(3).forEach { l -> model.start(l); l.steps.flatMap { it.keys }.forEach { model.lessonKey(it) } }
        model.screen = Screen.LEARN
        show()
        snap("learn")
        compose.onNodeWithText("Key guide").performClick()
        snap("guide")
    }

    @Test fun hapticsMatchTheResult() {
        show()
        fun tap(name: String, whileDown: Int) = compose.onNodeWithContentDescription(name).run {
            performTouchInput { down(center) }
            compose.runOnIdle { assertEquals(name, whileDown, shadowOf(root).lastHapticFeedbackPerformed()) }
            performTouchInput { up() }
            compose.runOnIdle { assertEquals(HapticFeedbackConstants.KEYBOARD_RELEASE, shadowOf(root).lastHapticFeedbackPerformed()) }
        }
        tap("0. With second: MEM", HapticFeedbackConstants.KEYBOARD_TAP)
        tap("Reciprocal", HapticFeedbackConstants.REJECT)
        tap("Clear. With second: CLR WORK", HapticFeedbackConstants.VIRTUAL_KEY)
        tap("5. With second: Δ%", HapticFeedbackConstants.KEYBOARD_TAP)
        tap("Equals. With second: ANS", HapticFeedbackConstants.CONFIRM)
    }

    @Test fun displayCanDrawEveryLabel() {
        val seen = mutableSetOf<String>()
        for (sheet in listOf("P/Y", "AMORT", "BGN", "DATA", "STAT", "BOND", "DEPR", "DELTA", "BRKEVN", "DATE", "ICONV", "PROFIT", "MEM", "FORMAT", "RESET")) {
            repeat(5) { settings ->
                val calc = Calculator()
                calc.press("@DATA 1 ENTER ↓ 2 ENTER ↓ 3 ENTER ↓ 5 ENTER @BOND ↓ ↓ 1.0199 ENTER @$sheet")
                repeat(settings) { calc.press("@SET") }
                repeat(22) {
                    seen += calc.display.label + calc.display.value
                    calc.press("@SET ↓")
                    seen += calc.display.label + calc.display.value
                }
            }
        }
        seen += lessons.flatMap { l -> l.steps.map { it.expect } }
        seen += listOf("Error 1", "CFo", "C01", "F01", "NPV", "IRR", "SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
        val missing = seen.filter { !canDraw(it.replace(".", "").replace(",", "")) }
        assertTrue("cannot draw $missing", missing.isEmpty())
        assertTrue(seen.size > 100)
    }

    @Test fun calculatorSurvivesRestart() {
        type("42 STO 5 8.5 I/Y")
        model.save()
        val again = AppModel(ApplicationProvider.getApplicationContext())
        keys("RCL 5").forEach { again.press(it) }
        assertEquals("42.00", again.display.text)
    }
}
