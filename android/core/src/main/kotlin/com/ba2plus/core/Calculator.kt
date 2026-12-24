package com.ba2plus.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Random
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.acosh
import kotlin.math.asin
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.atanh
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

/** The small indicators along the top of the display. */
enum class Indicator(val text: String) {
    SECOND("2nd"), INV("INV"), HYP("HYP"), COMPUTE("COMPUTE"), ENTER("ENTER"), SET("SET"), ARROWS("↑↓"),
    DEL("DEL"), INS("INS"), BGN("BGN"), RAD("RAD"), ENTERED("◁"), COMPUTED("✱"),
}

data class Display(
    val label: String = "",
    val equals: Boolean = false,
    val value: String = "",
    val indicators: Set<Indicator> = emptySet(),
    val isOn: Boolean = true,
) {
    /** One-line form, e.g. `PMT= -576.69`. */
    val text: String get() = (label + (if (equals) "=" else "") + " " + value).trim()
}

/** What a key press did, so the interface can choose the matching haptic feedback. */
enum class Outcome { PRESSED, CONFIRMED, FAILED, IGNORED }

/** A key-by-key model of the BA II Plus. Feed it keys with [press] and read [display]. */
class Calculator {
    private enum class Op(val precedence: Int) { ADD(1), SUB(1), MUL(2), DIV(2), POW(3), NPR(4), NCR(4) }

    /** A number waiting for its second operand, or an open parenthesis when [op] is null. */
    private class Pending(val value: Double, val op: Op?)
    private class Constant(val op: Op, val value: Double, val percent: Boolean)

    /** Where the number on the display came from; decides what the next digit or operator does. */
    private enum class Source { NONE, TYPED, VALUE, GROUP, RESULT }

    private val mem = Memory()
    private var random = Random()

    private var isOn = true
    private var second = false
    private var inv = false
    private var hyp = false
    private var compute = false
    private var memoryKey: Key? = null // STO or RCL waiting for its digit
    private var memoryOp: Op? = null

    private val stack = ArrayDeque<Pending>()
    private var x = 0.0
    private var entry: String? = null
    private var source = Source.RESULT
    private var constantArmed = false
    private var constantPercent: Double? = null
    private var constant: Constant? = null

    private var sheet: Worksheet? = null
    private var index = 0
    private var label = ""        // TVM label (or RST) in standard mode
    private var assigned = false  // the number shown belongs to the label
    private var weekday = ""
    private val entered = mutableSetOf<String>()
    private val computed = mutableSetOf<String>()
    private var error: Int? = null

    // ── Keys ────────────────────────────────────────────────

    fun press(key: Key): Outcome {
        if (!isOn) {
            if (key != Key.ON) return Outcome.IGNORED
            isOn = true
            return Outcome.PRESSED
        }
        if (key == Key.ON) {
            goStandard()
            clearModifiers()
            isOn = false
            return Outcome.PRESSED
        }
        if (error != null) {
            if (key != Key.CE) return Outcome.IGNORED
            clearError()
            return Outcome.PRESSED
        }
        return try {
            dispatch(key)
        } catch (e: CalcError) {
            error = e.code
            stack.clear()
            entry = null
            clearModifiers()
            Outcome.FAILED
        }
    }

    fun press(script: String) = keys(script).forEach { press(it) }

    private fun dispatch(key: Key): Outcome {
        if (key == Key.SECOND) {
            second = !second
            return Outcome.PRESSED
        }
        if (key.digit == null && key !in setOf(Key.DOT, Key.BACK, Key.SIGN, Key.EQ)) constant = null
        if (memoryKey != null) return memory(key)
        if (compute) {
            compute = false
            Memory.tvmKeys[key]?.takeUnless { second }?.let { return computeTvm(it) }
        }
        if (second) {
            second = false
            return pressSecond(key)
        }
        return pressPrimary(key)
    }

