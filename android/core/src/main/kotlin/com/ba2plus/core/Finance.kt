package com.ba2plus.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.expm1
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.ln1p
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt

/** A calculator error, shown as "Error n". Numbers follow the BA II Plus manual. */
class CalcError(val code: Int) : Exception("Error $code")

const val ERR_OVERFLOW = 1
const val ERR_ARGUMENT = 2
const val ERR_PENDING = 3
const val ERR_RANGE = 4
const val ERR_NO_SOLUTION = 5
const val ERR_DATE = 6
const val ERR_ITERATIONS = 7

private val DIGITS_13 = MathContext(13, RoundingMode.HALF_UP)

/** The device keeps 13 significant digits; anything outside ±9.99E99 is an overflow. */
fun r13(x: Double): Double {
    if (!x.isFinite() || abs(x) >= 1e100) throw CalcError(ERR_OVERFLOW)
    return if (x == 0.0 || abs(x) < 1e-99) 0.0 else BigDecimal(x).round(DIGITS_13).toDouble()
}

fun roundTo(x: Double, decimals: Int): Double =
    BigDecimal(x).round(DIGITS_13).setScale(decimals, RoundingMode.HALF_UP).toDouble()

/** Present value of 1 paid at the end of each of [n] periods, where g = ln(1 + rate). */
private fun annuity(g: Double, n: Double) = if (g == 0.0) n else -expm1(-g * n) / expm1(g)

/**
 * Finds the rate where [f] of ln(1 + rate) is zero, searching outwards from 0% so that the
 * solution closest to zero wins. Returns null when no such rate is found.
 */
private fun solveRate(f: (Double) -> Double): Double? {
    val f0 = f(0.0)
    if (f0 == 0.0) return 0.0
    class End(val dir: Int) { var g = 0.0; var value = f0; var open = true }
    val ends = listOf(End(1), End(-1))
    var g = 0.005
    while (g < 12) {
        for (end in ends) {
            if (!end.open) continue
            val next = end.dir * g
            val value = f(next)
            if (!value.isFinite()) { end.open = false; continue }
            if (sign(value) != sign(end.value)) {
                var a = end.g
                var b = next
                repeat(100) {
                    val mid = (a + b) / 2
                    if (sign(f(mid)) == sign(end.value)) a = mid else b = mid
                }
                return expm1((a + b) / 2)
            }
            end.g = next
            end.value = value
        }
        g = max(g + 0.005, g * 1.03)
    }
    return null
}

data class Tvm(
    val n: Double, val iy: Double, val pv: Double, val pmt: Double, val fv: Double,
    val py: Double, val cy: Double, val begin: Boolean,
) {
    /** ln(1 + interest rate per payment period). */
    private val g: Double
        get() {
            val x = iy / 100 / cy
            if (x <= -1) throw CalcError(ERR_NO_SOLUTION)
            return ln1p(x) * cy / py
        }
    val rate get() = expm1(g)
    private fun due(g: Double) = if (begin) exp(g) else 1.0

    fun solvePV() = -(pmt * annuity(g, n) * due(g) + fv * exp(-g * n))
    fun solveFV() = -(pv + pmt * annuity(g, n) * due(g)) * exp(g * n)
    fun solvePMT(): Double {
        val a = annuity(g, n) * due(g)
        if (a == 0.0) throw CalcError(ERR_OVERFLOW)
        return -(pv + fv * exp(-g * n)) / a
    }

    fun solveN(): Double {
        val i = rate
        if (i == 0.0) return if (pmt == 0.0) throw CalcError(ERR_OVERFLOW) else -(pv + fv) / pmt
        val p = pmt * due(g) / i
        val ratio = (p - fv) / (p + pv)
        if (!(ratio > 0) || !ratio.isFinite()) throw CalcError(ERR_NO_SOLUTION)
        return ln(ratio) / g
    }

    fun solveIY(): Double {
        val signs = listOf(pv, n * pmt, fv).filter { it != 0.0 }.map { sign(it) }.toSet()
        if (n <= 0 || signs.size < 2) throw CalcError(ERR_NO_SOLUTION)
        val i = solveRate { g -> pv + pmt * annuity(g, n) * due(g) + fv * exp(-g * n) }
            ?: throw CalcError(ERR_ITERATIONS)
        return 100 * cy * expm1(ln1p(i) * py / cy)
    }

    /** Balance after each payment, rounding as the device does (PMT and interest to [decimals]). */
    private fun balance(payments: Int, decimals: Int): Double {
        val i = rate
        val p = roundTo(pmt, decimals)
        var bal = roundTo(pv, decimals)
        for (m in 1..payments) {
            val interest = if (begin && m == 1) 0.0 else roundTo(roundTo(-i * bal, 12), decimals)
            bal = roundTo(bal - interest + p, decimals)
        }
        return bal
    }

    data class Amortization(val balance: Double, val principal: Double, val interest: Double)

    fun amortize(p1: Int, p2: Int, decimals: Int): Amortization {
        if (p2 < p1) throw CalcError(ERR_ARGUMENT)
        val end = balance(p2, decimals)
        val principal = end - balance(p1 - 1, decimals)
        return Amortization(end, principal, (p2 - p1 + 1) * roundTo(pmt, decimals) - principal)
    }
}

