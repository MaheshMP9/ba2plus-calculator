package com.ba2plus.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ba2plus.core.Key
import com.ba2plus.core.lessons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val colors = darkColorScheme(
    primary = Color(0xFFE6CB8C), onPrimary = Color(0xFF2A220F),
    background = Color(0xFF26282B), onBackground = Color(0xFFF1F1EF),
    surface = Color(0xFF26282B), onSurface = Color(0xFFF1F1EF), onSurfaceVariant = Color(0xFFC3C5C8),
    surfaceContainerLow = Color(0xFF303236), surfaceContainerHigh = Color(0xFF36393D), outlineVariant = Color(0xFF484B50),
    secondaryContainer = Color(0xFF4A4330), onSecondaryContainer = Color(0xFFF3E3B9), error = Color(0xFFFFB4A6),
)

@Composable
fun App(model: AppModel) = MaterialTheme(colorScheme = colors) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding()) {
            when (model.screen) {
                Screen.CALCULATOR -> CalculatorScreen(model)
                Screen.LEARN -> LearnScreen(model)
                Screen.LESSON -> LessonScreen(model)
            }
        }
    }
    if (model.welcome) {
        AlertDialog(
            onDismissRequest = model::dismissWelcome,
            title = { Text("New to this calculator?") },
            text = { Text("Short guided lessons show you which keys to press, one at a time. Practice never changes your own numbers.") },
            confirmButton = {
                Button(onClick = { model.dismissWelcome(); model.start(lessons.first()) }) { Text("Start first lesson") }
            },
            dismissButton = { TextButton(onClick = model::dismissWelcome) { Text("Go to calculator") } },
        )
    }
}

@Composable
private fun CalculatorScreen(model: AppModel) {
    var settings by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { model.screen = Screen.LEARN }) { Text("Learn") }
            TextButton(onClick = { settings = true }) { Text("Settings") }
        }
        Device(
            model.display, model.skin, model.haptics, model::press,
            Modifier.fillMaxWidth().weight(1f).padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        )
    }
    if (settings) SettingsSheet(model) { settings = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(model: AppModel, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text("Look", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Skin.entries.forEach { skin ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .selectable(model.skin == skin, role = Role.RadioButton) { model.chooseSkin(skin) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(model.skin == skin, onClick = null)
                    Text(skin.title)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp)
                    .toggleable(model.haptics, role = Role.Switch, onValueChange = model::chooseHaptics),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Vibrate on key press")
                    Text(
                        "Digits, results and errors feel different. Also needs touch vibration turned on in your phone’s settings.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(model.haptics, onCheckedChange = null)
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(
                "Decimals, date style and order of operations are set on the calculator itself, with 2ND FORMAT.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LearnScreen(model: AppModel) {
    BackHandler { model.screen = Screen.CALCULATOR }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TopRow("Learn", "Calculator") { model.screen = Screen.CALCULATOR }
        PrimaryTabRow(tab) {
            listOf("Lessons", "Key guide").forEachIndexed { i, title ->
                Tab(tab == i, onClick = { tab = i }, text = { Text(title) })
            }
        }
        if (tab == 0) LessonList(model) else KeyGuide()
    }
}

@Composable
private fun TopRow(title: String, back: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) { Text("‹ $back") }
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.semantics { heading() })
    }
}

@Composable
private fun GroupTitle(text: String) = Text(
    text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 6.dp).semantics { heading() },
)

@Composable
private fun LessonList(model: AppModel) = LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
    lessons.groupBy { it.group }.forEach { (group, inGroup) ->
        item(group) { GroupTitle(group) }
        items(inGroup, key = { it.id }) { lesson ->
            val done = lesson.id in model.finished
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { model.start(lesson) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val accent = MaterialTheme.colorScheme.primary
                Box(
                    Modifier.size(26.dp)
                        .then(if (done) Modifier.background(accent, CircleShape) else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                        .semantics { contentDescription = if (done) "Finished" else "Not finished" },
                    contentAlignment = Alignment.Center,
                ) { if (done) Text("✓", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold) }
                Column(Modifier.weight(1f)) {
                    Text(lesson.title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        lesson.goal, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyGuide() = LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
    guide.forEach { section ->
        item(section.title) { GroupTitle(section.title) }
        items(section.entries) { entry ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    entry.keys, Modifier.widthIn(min = 96.dp, max = 96.dp), color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                )
                Column(Modifier.weight(1f)) {
                    Text(entry.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(entry.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun LessonScreen(model: AppModel) {
    val run = model.lesson ?: return
    val leave = { model.screen = Screen.LEARN }
    BackHandler(onBack = leave)
    val scope = rememberCoroutineScope()
    var playing by remember(run) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TopRow(run.lesson.title, "Lessons", leave)
        LinearProgressIndicator(
            progress = { run.stepIndex / run.lesson.steps.size.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Column(Modifier.fillMaxWidth().weight(0.32f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (run.isDone) Finished(model, run) else StepText(run)
        }
        if (!run.isDone) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = run::back, enabled = !playing && (run.stepIndex > 0 || run.keyIndex > 0)) { Text("Go back") }
                TextButton(
                    enabled = !playing,
                    onClick = {
                        playing = true
                        scope.launch {
                            val step = run.stepIndex
                            while (run.stepIndex == step && !run.isDone) {
                                model.lessonKey(run.nextKey!!)
                                delay(420)
                            }
                            playing = false
                        }
                    },
                ) { Text("Show me this step") }
            }
        }
        Device(
            run.display, model.skin, model.haptics, model::lessonKey,
            Modifier.fillMaxWidth().weight(0.68f).padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            compact = true, highlight = run.nextKey,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepText(run: LessonRun) {
    val step = run.step ?: return
    Text(
        step.text, style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    FlowRow(
        Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp),
    ) { step.keys.forEachIndexed { i, key -> KeyChip(key, afterSecond = i > 0 && step.keys[i - 1] == Key.SECOND, done = i < run.keyIndex, next = i == run.keyIndex) } }
    run.lastWrong?.let { wrong ->
        Text(
            "That was ${wrong.label}. The next key is ${run.nextKey?.label}.",
            Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Assertive },
            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
        )
    }
    // Below the keys, so that the keys stay visible on small screens and with large text.
    if (run.stepIndex == 0) {
        Text(
            run.lesson.goal, Modifier.padding(top = 10.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun KeyChip(key: Key, afterSecond: Boolean, done: Boolean, next: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(6.dp)
    Text(
        // After 2ND, show the function being used and the key it sits on.
        if (afterSecond && key.second.isNotEmpty()) "${key.second} (${key.label})" else key.label,
        Modifier
            .background(if (next) Skin.nextKey else scheme.surfaceContainerHigh, shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        color = when {
            next -> Color(0xFF06243B)
            done -> scheme.onSurfaceVariant.copy(alpha = 0.55f)
            else -> scheme.onSurface
        },
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun Finished(model: AppModel, run: LessonRun) {
    Text("Done: ${run.display.text}", style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
    Text(run.lesson.takeaway, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val next = model.nextLesson()
        if (next != null) Button(onClick = { model.start(next) }) { Text("Next lesson") }
        else Button(onClick = { model.screen = Screen.CALCULATOR }) { Text("Use the calculator") }
        TextButton(onClick = run::restart) { Text("Practise again") }
    }
}
