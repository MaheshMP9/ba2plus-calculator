package com.ba2plus.core

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.expm1
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.ln1p
import kotlin.math.pow

enum class Worksheet { PY, BGN, AMORT, CF, NPV, IRR, BOND, DEPR, DATA, STAT, PCT, ICONV, DATE, PROFIT, BRKEVN, MEM, FORMAT, RESET }

/**
 * One line of a worksheet. A line can be entered (ENTER), computed (CPT), computed by itself
 * whenever it is shown (auto), or be a setting that 2ND SET steps through.
 */
internal class Line(
    val id: String,
    val label: String = id,
    val value: () -> Double = { 0.0 },
    val enter: ((Double) -> Unit)? = null,
    val compute: (() -> Double)? = null,
    val auto: Boolean = false,
    val cycle: (() -> Unit)? = null,
    val isDate: Boolean = false,
    val showsValue: Boolean = true,
    val sample: String = "",
)

/** Everything the device keeps in its constant memory, plus the formulas behind each worksheet. */
internal class Memory {
    val v = defaults.toMutableMap()
    val flows = mutableListOf<CashFlow>()
    val points = mutableListOf<Pair<Double, Double>>()

    operator fun get(id: String) = v.getValue(id)
    operator fun set(id: String, x: Double) { v[id] = x }
    fun reset(vararg ids: String) = ids.forEach { v[it] = defaults.getValue(it) }

    fun resetAll() {
        v.putAll(defaults)
        flows.clear()
        points.clear()
    }

    val decimals get() = this["DEC"].toInt()
    val format get() = DisplayFormat(decimals, this["SEP"] == 1.0, this["DATES"] == 1.0)

    fun tvm() = Tvm(this["N"], this["I/Y"], this["PV"], this["PMT"], this["FV"], this["P/Y"], this["C/Y"], this["BGN"] == 1.0)

    fun computeTvm(id: String): Double = with(tvm()) {
        when (id) {
            "N" -> solveN()
            "I/Y" -> solveIY()
            "PV" -> solvePV()
            "PMT" -> solvePMT()
            else -> solveFV()
        }
    }

    private fun range(ok: Boolean) { if (!ok) throw CalcError(ERR_RANGE) }
    private fun whole(x: Double, max: Double = 9999.0) = range(x >= 1 && x <= max && x == floor(x))

    private fun field(
        id: String, label: String = id, compute: (() -> Double)? = null, check: (Double) -> Unit = {},
    ) = Line(id, label, { this[id] }, { check(it); this[id] = it }, compute)

    private fun auto(id: String, label: String = id, compute: () -> Double) =
        Line(id, label, compute = compute, auto = true)

    private fun setting(id: String, options: Int, label: String, sample: String = "") =
        Line(id, label, cycle = { this[id] = (this[id] + 1) % options }, showsValue = false, sample = sample)

    private fun date(id: String) = LocalDate.ofEpochDay(this[id].toLong())

    private fun dateField(id: String, compute: (() -> Double)? = null) = Line(
        id, id, { format.dateToNumber(date(id)) },
        { this[id] = format.parseDate(it).toEpochDay().toDouble() }, compute, isDate = true,
    )