data class CashFlow(val amount: Double, val count: Int)

private fun presentValue(g: Double, first: Double, flows: List<CashFlow>): Double {
    var total = first
    var time = 0
    for (flow in flows) {
        if (flow.amount != 0.0) total += flow.amount * annuity(g, flow.count.toDouble()) * exp(-g * time)
        time += flow.count
    }
    return total
}

fun npv(ratePercent: Double, first: Double, flows: List<CashFlow>): Double {
    if (ratePercent <= -100) throw CalcError(ERR_NO_SOLUTION)
    return presentValue(ln1p(ratePercent / 100), first, flows)
}

fun irr(first: Double, flows: List<CashFlow>): Double {
    val all = (listOf(CashFlow(first, 1)) + flows).dropWhile { it.amount == 0.0 }
    val signs = all.map { sign(it.amount) }.filter { it != 0.0 }.toSet()
    if (signs.size < 2) throw CalcError(ERR_NO_SOLUTION)
    // Leading zero flows only shift time, so start at the first real one.
    val head = all.first()
    val rest = listOf(CashFlow(head.amount, head.count - 1)).filter { it.count > 0 } + all.drop(1)
    val rate = solveRate { g -> presentValue(g, head.amount, rest) } ?: throw CalcError(ERR_ITERATIONS)
    return rate * 100
}

fun days360(from: LocalDate, to: LocalDate): Int {
    val d1 = if (from.dayOfMonth == 31) 30 else from.dayOfMonth
    val d2 = if (to.dayOfMonth == 31 && d1 == 30) 30 else to.dayOfMonth
    return (to.year - from.year) * 360 + (to.monthValue - from.monthValue) * 30 + (d2 - d1)
}

fun daysActual(from: LocalDate, to: LocalDate): Int = ChronoUnit.DAYS.between(from, to).toInt()

class Bond(
    settle: LocalDate, redeem: LocalDate, couponRate: Double,
    private val redemption: Double, private val perYear: Int, use360: Boolean,
) {
    private val coupon = couponRate / perYear
    private val coupons: Int
    private val accruedShare: Double // A / E
    private val remainShare: Double  // DSC / E

    init {
        if (!redeem.isAfter(settle)) throw CalcError(ERR_DATE)
        val endOfMonth = redeem.dayOfMonth == redeem.lengthOfMonth()
        fun couponDate(k: Int): LocalDate {
            val date = redeem.minusMonths(k * 12L / perYear)
            return if (endOfMonth) YearMonth.from(date).atEndOfMonth() else date
        }
        var k = 1
        while (couponDate(k).isAfter(settle)) k++
        coupons = k
        val previous = couponDate(k)
        if (use360) {
            accruedShare = days360(previous, settle) * perYear / 360.0
            remainShare = 1 - accruedShare
        } else {
            val period = daysActual(previous, couponDate(k - 1)).toDouble()
            accruedShare = daysActual(previous, settle) / period
            remainShare = daysActual(settle, couponDate(k - 1)) / period
        }
    }

    val accrued get() = coupon * accruedShare

    private fun priceAt(g: Double): Double =
        redemption * exp(-g * (coupons - 1 + remainShare)) +
            (1..coupons).sumOf { coupon * exp(-g * (it - 1 + remainShare)) } - accrued

    fun price(yieldPercent: Double): Double {
        val y = yieldPercent / 100 / perYear
        if (y <= -1) throw CalcError(ERR_NO_SOLUTION)
        if (coupons == 1) return (redemption + coupon) / (1 + remainShare * y) - accrued
        return priceAt(ln1p(y))
    }

    fun yieldFor(price: Double): Double {
        if (coupons == 1) return ((redemption + coupon) / (price + accrued) - 1) / remainShare * perYear * 100
        val y = solveRate { g -> priceAt(g) - price } ?: throw CalcError(ERR_ITERATIONS)
        return y * perYear * 100
    }
}

enum class Depreciation(val label: String) { SL("SL"), SYD("SYD"), DB("DB"), DBX("DBX") }

