package com.ba2plus.app

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.ba2plus.core.Display
import com.ba2plus.core.Key
import com.ba2plus.core.Outcome

private val topRows = listOf(
    listOf(Key.CPT, Key.ENTER, Key.UP, Key.DOWN, Key.ON),
    listOf(Key.SECOND, Key.CF, Key.NPV, Key.IRR, Key.BACK),
    listOf(Key.N, Key.IY, Key.PV, Key.PMT, Key.FV),
)
private val mainRows = listOf(
    listOf(Key.PERCENT, Key.SQRT, Key.SQUARE, Key.RECIP),
    listOf(Key.INV, Key.LPAREN, Key.RPAREN, Key.POW),
    listOf(Key.LN, Key.D7, Key.D8, Key.D9),
    listOf(Key.STO, Key.D4, Key.D5, Key.D6),
    listOf(Key.RCL, Key.D1, Key.D2, Key.D3),
    listOf(Key.CE, Key.D0, Key.DOT, Key.SIGN),
)
private val operators = listOf(Key.DIV, Key.MUL, Key.SUB, Key.ADD, Key.EQ)

/** The whole calculator. [compact] drops the branding, to leave room for lesson text. */
@Composable
fun Device(
    display: Display, skin: Skin, haptics: Boolean, onKey: (Key) -> Outcome,
    modifier: Modifier = Modifier, compact: Boolean = false, highlight: Key? = null,
) {
    val view = LocalView.current
    val feedback = remember(view, haptics) { Haptics(view, haptics) }
    val press by rememberUpdatedState(onKey)
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val body = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 30.dp, bottomEnd = 30.dp)
        Column(
            Modifier
                .widthIn(max = min(maxHeight * if (compact) 0.82f else 0.66f, 560.dp))
                .fillMaxSize()
                .shadow(12.dp, body)
                .background(Brush.verticalGradient(0f to skin.edge, 0.02f to skin.bodyTop, 0.978f to skin.bodyBottom, 0.99f to skin.edge), body)
                .padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 20.dp),
        ) {
            Faceplate(display, skin, compact, Modifier.fillMaxWidth().weight(if (compact) 0.215f else 0.235f))
            Spacer(Modifier.height(4.dp))
            Column(Modifier.fillMaxWidth().weight(0.73f)) {
                val key: @Composable (Key, Modifier) -> Unit = { k, m ->
                    KeyButton(
                        k, skin, highlighted = k == highlight, modifier = m,
                        onDown = { feedback.onPress(k, press(k)) }, onUp = feedback::onRelease,
                    )
                }
                topRows.forEach { row ->
                    Row(Modifier.fillMaxWidth().weight(1f)) { row.forEach { key(it, Modifier.weight(1f).fillMaxHeight()) } }
                }
                Row(Modifier.fillMaxWidth().weight(6f)) {
                    Column(Modifier.weight(4f)) {
                        mainRows.forEach { row ->
                            Row(Modifier.fillMaxWidth().weight(1f)) { row.forEach { key(it, Modifier.weight(1f).fillMaxHeight()) } }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        operators.forEach { k ->
                            key(k, Modifier.fillMaxWidth().weight(if (skin.tallEquals && k == Key.EQ) 2f else 1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Faceplate(display: Display, skin: Skin, compact: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .background(Brush.verticalGradient(listOf(skin.plateTop, skin.plateBottom)), shape)
            .padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        if (!compact) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Black)) { append("BA2 ") }
                    withStyle(SpanStyle(fontWeight = FontWeight.Light, fontStyle = FontStyle.Italic)) { append("Plus") }
                },
                color = skin.plateText, fontSize = 24.sp, lineHeight = 28.sp,
            )
            if (skin == Skin.PROFESSIONAL) Caption("PROFESSIONAL", skin.accent)
        }
        val bezel = RoundedCornerShape(12.dp)
        Box(Modifier.fillMaxWidth().weight(1f).padding(vertical = 2.dp).background(skin.bezel, bezel).padding(4.dp)) {
            Lcd(display, Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)))
        }
        if (!compact) Caption(if (display.isOn) "BUSINESS ANALYST" else "PRESS ON|OFF TO START", skin.plateText)
    }
}

@Composable
private fun Caption(text: String, color: Color) =
    Text(text, color = color, fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 2.4.sp, fontWeight = FontWeight.SemiBold)

