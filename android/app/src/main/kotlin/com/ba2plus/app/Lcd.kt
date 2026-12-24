package com.ba2plus.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ba2plus.core.Display
import com.ba2plus.core.Indicator

/** The display: indicators on top, dot-matrix label on the left, seven-segment number on the right. */
@Composable
fun Lcd(display: Display, modifier: Modifier = Modifier) {
    val spoken = if (display.isOn) display.text else "Calculator is off"
    Column(
        modifier
            .background(Brush.verticalGradient(listOf(Skin.lcdTop, Skin.lcdBottom)))
            .clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            }
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Row(Modifier.fillMaxWidth().weight(0.22f), horizontalArrangement = Arrangement.SpaceBetween) {
            Indicator.entries.forEach { mark ->
                val lit = display.isOn && mark in display.indicators
                BasicText(
                    mark.text,
                    style = TextStyle(Skin.ink.copy(alpha = if (lit) 1f else 0.09f), 9.sp, FontWeight.Bold),
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(5.sp, 9.sp, 0.5.sp),
                    modifier = Modifier.weight(mark.text.length + 1f),
                )
            }
        }
        Canvas(Modifier.fillMaxSize().weight(0.78f).padding(top = 2.dp, bottom = 5.dp)) {
            if (display.isOn) drawContent(display)
        }
    }
}

private fun DrawScope.drawContent(display: Display) {
    val ink = Skin.ink
    val height = size.height
    val matrix = (display.label + if (display.equals) "=" else "").toGlyphs()
    val dot = minOf(height * 0.80f / 7, size.width * 0.050f / 5)
    val labelAdvance = dot * 5.9f
    matrix.forEachIndexed { i, glyph -> drawGlyph(glyph, i * labelAdvance, height - dot * 7, dot, ink) }
    val labelWidth = matrix.size * labelAdvance

    // Commas and points sit between digits, so they take no space of their own.
    val cells = display.value.count { it != '.' && it != ',' }
    if (cells == 0) return
    val wanted = minOf(size.width * 0.068f, height * 0.62f)
    val advance = minOf(wanted, (size.width - labelWidth - dot * 2) / cells)
    val digitWidth = advance * 0.66f
    val digitHeight = minOf(height * 0.96f, digitWidth * 2.7f)
    val top = height - digitHeight
    var x = size.width - cells * advance
    for (c in display.value) {
        when {
            c == '.' || c == ',' -> drawPoint(x - advance * 0.25f, height, advance * 0.17f, c == ',', ink)
            c == ' ' -> x += advance
            c.isDigit() || c == '-' -> { drawDigit(c, x, top, digitWidth, digitHeight, ink); x += advance }
            else -> {
                val d = digitWidth / 5
                glyphs[c]?.let { drawGlyph(it, x, height - d * 7 * 1.35f, d, ink, 1.35f) }
                x += advance
            }
        }
    }
}

private fun DrawScope.drawPoint(x: Float, bottom: Float, r: Float, comma: Boolean, color: Color) {
    drawRect(color, Offset(x, bottom - r * 1.1f), Size(r, r * 1.1f))
    if (comma) {
        drawPath(Path().apply {
            moveTo(x + r, bottom); lineTo(x + r * 0.35f, bottom + r * 1.3f); lineTo(x - r * 0.25f, bottom + r * 1.3f); lineTo(x + r * 0.2f, bottom); close()
        }, color)
    }
}

// Segments: top, upper right, lower right, bottom, lower left, upper left, middle.
private val segments = mapOf(
    '0' to "abcdef", '1' to "bc", '2' to "abged", '3' to "abgcd", '4' to "fgbc", '5' to "afgcd",
    '6' to "afgcde", '7' to "abc", '8' to "abcdefg", '9' to "abfgcd", '-' to "g",
)