    private fun pressPrimary(key: Key): Outcome {
        key.digit?.let { typeDigit('0' + it); return Outcome.PRESSED }
        Memory.tvmKeys[key]?.let { return storeTvm(it) }
        when (key) {
            Key.DOT -> typeDigit('.')
            Key.SIGN -> changeSign()
            Key.BACK -> return backspace()
            Key.ADD -> operator(Op.ADD)
            Key.SUB -> operator(Op.SUB)
            Key.MUL -> operator(Op.MUL)
            Key.DIV -> operator(Op.DIV)
            Key.POW -> operator(Op.POW)
            Key.LPAREN -> openParen()
            Key.RPAREN -> closeParen()
            Key.EQ -> { equals(); return Outcome.CONFIRMED }
            Key.PERCENT -> percent()
            Key.SQRT -> unary { if (it < 0) throw CalcError(ERR_ARGUMENT) else sqrt(it) }
            Key.SQUARE -> unary { it * it }
            Key.RECIP -> unary { if (it == 0.0) throw CalcError(ERR_OVERFLOW) else 1 / it }
            Key.LN -> unary { if (it <= 0) throw CalcError(ERR_ARGUMENT) else ln(it) }
            Key.INV -> inv = !inv
            Key.STO, Key.RCL -> { settle(); memoryKey = key }
            Key.CE -> clearEntry()
            Key.CF -> open(Worksheet.CF)
            Key.NPV -> open(Worksheet.NPV)
            Key.IRR -> open(Worksheet.IRR)
            Key.UP -> return move(-1)
            Key.DOWN -> return move(1)
            Key.ENTER -> return enter()
            Key.CPT -> return computeLine()
            else -> return Outcome.IGNORED
        }
        return Outcome.PRESSED
    }

    private fun pressSecond(key: Key): Outcome {
        when (key) {
            Key.CPT -> goStandard()
            Key.ENTER -> return cycleSetting()
            Key.UP -> return editList(insert = false)
            Key.DOWN -> return editList(insert = true)
            Key.N -> unary { it * mem["P/Y"] }
            Key.IY -> open(Worksheet.PY)
            Key.PV -> open(Worksheet.AMORT)
            Key.PMT -> open(Worksheet.BGN)
            Key.FV -> {
                mem.reset("N", "I/Y", "PV", "PMT", "FV")
                unmark("N", "I/Y", "PV", "PMT", "FV")
                goStandard()
            }
            Key.PERCENT -> constantArmed = stack.lastOrNull()?.op != null
            Key.DIV -> show(r13(random.nextDouble()))
            Key.INV -> hyp = !hyp
            Key.LPAREN -> trig(::sin, ::asin, ::sinh, ::asinh)
            Key.RPAREN -> trig(::cos, ::acos, ::cosh, ::acosh)
            Key.POW -> trig(::tan, ::atan, ::tanh, ::atanh, isTangent = true)
            Key.MUL -> unary(::factorial)
            Key.LN -> unary(::exp)
            Key.SUB -> operator(Op.NPR)
            Key.ADD -> operator(Op.NCR)
            Key.STO -> unary { if (mem.decimals == 9) BigDecimal(it).round(MathContext(10)).toDouble() else roundTo(it, mem.decimals) }
            Key.EQ -> show(mem["ANS"])
            Key.CE -> clearWorksheet()
            Key.D7 -> open(Worksheet.DATA)
            Key.D8 -> open(Worksheet.STAT)
            Key.D9 -> open(Worksheet.BOND)
            Key.D4 -> open(Worksheet.DEPR)
            Key.D5 -> open(Worksheet.PCT)
            Key.D6 -> open(Worksheet.BRKEVN)
            Key.D1 -> open(Worksheet.DATE)
            Key.D2 -> open(Worksheet.ICONV)
            Key.D3 -> open(Worksheet.PROFIT)
            Key.D0 -> open(Worksheet.MEM)
            Key.DOT -> open(Worksheet.FORMAT)
            Key.SIGN -> open(Worksheet.RESET)
            else -> return Outcome.IGNORED
        }
        return Outcome.PRESSED
    }

    private fun clearModifiers() {
        second = false; inv = false; hyp = false; compute = false
        memoryKey = null; memoryOp = null
    }

    // ── Typing and arithmetic ───────────────────────────────

    private fun touch() {
        assigned = false
        weekday = ""
        if (sheet == null) label = ""
    }

