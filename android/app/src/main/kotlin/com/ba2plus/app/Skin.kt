package com.ba2plus.app

import androidx.compose.ui.graphics.Color
import com.ba2plus.core.Key

/** Colours of one key: a gradient from top to bottom, its text, and an optional outline. */
data class KeyPaint(val top: Color, val bottom: Color, val text: Color, val outline: Color = Color.Transparent)

/** The two looks, taken from photos of the standard and the Professional device. */
enum class Skin(
    val title: String,
    val bodyTop: Color, val bodyBottom: Color, val edge: Color,
    val plateTop: Color, val plateBottom: Color, val plateText: Color, val accent: Color,
    val bezel: Color, val secondText: Color,
    private val dark: KeyPaint, private val number: KeyPaint, private val money: KeyPaint, private val shift: KeyPaint,
    val tallEquals: Boolean,
) {
    CLASSIC(
        "Classic",
        Color(0xFF1D1D20), Color(0xFF0E0E10), Color(0xFF85827F),
        Color(0xFF97999C), Color(0xFF77797C), Color(0xFF121214), Color(0xFF121214),
        Color(0xFFF7F8F7), Color(0xFFE6D3A1),
        dark = KeyPaint(Color(0xFF35363A), Color(0xFF1F2023), Color(0xFFF4F4F2)),
        number = KeyPaint(Color(0xFF9B9693), Color(0xFF7C7774), Color(0xFFFFFFFF)),
        money = KeyPaint(Color(0xFFFFFFFF), Color(0xFFDEDEDC), Color(0xFF17181A)),
        shift = KeyPaint(Color(0xFFEBD7A4), Color(0xFFCDB377), Color(0xFF2B2413)),
        tallEquals = false,
    ),
    PROFESSIONAL(
        "Professional",
        Color(0xFF1B1C1F), Color(0xFF131416), Color(0xFF2C2D31),
        Color(0xFF1B1C1F), Color(0xFF18191B), Color(0xFFF2F2F0), Color(0xFFE0453A),
        Color(0xFF3A3C40), Color(0xFFC4C6C9),
        dark = KeyPaint(Color(0xFF303136), Color(0xFF222327), Color(0xFFF2F2F0)),
        number = KeyPaint(Color(0xFF303136), Color(0xFF222327), Color(0xFFF2F2F0)),
        money = KeyPaint(Color(0xFF303136), Color(0xFF222327), Color(0xFFF2F2F0), Color(0xFFE6E6E4)),
        shift = KeyPaint(Color(0xFF303136), Color(0xFF222327), Color(0xFFF2F2F0)),
        tallEquals = true,
    );

    fun paint(key: Key): KeyPaint = when {
        key == Key.SECOND -> shift
        key in moneyKeys -> money
        key.digit != null || key == Key.DOT || key == Key.SIGN -> number
        else -> dark
    }

    companion object {
        private val moneyKeys = setOf(Key.N, Key.IY, Key.PV, Key.PMT, Key.FV)
        val lcdTop = Color(0xFFA3AF97)
        val lcdBottom = Color(0xFF8E9B82)
        val ink = Color(0xFF161A15)

        /** Marks the next key in a lesson. Blue, because no key in either skin is. */
        val nextKey = Color(0xFF38A9FF)
    }
}