private fun DrawScope.drawDigit(c: Char, left: Float, top: Float, w: Float, h: Float, color: Color) {
    val t = w * 0.19f
    val gap = t * 0.16f
    val slant = 0.05f
    fun at(px: Float, py: Float) = Offset(left + px + (h - py) * slant, top + py)
    fun shape(points: List<Offset>) = drawPath(Path().apply {
        points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }, color)
    fun across(y: Float) {
        val a = t / 2 + gap
        val b = w - t / 2 - gap
        shape(listOf(at(a, y), at(a + t / 2, y - t / 2), at(b - t / 2, y - t / 2), at(b, y), at(b - t / 2, y + t / 2), at(a + t / 2, y + t / 2)))
    }
    fun down(x: Float, from: Float, to: Float) {
        val a = from + gap
        val b = to - gap
        shape(listOf(at(x, a), at(x + t / 2, a + t / 2), at(x + t / 2, b - t / 2), at(x, b), at(x - t / 2, b - t / 2), at(x - t / 2, a + t / 2)))
    }
    val y0 = t / 2
    val y1 = h / 2
    val y2 = h - t / 2
    for (s in segments.getValue(c)) when (s) {
        'a' -> across(y0)
        'b' -> down(w - t / 2, y0, y1)
        'c' -> down(w - t / 2, y1, y2)
        'd' -> across(y2)
        'e' -> down(t / 2, y1, y2)
        'f' -> down(t / 2, y0, y1)
        'g' -> across(y1)
    }
}

private fun DrawScope.drawGlyph(rows: List<Int>, left: Float, top: Float, dot: Float, color: Color, stretch: Float = 1f) {
    rows.forEachIndexed { row, bits ->
        for (col in 0..4) {
            if (bits shr (4 - col) and 1 == 1) {
                drawRect(color, Offset(left + col * dot, top + row * dot * stretch), Size(dot * 0.88f, dot * stretch * 0.90f))
            }
        }
    }
}

private const val MACRON = '\u0304'
private const val X_BAR = '\uE000'
private const val Y_BAR = '\uE001'

private fun String.toGlyphs(): List<List<Int>> =
    replace("x$MACRON", "$X_BAR").replace("ȳ", "$Y_BAR").mapNotNull { if (it == ' ') List(7) { 0 } else glyphs[it] }

/** Characters the 5 × 7 label can show; checked against every label by a test. */
fun canDraw(text: String) = text.replace("x$MACRON", "").replace("ȳ", "").all { it == ' ' || it in glyphs }

private val glyphs: Map<Char, List<Int>> = """
A 0E 11 11 1F 11 11 11|B 1E 11 11 1E 11 11 1E|C 0E 11 10 10 10 11 0E|D 1E 11 11 11 11 11 1E
E 1F 10 10 1E 10 10 1F|F 1F 10 10 1E 10 10 10|G 0E 11 10 17 11 11 0F|H 11 11 11 1F 11 11 11
I 0E 04 04 04 04 04 0E|K 11 12 14 18 14 12 11|L 10 10 10 10 10 10 1F|M 11 1B 15 15 11 11 11
N 11 11 19 15 13 11 11|O 0E 11 11 11 11 11 0E|P 1E 11 11 1E 10 10 10|Q 0E 11 11 11 15 12 0D
R 1E 11 11 1E 14 12 11|S 0F 10 10 0E 01 01 1E|T 1F 04 04 04 04 04 04|U 11 11 11 11 11 11 0E
V 11 11 11 11 11 0A 04|W 11 11 11 15 15 1B 11|X 11 11 0A 04 0A 11 11|Y 11 11 0A 04 04 04 04
a 00 00 0E 01 0F 11 0F|b 10 10 1E 11 11 11 1E|h 10 10 16 19 11 11 11|n 00 00 16 19 11 11 11
o 00 00 0E 11 11 11 0E|r 00 00 16 19 10 10 10|x 00 00 11 0A 04 0A 11|y 00 00 11 11 0F 01 0E
σ 00 00 0F 12 11 11 0E|Σ 1F 10 08 04 08 10 1F|² 0C 02 04 08 0E 00 00|' 04 04 08 00 00 00 00
% 18 19 02 04 08 13 03|# 0A 0A 1F 0A 1F 0A 0A|/ 00 01 02 04 08 10 00|? 0E 11 01 02 04 00 04
- 00 00 00 1F 00 00 00|= 00 00 1F 00 1F 00 00|0 0E 11 13 15 19 11 0E|1 04 0C 04 04 04 04 0E
2 0E 11 01 02 04 08 1F|3 1F 02 04 02 01 11 0E|4 02 06 0A 12 1F 02 02|5 1F 10 1E 01 01 11 0E
6 06 08 10 1E 11 11 0E|7 1F 01 02 04 08 08 08|8 0E 11 11 0E 11 11 0E|9 0E 11 11 0F 01 02 0C
$X_BAR 0E 00 11 0A 04 0A 11|$Y_BAR 0E 00 11 11 0F 01 0E
""".trim().lines().flatMap { it.split('|') }.associate { row ->
    row[0] to row.drop(2).split(' ').map { it.toInt(16) }
}