    private fun typeDigit(c: Char) {
        if (source == Source.GROUP) operator(Op.MUL) // (2 + 3) 4 means (2 + 3) × 4
        if (source == Source.RESULT) stack.clear()
        val old = entry?.takeIf { source == Source.TYPED } ?: "0"
        entry = when {
            c == '.' -> if ('.' in old) old else "$old."
            old.count(Char::isDigit) >= 10 -> old
            old == "0" -> "$c"
            old == "-0" -> "-$c"
            else -> old + c
        }
        x = entry!!.toDouble()
        source = Source.TYPED
        touch()
    }

    private fun backspace(): Outcome {
        val old = entry ?: return Outcome.IGNORED
        val cut = old.dropLast(1)
        entry = if (cut.isEmpty() || cut == "-") "0" else cut
        x = entry!!.toDouble()
        return Outcome.PRESSED
    }

    private fun changeSign() {
        if (source == Source.NONE) { entry = "0"; source = Source.TYPED }
        val old = entry
        if (old != null) {
            entry = if (old.startsWith("-")) old.drop(1) else "-$old"
            x = entry!!.toDouble()
        } else {
            x = if (x == 0.0) 0.0 else -x
        }
        touch()
    }

    /** Ends typing, keeping the number. */
    private fun settle() {
        if (source == Source.TYPED) source = Source.VALUE
        entry = null
    }

    /** Puts a finished number on the display, keeping any sum in progress. */
    private fun show(value: Double) {
        if (source != Source.RESULT) source = Source.VALUE
        x = value
        entry = null
        touch()
    }

    private fun unary(f: (Double) -> Double) {
        val result = f(x)
        if (result.isNaN()) throw CalcError(ERR_ARGUMENT)
        show(r13(result))
        inv = false; hyp = false
    }

    private fun trig(
        f: (Double) -> Double, inverse: (Double) -> Double,
        fh: (Double) -> Double, inverseH: (Double) -> Double, isTangent: Boolean = false,
    ) {
        val degrees = mem["RAD"] == 0.0
        unary { v ->
            when {
                hyp -> if (inv) inverseH(v) else fh(v)
                inv -> inverse(v).let { if (degrees) Math.toDegrees(it) else it }
                else -> {
                    val angle = if (degrees) Math.toRadians(v % 360) else v
                    if (isTangent && abs(cos(angle)) < 1e-13) throw CalcError(ERR_OVERFLOW)
                    f(angle).let { if (abs(it) < 1e-13) 0.0 else it }
                }
            }
        }
    }

    private fun factorial(n: Double): Double {
        if (n < 0 || n > 69 || n != floor(n)) throw CalcError(ERR_ARGUMENT)
        return (1..n.toInt()).fold(1.0) { a, b -> a * b }
    }

    private fun percent() {
        val top = stack.lastOrNull()
        val addOn = top?.op == Op.ADD || top?.op == Op.SUB
        if (constantArmed && addOn) constantPercent = x
        unary { if (addOn) top!!.value * it / 100 else it / 100 }
    }

    private fun apply(a: Double, op: Op, b: Double): Double {
        fun exact(f: (BigDecimal, BigDecimal) -> BigDecimal) = r13(f(BigDecimal.valueOf(a), BigDecimal.valueOf(b)).toDouble())
        val mc = MathContext(13, RoundingMode.HALF_UP)
        return when (op) {
            Op.ADD -> exact { p, q -> p.add(q, mc) }
            Op.SUB -> exact { p, q -> p.subtract(q, mc) }
            Op.MUL -> exact { p, q -> p.multiply(q, mc) }
            Op.DIV -> if (b == 0.0) throw CalcError(ERR_OVERFLOW) else exact { p, q -> p.divide(q, MathContext(13, RoundingMode.DOWN)) }
            Op.POW -> r13(power(a, b))
            Op.NPR -> r13(permutations(a, b))
            Op.NCR -> r13(permutations(a, b) / factorial(b))
        }
    }

    private fun power(a: Double, b: Double): Double {
        if (a == 0.0 && b < 0) throw CalcError(ERR_OVERFLOW)
        if (a >= 0 || b == floor(b)) return a.pow(b)
        // A negative number may also be raised to the reciprocal of an odd number.
        val root = 1 / b
        val nearest = root.roundToLong()
        if (abs(root - nearest) < 1e-9 * abs(root) && nearest % 2 != 0L) return -(-a).pow(b)
        throw CalcError(ERR_ARGUMENT)
    }

