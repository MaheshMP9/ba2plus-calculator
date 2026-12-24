package com.ba2plus.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.DateTimeException
import java.time.LocalDate
import kotlin.math.abs

/** Turns numbers and dates into the text on the 10-digit display. */
internal data class DisplayFormat(val decimals: Int, val euroSeparators: Boolean, val euroDates: Boolean) {
    private val floating get() = decimals == 9
    private val point get() = if (euroSeparators) ',' else '.'
    private val comma get() = if (euroSeparators) '.' else ','

    fun number(x: Double): String {
        if (x == 0.0) return if (floating || decimals == 0) "0$point" else "0$point" + "0".repeat(decimals)
        val exact = BigDecimal(x).round(MathContext(13, RoundingMode.HALF_UP))
        if (abs(x) >= 9_999_999_999.5 || (floating && abs(x) < 1e-9)) return scientific(exact)
        val wholeDigits = exact.abs().toBigInteger().toString().length
        val places = minOf(decimals, 10 - wholeDigits).coerceAtLeast(0)
        var rounded = exact.setScale(places, RoundingMode.HALF_UP)
        if (rounded.signum() == 0) rounded = rounded.abs()
        val plain = rounded.toPlainString()
        return group(if (floating && '.' in plain) plain.trimEnd('0') else plain, forcePoint = true)
    }

    private fun scientific(x: BigDecimal): String {
        val short = x.round(MathContext(7, RoundingMode.HALF_UP))
        val exponent = short.precision() - short.scale() - 1
        val mantissa = short.movePointLeft(exponent).stripTrailingZeros().toPlainString()
        return group(mantissa, forcePoint = true) + " " + exponent
    }

    /** Text while the user is typing: grouped, but otherwise exactly what was keyed. */
    fun typed(entry: String) = group(entry, forcePoint = false)

    private fun group(plain: String, forcePoint: Boolean): String {
        val negative = plain.startsWith("-")
        val whole = plain.removePrefix("-").substringBefore('.')
        val fraction = if ('.' in plain) plain.substringAfter('.') else null
        val grouped = whole.reversed().chunked(3).joinToString(comma.toString()).reversed()
        return buildString {
            if (negative) append('-')
            append(grouped)
            if (fraction != null || forcePoint) append(point)
            append(fraction.orEmpty())
        }
    }

    fun date(date: LocalDate): String {
        val month = date.monthValue
        val day = date.dayOfMonth
        val (first, second) = if (euroDates) day to month else month to day
        return "$first-${second.toString().padStart(2, '0')}-${date.year}"
    }

    /** MM.DDYY (or DD.MMYY) as keyed by the user. Years 50–99 are 19xx and 00–49 are 20xx. */
    fun parseDate(x: Double): LocalDate {
        val scaled = BigDecimal(x).round(MathContext(13)).movePointRight(4).stripTrailingZeros()
        if (scaled.signum() <= 0 || scaled.scale() > 0) throw CalcError(ERR_DATE)
        val n = scaled.toLong()
        val first = (n / 10_000).toInt()
        val second = (n / 100 % 100).toInt()
        val yy = (n % 100).toInt()
        val (month, day) = if (euroDates) second to first else first to second
        return try {
            LocalDate.of(if (yy >= 50) 1900 + yy else 2000 + yy, month, day)
        } catch (_: DateTimeException) {
            throw CalcError(ERR_DATE)
        }
    }

    fun dateToNumber(date: LocalDate): Double {
        val (first, second) =
            if (euroDates) date.dayOfMonth to date.monthValue else date.monthValue to date.dayOfMonth
        return BigDecimal(first * 10_000 + second * 100 + date.year % 100).movePointLeft(4).toDouble()
    }
}