data class DepreciationYear(val amount: Double, val bookValue: Double, val depreciable: Double)

fun depreciate(
    method: Depreciation, percent: Double, life: Double, startMonth: Double,
    cost: Double, salvage: Double, year: Int, decimals: Int,
): DepreciationYear {
    val cst = roundTo(cost, decimals)
    val sal = roundTo(salvage, decimals)
    if (sal > cst) throw CalcError(ERR_ARGUMENT)
    if (method != Depreciation.SL && life != floor(life)) throw CalcError(ERR_RANGE)
    val firstYear = (13 - startMonth) / 12
    val base = cst - sal
    val digits = life * (life + 1) / 2
    var book = cst
    var amount = 0.0
    var y = 0
    while (y < year) {
        y++
        val left = book - sal
        if (left <= 0) { amount = 0.0; break }
        val share = if (y == 1) firstYear else 1.0
        val elapsed = if (y == 1) 0.0 else firstYear + y - 2
        val declining = book * percent / 100 / life
        amount = when (method) {
            Depreciation.SL -> base / life * share
            Depreciation.SYD -> if (y == 1) life * base / digits * share else (life + 2 - y - firstYear) * base / digits
            Depreciation.DB -> minOf(declining, left) * share
            Depreciation.DBX -> minOf(max(declining, left / max(life - elapsed, 1e-9)), left) * share
        }
        val isLast = firstYear + y - 1 >= life - 1e-9
        amount = if (isLast) left else minOf(roundTo(amount, decimals), left)
        book = roundTo(book - amount, decimals)
    }
    return DepreciationYear(roundTo(amount, decimals), book, roundTo(book - sal, decimals))
}

enum class Regression(val label: String) { LIN("LIN"), LN("Ln"), EXP("EXP"), PWR("PWR"), ONE_VAR("1-V") }

class Statistics(private val model: Regression, points: List<Pair<Double, Double>>) {
    private val oneVar = model == Regression.ONE_VAR
    private val xs: List<Double>
    private val ys: List<Double>
    private val weights: List<Double>

    init {
        if (points.isEmpty()) throw CalcError(ERR_OVERFLOW)
        val logX = model == Regression.LN || model == Regression.PWR
        val logY = model == Regression.EXP || model == Regression.PWR
        xs = points.map { if (logX) safeLn(it.first) else it.first }
        ys = points.map { if (oneVar) 0.0 else if (logY) safeLn(it.second) else it.second }
        weights = points.map { if (oneVar) it.second else 1.0 }
    }

    private fun safeLn(v: Double) = if (v > 0) ln(v) else throw CalcError(ERR_ARGUMENT)
    private fun sum(f: (Int) -> Double) = xs.indices.sumOf { weights[it] * f(it) }

    val n = weights.sum()
    val sumX = sum { xs[it] }
    val sumX2 = sum { xs[it] * xs[it] }
    val sumY = sum { ys[it] }
    val sumY2 = sum { ys[it] * ys[it] }
    val sumXY = sum { xs[it] * ys[it] }
    val meanX get() = divide(sumX, n)
    val meanY get() = divide(sumY, n)
    private val varX get() = sum { (xs[it] - meanX).pow(2) }
    private val varY get() = sum { (ys[it] - meanY).pow(2) }
    val sampleX get() = sqrt(divide(varX, n - 1))
    val sampleY get() = sqrt(divide(varY, n - 1))
    val populationX get() = sqrt(divide(varX, n))
    val populationY get() = sqrt(divide(varY, n))

    private fun divide(a: Double, b: Double) = if (b <= 0.0) throw CalcError(ERR_OVERFLOW) else a / b
    private val slope get() = divide(sum { (xs[it] - meanX) * (ys[it] - meanY) }, varX)
    private val intercept get() = meanY - slope * meanX

    val a get() = if (model == Regression.EXP || model == Regression.PWR) exp(intercept) else intercept
    val b get() = if (model == Regression.EXP) exp(slope) else slope
    val r get() = divide(slope * populationX, populationY)

    fun predictY(x: Double): Double {
        val t = if (model == Regression.LN || model == Regression.PWR) safeLn(x) else x
        val y = intercept + slope * t
        return if (model == Regression.EXP || model == Regression.PWR) exp(y) else y
    }

    fun predictX(y: Double): Double {
        val t = if (model == Regression.EXP || model == Regression.PWR) safeLn(y) else y
        if (slope == 0.0) throw CalcError(ERR_OVERFLOW)
        val x = (t - intercept) / slope
        return if (model == Regression.LN || model == Regression.PWR) exp(x) else x
    }
}