    private fun permutations(n: Double, r: Double): Double {
        if (n < 0 || r < 0 || r > n || n != floor(n) || r != floor(r) || r > 1e6) throw CalcError(ERR_ARGUMENT)
        var result = 1.0
        for (i in 0 until r.toInt()) {
            result *= n - i
            if (result > 1e200) throw CalcError(ERR_OVERFLOW)
        }
        return result
    }

    /** Works out waiting operations down to the nearest open parenthesis. */
    private fun reduce(minPrecedence: Int = 0) {
        while (true) {
            val op = stack.lastOrNull()?.op ?: return
            if (op.precedence < minPrecedence) return
            x = apply(stack.removeLast().value, op, x)
        }
    }

    private fun operator(op: Op) {
        if (source == Source.NONE && stack.lastOrNull()?.op != null) {
            x = stack.removeLast().value // a second operator replaces the first
        } else {
            reduce(if (mem["AOS"] == 1.0) op.precedence else 0)
        }
        push(Pending(x, op))
        inv = false; hyp = false
        constantArmed = false
        constantPercent = null
    }

    private fun push(item: Pending) {
        val same = stack.count { (it.op == null) == (item.op == null) }
        if (same >= if (item.op == null) 15 else 8) throw CalcError(ERR_PENDING)
        stack.addLast(item)
        entry = null
        source = Source.NONE
        touch()
    }

    private fun openParen() {
        if (source == Source.RESULT) stack.clear()
        else if (source != Source.NONE) operator(Op.MUL)
        push(Pending(0.0, null))
        x = 0.0
    }

    private fun closeParen() {
        if (stack.none { it.op == null }) return
        reduce()
        stack.removeLast()
        entry = null
        source = Source.GROUP
        touch()
    }

    private fun equals() {
        val repeat = constant
        if (stack.isEmpty() && repeat != null) {
            x = apply(x, repeat.op, if (repeat.percent) x * repeat.value / 100 else repeat.value)
        } else {
            val top = stack.lastOrNull()
            if (constantArmed && top?.op != null) {
                constant = Constant(top.op, constantPercent ?: x, constantPercent != null)
            }
            finish()
        }
        constantArmed = false
        constantPercent = null
        entry = null
        source = Source.RESULT
        mem["ANS"] = x
        touch()
    }

    /** Completes every waiting operation and closes all parentheses. */
    private fun finish() {
        while (stack.isNotEmpty()) {
            reduce()
            if (stack.isNotEmpty()) stack.removeLast()
        }
        entry = null
        source = Source.RESULT
    }

    // ── Clearing ────────────────────────────────────────────

    private fun goStandard() {
        sheet = null
        index = 0
        label = ""
        stack.clear()
        constantArmed = false
        constant = null
        inv = false; hyp = false
        x = 0.0
        entry = null
        source = Source.RESULT
        assigned = false
        weekday = ""
    }

    private fun clearEntry() {
        when {
            entry != null && x != 0.0 -> { entry = "0"; x = 0.0 }
            sheet == null -> goStandard()
            assigned || currentLine()?.showsValue == false -> goStandard()
            else -> showLine(index)
        }
        inv = false; hyp = false
    }

    private fun clearError() {
        error = null
        if (sheet == null) return goStandard()
        try {
            showLine(index)
        } catch (_: CalcError) {
            showLine(0)
        }
    }

    private fun clearWorksheet() {
        val current = sheet ?: return
        mem.clear(current)
        computed.clear()
        entered.clear()
        showLine(0)
    }

    // ── Memories ────────────────────────────────────────────

    private fun memory(key: Key): Outcome {
        val storing = memoryKey == Key.STO
        val op = memoryOp
        val digit = key.digit
        if (second) {
            second = false
            memoryKey = null
            memoryOp = null
            if (storing && key == Key.DIV) {
                if (x < 1 || x != floor(x)) throw CalcError(ERR_ARGUMENT)
                random = Random(x.toLong())
                return Outcome.CONFIRMED
            }
            return pressSecond(key)
        }
        if (digit != null) {
            memoryKey = null
            memoryOp = null
            if (storing) {
                mem["M$digit"] = if (op == null) x else apply(mem["M$digit"], op, x)
                assigned = false
                return Outcome.CONFIRMED
            }
            show(mem["M$digit"])
            return Outcome.PRESSED
        }
        val operators = mapOf(Key.ADD to Op.ADD, Key.SUB to Op.SUB, Key.MUL to Op.MUL, Key.DIV to Op.DIV, Key.POW to Op.POW)
        if (storing && op == null && key in operators) {
            memoryOp = operators[key]
            return Outcome.PRESSED
        }
        memoryKey = null
        memoryOp = null
        val tvm = Memory.tvmKeys[key]
        if (!storing && tvm != null) {
            show(mem[tvm])
            if (sheet == null) { label = tvm; assigned = true }
            return Outcome.PRESSED
        }
        return pressPrimary(key)
    }