private val spokenNames = mapOf(
    Key.UP to "Up arrow", Key.DOWN to "Down arrow", Key.BACK to "Backspace", Key.SECOND to "Second", Key.IY to "I Y, interest per year",
    Key.PV to "PV, present value", Key.PMT to "PMT, payment", Key.FV to "FV, future value", Key.N to "N, number of periods",
    Key.PERCENT to "Percent", Key.SQRT to "Square root", Key.SQUARE to "Square", Key.RECIP to "Reciprocal", Key.POW to "Power",
    Key.DIV to "Divide", Key.MUL to "Multiply", Key.SUB to "Minus", Key.ADD to "Plus", Key.EQ to "Equals", Key.SIGN to "Change sign",
    Key.LPAREN to "Open parenthesis", Key.RPAREN to "Close parenthesis", Key.DOT to "Decimal point", Key.STO to "Store",
    Key.RCL to "Recall", Key.CE to "Clear", Key.CPT to "Compute", Key.ON to "On, off", Key.CF to "Cash flow",
)

@Composable
private fun KeyButton(
    key: Key, skin: Skin, highlighted: Boolean, onDown: () -> Unit, onUp: () -> Unit, modifier: Modifier,
) {
    val paint = skin.paint(key)
    var pressed by remember { mutableStateOf(false) }
    val down by rememberUpdatedState(onDown)
    val up by rememberUpdatedState(onUp)
    val spoken = (spokenNames[key] ?: key.label) + if (key.second.isEmpty()) "" else ". With second: ${key.second}"
    BoxWithConstraints(
        modifier
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = spoken
                onClick { down(); up(); true }
            }
            // Acts on touch-down, like a real key, and allows two thumbs at once.
            .pointerInput(key) {
                awaitEachGesture {
                    awaitFirstDown()
                    pressed = true
                    down()
                    waitForUpOrCancellation()
                    pressed = false
                    up()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val cell = min(maxHeight, 74.dp)
        val gap = maxWidth * 0.06f
        Column(Modifier.fillMaxSize().padding(horizontal = gap), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(cell * 0.27f), contentAlignment = Alignment.BottomCenter) {
                if (key.second.isNotEmpty()) KeyText(key.second, skin.secondText, min(cell * 0.185f, maxLabel(key.second)))
            }
            val shape = RoundedCornerShape(if (key.digit != null || key == Key.DOT || key == Key.SIGN) 11.dp else 9.dp)
            val shade = if (pressed) 0.35f else 0f
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 1.dp, bottom = cell * 0.05f)
                    .graphicsLayer {
                        val s = if (pressed) 0.94f else 1f
                        scaleX = s
                        scaleY = s
                    }
                    .background(Brush.verticalGradient(listOf(lerp(paint.top, Color.Black, shade), lerp(paint.bottom, Color.Black, shade))), shape)
                    .border(if (paint.outline == Color.Transparent) 0.75.dp else 1.25.dp, if (paint.outline == Color.Transparent) Color(0x33FFFFFF) else paint.outline, shape)
                    .then(if (highlighted) Modifier.pulse(shape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                val big = key.digit != null || key in operators || key == Key.DOT || key == Key.UP || key == Key.DOWN || key == Key.BACK
                KeyText(key.label, paint.text, cell * if (big) 0.40f else if (key.label.length > 4) 0.225f else 0.285f, FontWeight.SemiBold)
            }
        }
    }
}

private fun maxLabel(text: String): Dp = if (text.length > 6) 9.5.dp else 12.dp

/** Key legends are sized from the key itself, so they never outgrow it. */
@Composable
private fun KeyText(text: String, color: Color, size: Dp, weight: FontWeight = FontWeight.Medium) {
    val sp = with(LocalDensity.current) { size.toSp() }
    Text(text, color = color, fontSize = sp, lineHeight = sp * 1.1f, fontWeight = weight, fontFamily = FontFamily.SansSerif, maxLines = 1, softWrap = false)
}

@Composable
private fun Modifier.pulse(shape: RoundedCornerShape): Modifier {
    val alpha by rememberInfiniteTransition(label = "next key")
        .animateFloat(0.55f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "next key")
    return border(3.dp, Skin.nextKey.copy(alpha = alpha), shape)
}
