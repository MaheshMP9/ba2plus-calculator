package com.ba2plus.core

/** Every physical key, with the text on the key and the 2ND function printed above it. */
enum class Key(val label: String, val second: String = "") {
    CPT("CPT", "QUIT"), ENTER("ENTER", "SET"), UP("↑", "DEL"), DOWN("↓", "INS"), ON("ON|OFF"),
    SECOND("2ND"), CF("CF"), NPV("NPV"), IRR("IRR"), BACK("→"),
    N("N", "xP/Y"), IY("I/Y", "P/Y"), PV("PV", "AMORT"), PMT("PMT", "BGN"), FV("FV", "CLR TVM"),
    PERCENT("%", "K"), SQRT("√x"), SQUARE("x²"), RECIP("1/x"), DIV("÷", "RAND"),
    INV("INV", "HYP"), LPAREN("(", "SIN"), RPAREN(")", "COS"), POW("yˣ", "TAN"), MUL("×", "x!"),
    LN("LN", "eˣ"), D7("7", "DATA"), D8("8", "STAT"), D9("9", "BOND"), SUB("−", "nPr"),
    STO("STO", "ROUND"), D4("4", "DEPR"), D5("5", "Δ%"), D6("6", "BRKEVN"), ADD("+", "nCr"),
    RCL("RCL"), D1("1", "DATE"), D2("2", "ICONV"), D3("3", "PROFIT"), EQ("=", "ANS"),
    CE("CE|C", "CLR WORK"), D0("0", "MEM"), DOT(".", "FORMAT"), SIGN("+|−", "RESET");

    /** 0–9 for the digit keys, otherwise null. */
    val digit: Int? get() = if (name.length == 2 && name[0] == 'D') name[1].digitToIntOrNull() else null
}

/**
 * Parses a keystroke script such as `"2ND QUIT 3 + 2 ="`. Plain numbers become digit keys, a
 * leading minus becomes a trailing +|− press, and a 2ND label stands for `2ND` plus its key when
 * written with a leading `@` (`@AMORT`).
 */
fun keys(script: String): List<Key> = script.trim().split(Regex("\\s+")).flatMap(::parseToken)

private val aliases = mapOf(
    "-" to Key.SUB, "*" to Key.MUL, "/" to Key.DIV, "+/-" to Key.SIGN, "UP" to Key.UP, "DOWN" to Key.DOWN,
    "BACK" to Key.BACK, "y^x" to Key.POW, "sqrt" to Key.SQRT, "x^2" to Key.SQUARE, "CE" to Key.CE, "ON" to Key.ON,
)
private val secondAliases = mapOf("e^x" to Key.LN, "DELTA" to Key.D5)

private fun parseToken(token: String): List<Key> {
    if (token.startsWith("@")) {
        val name = token.drop(1).replace('_', ' ')
        val key = secondAliases[name] ?: Key.entries.first { it.second == name }
        return listOf(Key.SECOND, key)
    }
    aliases[token]?.let { return listOf(it) }
    Key.entries.firstOrNull { it.label == token }?.let { return listOf(it) }
    require(token.matches(Regex("-?[0-9.]+"))) { "Unknown key: $token" }
    val typed = token.removePrefix("-").map { c -> if (c == '.') Key.DOT else Key.valueOf("D$c") }
    return if (token.startsWith("-")) typed + Key.SIGN else typed
}