    // ── Time value of money ─────────────────────────────────

    private fun unmark(vararg ids: String) {
        entered -= ids.toSet()
        computed -= ids.toSet()
    }

    private fun assign(id: String, value: Double, byComputing: Boolean) {
        x = value
        entry = null
        stack.clear()
        source = Source.RESULT
        mem["ANS"] = value
        unmark(id)
        (if (byComputing) computed else entered) += id
    }

    private fun storeTvm(id: String): Outcome {
        finish()
        mem[id] = x
        computed -= Memory.tvmKeys.values.toSet()
        assign(id, x, byComputing = false)
        weekday = ""
        assigned = sheet == null
        if (sheet == null) label = id
        return Outcome.CONFIRMED
    }

    private fun computeTvm(id: String): Outcome {
        val value = r13(mem.computeTvm(id))
        mem[id] = value
        assign(id, value, byComputing = true)
        label = id
        assigned = true
        return Outcome.CONFIRMED
    }

    // ── Worksheets ──────────────────────────────────────────

    private fun currentLine(): Line? = sheet?.let { mem.lines(it).getOrNull(index) }

    private fun open(target: Worksheet) {
        goStandard()
        sheet = target
        showLine(0)
    }

    private fun showLine(target: Int) {
        val line = mem.lines(sheet!!)[target]
        val value = if (line.auto) r13(line.compute!!()) else line.value()
        index = target
        stack.clear()
        x = value
        entry = null
        source = Source.RESULT
        weekday = ""
        // A result that has not been worked out yet shows without its "=".
        assigned = line.auto || line.enter != null || line.id in computed
        if (line.auto) {
            mem["ANS"] = value
            computed += line.id
        }
    }

    private fun move(step: Int): Outcome {
        val lines = mem.lines(sheet ?: return Outcome.IGNORED)
        if (lines.size < 2) return Outcome.IGNORED
        showLine((index + step + lines.size) % lines.size)
        return Outcome.PRESSED
    }

    private fun invalidate() {
        val current = sheet ?: return
        computed -= mem.lines(current).map { it.id }.toSet()
        if (current == Worksheet.CF) computed -= setOf("NPV", "IRR")
        if (current == Worksheet.PY || current == Worksheet.BGN) computed -= Memory.tvmKeys.values.toSet()
    }

    private fun enter(): Outcome {
        val line = currentLine() ?: return Outcome.IGNORED
        val store = line.enter ?: return Outcome.IGNORED
        if (sheet == Worksheet.RESET) {
            store(0.0)
            entered.clear()
            computed.clear()
            goStandard()
            label = "RST"
            return Outcome.CONFIRMED
        }
        finish()
        store(x)
        invalidate()
        assign(line.id, x, byComputing = false)
        assigned = true
        return Outcome.CONFIRMED
    }

    private fun computeLine(): Outcome {
        if (sheet == null) {
            settle()
            compute = true
            return Outcome.PRESSED
        }
        val line = currentLine() ?: return Outcome.IGNORED
        val solve = line.compute?.takeUnless { line.auto } ?: return Outcome.IGNORED
        val value = r13(solve())
        val steps = sheet == Worksheet.AMORT || sheet == Worksheet.DEPR // CPT moves to the next range or year
        if (steps) invalidate()
        if (!steps && !line.isDate) mem[line.id] = value
        assign(line.id, value, byComputing = !steps)
        assigned = true
        weekday = if (line.isDate) mem.weekday(line.id) else ""
        return Outcome.CONFIRMED
    }

    private fun cycleSetting(): Outcome {
        val cycle = currentLine()?.cycle ?: return Outcome.IGNORED
        cycle()
        invalidate()
        showLine(index)
        return Outcome.CONFIRMED
    }