    fun dateText(id: String) = format.date(date(id))
    fun weekday(id: String): String =
        date(id).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US).uppercase(Locale.US).take(3)

    fun lines(sheet: Worksheet): List<Line> = when (sheet) {
        Worksheet.PY -> listOf(
            Line("P/Y", value = { this["P/Y"] }, enter = { range(it > 0); this["P/Y"] = it; this["C/Y"] = it }),
            field("C/Y") { range(it > 0) },
        )
        Worksheet.BGN -> listOf(setting("BGN", 2, if (this["BGN"] == 1.0) "BGN" else "END"))
        Worksheet.AMORT -> amortLines()
        Worksheet.CF -> flowLines()
        Worksheet.NPV -> listOf(
            field("I"),
            Line("NPV", value = { this["NPV"] }, compute = { npv(this["I"], this["CFo"], flows) }),
        )
        Worksheet.IRR -> listOf(Line("IRR", value = { this["IRR"] }, compute = { irr(this["CFo"], flows) }))
        Worksheet.BOND -> bondLines()
        Worksheet.DEPR -> depreciationLines()
        Worksheet.DATA -> dataLines()
        Worksheet.STAT -> statLines()
        Worksheet.PCT -> percentLines()
        Worksheet.ICONV -> listOf(
            field("NOM", compute = {
                positive(1 + this["EFF"] / 100)
                100 * this["IC/Y"] * expm1(ln1p(this["EFF"] / 100) / this["IC/Y"])
            }),
            field("EFF", compute = {
                val x = this["NOM"] / 100 / this["IC/Y"]
                positive(1 + x)
                100 * expm1(this["IC/Y"] * ln1p(x))
            }),
            field("IC/Y", "C/Y") { range(it > 0) },
        )
        Worksheet.DATE -> dateLines()
        Worksheet.PROFIT -> listOf(
            field("PCST", "CST", { this["SEL"] * (1 - this["MAR"] / 100) }),
            field("SEL", compute = { divide(this["PCST"], 1 - this["MAR"] / 100) }),
            field("MAR", compute = { 100 * divide(this["SEL"] - this["PCST"], this["SEL"]) }),
        )
        Worksheet.BRKEVN -> listOf(
            field("FC", compute = { (this["P"] - this["VC"]) * this["Q"] - this["PFT"] }),
            field("VC", compute = { this["P"] - divide(this["PFT"] + this["FC"], this["Q"]) }),
            field("P", compute = { this["VC"] + divide(this["PFT"] + this["FC"], this["Q"]) }),
            field("PFT", compute = { (this["P"] - this["VC"]) * this["Q"] - this["FC"] }),
            field("Q", compute = { divide(this["PFT"] + this["FC"], this["P"] - this["VC"]) }),
        )
        Worksheet.MEM -> (0..9).map { field("M$it") }
        Worksheet.FORMAT -> listOf(
            field("DEC") { range(it in 0.0..9.0 && it == floor(it)) },
            setting("RAD", 2, if (this["RAD"] == 1.0) "RAD" else "DEG"),
            // US and EUR appear twice, so these two settings also show a sample.
            if (this["DATES"] == 1.0) setting("DATES", 2, "EUR", "31-12-1990") else setting("DATES", 2, "US", "12-31-1990"),
            if (this["SEP"] == 1.0) setting("SEP", 2, "EUR", "1.000,00") else setting("SEP", 2, "US", "1,000.00"),
            setting("AOS", 2, if (this["AOS"] == 1.0) "AOS" else "Chn"),
        )
        Worksheet.RESET -> listOf(Line("RST", "RST ?", showsValue = false, enter = { resetAll() }))
    }

    private fun divide(a: Double, b: Double) = if (b == 0.0) throw CalcError(ERR_OVERFLOW) else a / b
    private fun positive(x: Double) { if (x <= 0) throw CalcError(ERR_NO_SOLUTION) }

    private fun amortLines(): List<Line> {
        fun result() = tvm().amortize(this["P1"].toInt(), this["P2"].toInt(), decimals)
        fun nextRange() {
            val length = this["P2"] - this["P1"] + 1
            range(length >= 1 && this["P2"] + length <= 9999)
            this["P1"] = this["P2"] + 1
            this["P2"] = this["P1"] + length - 1
        }
        return listOf(
            field("P1", compute = { nextRange(); this["P1"] }, check = ::whole),
            field("P2", compute = { nextRange(); this["P2"] }, check = ::whole),
            auto("BAL") { result().balance },
            auto("PRN") { result().principal },
            auto("INT") { result().interest },
        )
    }

    private fun two(n: Int) = n.toString().padStart(2, '0')

    private fun flowLines(): List<Line> = listOf(field("CFo")) + (1..minOf(flows.size + 1, MAX_FLOWS)).flatMap { n ->
        fun flow() = flows.getOrElse(n - 1) { CashFlow(0.0, 1) }
        fun put(flow: CashFlow) { if (n > flows.size) flows += flow else flows[n - 1] = flow }
        listOf(
            Line("C${two(n)}", value = { flow().amount }, enter = { put(flow().copy(amount = it)) }),
            Line("F${two(n)}", value = { flow().count.toDouble() }, enter = { whole(it); put(flow().copy(count = it.toInt())) }),
        )
    }

    private fun dataLines(): List<Line> = (1..minOf(points.size + 1, MAX_POINTS)).flatMap { n ->
        fun point() = points.getOrElse(n - 1) { 0.0 to if (n > points.size) 0.0 else 1.0 }
        fun put(p: Pair<Double, Double>) { if (n > points.size) points += p else points[n - 1] = p }
        listOf(
            Line("X${two(n)}", value = { point().first }, enter = { x -> put(x to if (n > points.size) 1.0 else point().second) }),
            Line("Y${two(n)}", value = { point().second }, enter = { y -> put(point().first to y) }),
        )
    }

    private fun bondLines(): List<Line> {
        fun bond() = Bond(date("SDT"), date("RDT"), this["CPN"], this["RV"], this["FREQ"].toInt(), this["B360"] == 1.0)
        return listOf(
            dateField("SDT"),
            field("CPN") { range(it >= 0) },
            dateField("RDT"),
            field("RV") { range(it >= 0) },
            setting("B360", 2, if (this["B360"] == 1.0) "360" else "ACT"),
            Line("FREQ", "${this["FREQ"].toInt()}/Y", cycle = { this["FREQ"] = 3 - this["FREQ"] }, showsValue = false),
            field("YLD", compute = { bond().yieldFor(this["PRI"].also { range(it > 0) }) }),
            field("PRI", compute = { bond().price(this["YLD"]) }) { range(it > 0) },
            auto("AI") { bond().accrued },
        )
    }

    private fun depreciationLines(): List<Line> {
        val method = Depreciation.entries[this["DMETH"].toInt()]
        fun year() = depreciate(
            method, this["DB%"], this["LIF"], this["M01"], this["CST"], this["SAL"], this["YR"].toInt(), decimals,
        )
        val hasPercent = method == Depreciation.DB || method == Depreciation.DBX
        val next = { this["DMETH"] = (this["DMETH"] + 1) % Depreciation.entries.size }
        return listOf(
            if (hasPercent) {
                Line("DMETH", method.label, { this["DB%"] }, { range(it > 0); this["DB%"] = it }, cycle = next)
            } else {
                Line("DMETH", method.label, cycle = next, showsValue = false)
            },
            field("LIF") { range(it > 0) },
            field("M01") { range(it >= 1 && it < 13) },
            field("CST") { range(it >= 0) },
            field("SAL") { range(it >= 0) },
            field("YR", compute = { (this["YR"] + 1).also { this["YR"] = it } }, check = ::whole),
            auto("DEP") { year().amount },
            auto("RBV") { year().bookValue },
            auto("RDV") { year().depreciable },
        )
    }

    private fun statLines(): List<Line> {
        val model = Regression.entries[this["SMETH"].toInt()]
        fun s() = Statistics(model, points)
        val two = model != Regression.ONE_VAR
        return buildList {
            add(Line("SMETH", model.label, cycle = { this@Memory["SMETH"] = (this@Memory["SMETH"] + 1) % 5 }, showsValue = false))
            add(auto("n") { s().n })
            add(auto("x̄") { s().meanX })
            add(auto("Sx") { s().sampleX })
            add(auto("σx") { s().populationX })
            if (two) {
                add(auto("ȳ") { s().meanY })
                add(auto("Sy") { s().sampleY })
                add(auto("σy") { s().populationY })
                add(auto("a") { s().a })
                add(auto("b") { s().b })
                add(auto("r") { s().r })
                add(field("X'", compute = { s().predictX(this@Memory["Y'"]) }))
                add(field("Y'", compute = { s().predictY(this@Memory["X'"]) }))
            }
            add(auto("Σx", "ΣX") { s().sumX })
            add(auto("Σx²", "ΣX²") { s().sumX2 })
            if (two) {
                add(auto("Σy", "ΣY") { s().sumY })
                add(auto("Σy²", "ΣY²") { s().sumY2 })
                add(auto("Σxy", "ΣXY") { s().sumXY })
            }
        }
    }

    private fun percentLines(): List<Line> {
        fun growth(): Double = (1 + this["%CH"] / 100).pow(this["#PD"])
        return listOf(
            field("OLD", compute = { divide(this["NEW"], growth()) }),
            field("NEW", compute = { this["OLD"] * growth() }),
            field("%CH", compute = {
                val ratio = divide(this["NEW"], this["OLD"])
                if (this["#PD"] == 1.0) 100 * (ratio - 1)
                else { positive(ratio); 100 * expm1(divide(ln(ratio), this["#PD"])) }
            }),
            field("#PD", compute = {
                val ratio = divide(this["NEW"], this["OLD"])
                positive(ratio)
                positive(1 + this["%CH"] / 100)
                divide(ln(ratio), ln1p(this["%CH"] / 100))
            }),
        )
    }

    private fun dateLines(): List<Line> {
        val use360 = this["D360"] == 1.0
        fun shifted(from: String, days: Double): Double {
            if (use360) throw CalcError(ERR_ARGUMENT) // the device only does this with ACT
            val date = date(from).plusDays(days.toLong())
            range(date.year in 1950..2049)
            return date.toEpochDay().toDouble()
        }
        fun computed(id: String, days: () -> Double, from: String): () -> Double = {
            this[id] = shifted(from, days())
            format.dateToNumber(date(id))
        }
        return listOf(
            dateField("DT1", computed("DT1", { -this["DBD"] }, "DT2")),
            dateField("DT2", computed("DT2", { this["DBD"] }, "DT1")),
            field("DBD", compute = {
                (if (use360) days360(date("DT1"), date("DT2")) else daysActual(date("DT1"), date("DT2"))).toDouble()
            }) { range(it == floor(it) && it in -40_000.0..40_000.0) },
            setting("D360", 2, if (use360) "360" else "ACT"),
        )
    }

    fun clear(sheet: Worksheet) = when (sheet) {
        Worksheet.PY -> reset("P/Y", "C/Y")
        Worksheet.BGN -> reset("BGN")
        Worksheet.AMORT -> reset("P1", "P2")
        Worksheet.CF -> { flows.clear(); reset("CFo", "I", "NPV", "IRR") }
        Worksheet.NPV -> reset("I", "NPV")
        Worksheet.IRR -> reset("IRR")
        Worksheet.BOND -> reset("RV", "CPN", "YLD", "PRI")
        Worksheet.DEPR -> reset("LIF", "M01", "YR", "CST", "SAL")
        Worksheet.DATA -> { points.clear(); reset("X'", "Y'") }
        Worksheet.STAT -> reset("SMETH", "X'", "Y'")
        Worksheet.PCT -> reset("OLD", "NEW", "%CH", "#PD")
        Worksheet.ICONV -> reset("NOM", "EFF")
        Worksheet.DATE -> reset("DT1", "DT2", "DBD")
        Worksheet.PROFIT -> reset("PCST", "SEL", "MAR")
        Worksheet.BRKEVN -> reset("FC", "VC", "P", "PFT", "Q")
        Worksheet.MEM -> reset(*Array(10) { "M$it" })
        Worksheet.FORMAT, Worksheet.RESET -> Unit
    }

    companion object {
        const val MAX_FLOWS = 24
        const val MAX_POINTS = 50
        private val day0 = LocalDate.of(1990, 12, 31).toEpochDay().toDouble()
        val defaults: Map<String, Double> = buildMap {
            listOf(
                "N", "I/Y", "PV", "PMT", "FV", "BGN", "CFo", "I", "NPV", "IRR", "CPN", "B360", "YLD", "PRI", "DMETH",
                "CST", "SAL", "SMETH", "X'", "Y'", "OLD", "NEW", "%CH", "NOM", "EFF", "DBD", "D360", "PCST", "SEL",
                "MAR", "FC", "VC", "P", "PFT", "Q", "RAD", "DATES", "SEP", "AOS", "ANS",
            ).forEach { put(it, 0.0) }
            repeat(10) { put("M$it", 0.0) }
            listOf("P1", "P2", "LIF", "M01", "YR", "#PD").forEach { put(it, 1.0) }
            listOf("P/Y", "C/Y", "IC/Y").forEach { put(it, 12.0) }
            listOf("SDT", "RDT", "DT1", "DT2").forEach { put(it, day0) }
            put("RV", 100.0); put("FREQ", 2.0); put("DB%", 200.0); put("DEC", 2.0)
        }
        val tvmKeys = mapOf(Key.N to "N", Key.IY to "I/Y", Key.PV to "PV", Key.PMT to "PMT", Key.FV to "FV")
    }
}