    /** Position in the cash-flow or data list that INS and DEL act on, or null. */
    private fun listPosition(): Int? = when (sheet) {
        Worksheet.CF -> if (index == 0) null else (index - 1) / 2
        Worksheet.DATA -> index / 2
        else -> null
    }

    private fun canDelete() = listPosition()?.let { it < if (sheet == Worksheet.CF) mem.flows.size else mem.points.size } ?: false
    private fun canInsert() = canDelete() &&
        if (sheet == Worksheet.CF) mem.flows.size < Memory.MAX_FLOWS else mem.points.size < Memory.MAX_POINTS

    private fun editList(insert: Boolean): Outcome {
        if (!(if (insert) canInsert() else canDelete())) return Outcome.IGNORED
        val at = listPosition()!!
        if (sheet == Worksheet.CF) {
            if (insert) mem.flows.add(at, CashFlow(0.0, 1)) else mem.flows.removeAt(at)
            invalidate()
            showLine(1 + 2 * at)
        } else {
            if (insert) mem.points.add(at, 0.0 to 1.0) else mem.points.removeAt(at)
            showLine(2 * at)
        }
        entered.clear()
        return Outcome.CONFIRMED
    }

    // ── Display ─────────────────────────────────────────────

    val display: Display
        get() {
            if (!isOn) return Display(isOn = false)
            error?.let { return Display(value = "Error $it", indicators = settingsIndicators()) }
            val line = currentLine()
            val id = line?.id ?: label
            val showsLabelValue = assigned && (line == null || line.showsValue)
            val value = when {
                entry != null -> mem.format.typed(entry!!)
                line != null && !line.showsValue && source == Source.RESULT && x == 0.0 -> line.sample
                showsLabelValue && line?.isDate == true -> listOf(weekday, mem.dateText(id)).filter { it.isNotEmpty() }.joinToString(" ")
                else -> mem.format.number(x)
            }
            return Display(line?.label ?: label, showsLabelValue && id.isNotEmpty(), value, indicators(line, id))
        }

    private fun settingsIndicators() = buildSet {
        if (mem["BGN"] == 1.0) add(Indicator.BGN)
        if (mem["RAD"] == 1.0) add(Indicator.RAD)
    }

    private fun indicators(line: Line?, id: String) = settingsIndicators() + buildSet {
        if (second) add(Indicator.SECOND)
        if (inv) add(Indicator.INV)
        if (hyp) add(Indicator.HYP)
        if (compute || (line?.compute != null && !line.auto)) add(Indicator.COMPUTE)
        if (line?.enter != null) add(Indicator.ENTER)
        if (line?.cycle != null) add(Indicator.SET)
        if (line != null && mem.lines(sheet!!).size > 1) add(Indicator.ARROWS)
        if (canDelete()) add(Indicator.DEL)
        if (canInsert()) add(Indicator.INS)
        if (assigned && id in entered) add(Indicator.ENTERED)
        if (assigned && id in computed) add(Indicator.COMPUTED)
    }

    // ── Constant memory ─────────────────────────────────────

    /** Everything the real device keeps while switched off, as text. */
    fun save(): String = buildString {
        mem.v.forEach { (id, value) -> append("v\t$id\t$value\n") }
        mem.flows.forEach { append("f\t${it.amount}\t${it.count}\n") }
        mem.points.forEach { append("p\t${it.first}\t${it.second}\n") }
    }

    /** Restores [save]'s text. Unknown or damaged lines are skipped. */
    fun restore(saved: String) {
        mem.resetAll()
        for (row in saved.lineSequence()) {
            val (kind, a, b) = row.split('\t').takeIf { it.size == 3 } ?: continue
            val second = b.toDoubleOrNull() ?: continue
            when (kind) {
                "v" -> if (a in Memory.defaults) mem[a] = second
                "f" -> a.toDoubleOrNull()?.let { if (mem.flows.size < Memory.MAX_FLOWS) mem.flows += CashFlow(it, second.toInt()) }
                "p" -> a.toDoubleOrNull()?.let { if (mem.points.size < Memory.MAX_POINTS) mem.points += it to second }
            }
        }
        goStandard()
    }
}
