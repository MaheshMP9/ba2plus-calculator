package com.ba2plus.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.random.Random

/** Behaviour around the edges: errors, formats, clearing, memory and randomized checks. */
class CalculatorTest {
    private fun shows(script: String, expected: String, calc: Calculator = Calculator()) {
        calc.press(script)
        assertEquals(script, expected, calc.display.text)
    }

    @Test fun errors() {
        shows("1 ÷ 0 =", "Error 1")
        shows("0 1/x", "Error 1")
        shows("90 @TAN", "Error 1")
        shows("4 +|− √x", "Error 2")
        shows("70 @x!", "Error 2")
        shows("69 @x!", "1.711225 98")
        shows("8 +|− yˣ .5 =", "Error 2")
        shows("8 +|− yˣ ( 3 1/x ) =", "-2.00")
        shows("( ( ( ( ( ( ( ( ( ( ( ( ( ( ( (", "Error 3")
        shows("@P/Y 0 ENTER", "Error 4")
        shows("@AMORT 0 ENTER", "Error 4")
        shows("@FORMAT 10 ENTER", "Error 4")
        shows("10 N 100 PV 100 FV CPT I/Y", "Error 5")
        shows("CF 100 ENTER ↓ 5 ENTER IRR CPT", "Error 5")
        shows("@DATE 13.0199 ENTER", "Error 6")
        shows("@DATE 2.3001 ENTER", "Error 6")
        shows("@DATE 1.011999 ENTER", "Error 6")
        shows("@STAT ↓", "Error 1")
        shows("@AMORT 5 ENTER ↓ ↓", "Error 2")
    }

    @Test fun errorBlocksKeysUntilCleared() {
        val calc = Calculator()
        shows("5 + 1 ÷ 0 = 7", "Error 1", calc)
        assertEquals(Outcome.IGNORED, calc.press(Key.D7))
        shows("CE", "0.00", calc)
        shows("2 + 2 =", "4.00", calc)
        shows("@DATE 13.0199 ENTER CE", "DT1= 12-31-1990", calc)
    }

    @Test fun typing() {
        shows("0 0 5", "5")
        shows("12345678901", "1,234,567,890")
        shows("1.2.3", "1.23")
        shows("5 − +|− 3 =", "8.00")
        shows("5 + − 2 =", "3.00")
        shows("2 + 3 = 7", "7")
        shows("( 2 + 3 ) 4 =", "20.00")
        shows("2 × ( 3 + 4", "4")
        shows("2 × ( 3 + 4 =", "14.00")
        shows(".1 + .2 − .3 =", "0.00")
        shows("1 ÷ 3 × 3 =", "1.00")
        shows("5 + 6 CE 7 =", "12.00")
        shows("5 + 6 CE CE", "0.00")
    }

    @Test fun formats() {
        shows("9999999999 + 1 =", "1. 10")
        shows("123456789.126 =", "123,456,789.1")
        shows("@FORMAT 0 ENTER @QUIT 1234567890 =", "1,234,567,890.")
        shows("@FORMAT 9 ENTER @QUIT 1 ÷ 8 =", "0.125")
        shows("@FORMAT 9 ENTER @QUIT 2 ÷ 3 =", "0.666666667")
        shows("@FORMAT ↓ @SET", "RAD")
        shows("@FORMAT ↓ ↓ @SET", "EUR 31-12-1990")
        shows("@FORMAT ↓ ↓ ↓ @SET", "EUR 1.000,00")
        shows("@FORMAT ↓ ↓ ↓ @SET @QUIT 1234.5 =", "1.234,50")
        shows("@FORMAT ↓ ↓ @SET @DATE 4.0196 ENTER", "DT1= 4-01-1996")
        shows("@FORMAT ↓ ↓ ↓ ↓ @SET @QUIT 3 + 2 × 4 =", "11.00")
        shows("@FORMAT ↓ ↓ ↓ ↓ @SET @QUIT 2 + 3 yˣ 2 × 2 =", "20.00")
        shows("3 + 2 × 4 =", "20.00")
    }

    @Test fun clearing() {
        val calc = Calculator()
        shows("5 N RCL N", "N= 5.00", calc)
        shows("@QUIT RCL N", "N= 5.00", calc)
        shows("CF 12 ENTER 99 CE CE", "CFo= 12.00", calc)
        shows("CE", "0.00", calc)
        shows("@CLR_TVM RCL N", "N= 0.00", calc)
        shows("CF 7 N", "CFo 7.00", calc)
        shows("CE", "CFo= 12.00", calc)
        shows("@RESET @QUIT CF", "CFo= 12.00", calc)
    }

    @Test fun powerKeyKeepsMemory() {
        val calc = Calculator()
        shows("42 STO 5 ON", "", calc)
        assertFalse(calc.display.isOn)
        assertEquals(Outcome.IGNORED, calc.press(Key.D5))
        shows("ON", "0.00", calc)
        shows("RCL 5", "42.00", calc)
    }

    @Test fun memoryArithmetic() = shows("10 STO 1 3 STO × 1 2 STO − 1 STO yˣ 1 RCL 1", "784.00")

    @Test fun savedStateSurvives() {
        val calc = Calculator()
        calc.press("30 @xP/Y N 8.5 I/Y 42 STO 5 CF -7000 ENTER ↓ 3000 ENTER ↓ 4 ENTER @DATA 1 ENTER ↓ 2 ENTER @FORMAT 4 ENTER")
        val copy = Calculator().apply { restore(calc.save()) }
        assertEquals(calc.save(), copy.save())
        shows("RCL 5", "42.0000", copy)
        shows("CF ↓ ↓", "F01= 4.0000", copy)
        Calculator().restore("garbage\nv\tnope\t1\nf\tx\ty\n") // must not throw
    }

    @Test fun randomSeedRepeats() {
        val calc = Calculator()
        calc.press("7 STO @RAND @FORMAT 9 ENTER @QUIT @RAND")
        val first = calc.display.text
        calc.press("@QUIT 7 STO @RAND @RAND")
        assertEquals(first, calc.display.text)
    }

    @Test fun indicators() {
        val calc = Calculator()
        calc.press("2ND")
        assertTrue(Indicator.SECOND in calc.display.indicators)
        calc.press("BGN".let { "PMT" })
        calc.press("@SET")
        assertTrue(Indicator.BGN in calc.display.indicators && Indicator.SET in calc.display.indicators)
        calc.press("CF 5 ENTER")
        assertTrue(calc.display.indicators.containsAll(setOf(Indicator.ENTER, Indicator.ENTERED, Indicator.ARROWS)))
        calc.press("↓ 9 ENTER")
        assertTrue(calc.display.indicators.containsAll(setOf(Indicator.DEL, Indicator.INS)))
    }

    /** Payments checked against a period-by-period balance; rates and terms solved back again. */
    @Test fun randomLoans() {
        val random = Random(42)
        repeat(4000) {
            val n = random.nextInt(2, 480).toDouble()
            val py = listOf(1.0, 2.0, 4.0, 12.0).random(random)
            val cy = listOf(py, 2.0, 12.0).random(random)
            val iy = random.nextDouble(0.01, 30.0)
            val pv = random.nextInt(100, 1_000_000).toDouble()
            val fv = if (random.nextBoolean()) 0.0 else -random.nextInt(1, 1_000_000).toDouble()
            val begin = random.nextBoolean()
            val base = Tvm(n, iy, pv, 0.0, fv, py, cy, begin)
            val loan = base.copy(pmt = base.solvePMT())
            val i = (1 + iy / 100 / cy).pow(cy / py) - 1
            var balance = pv
            repeat(n.toInt()) { balance = if (begin) (balance + loan.pmt) * (1 + i) else balance * (1 + i) + loan.pmt }
            val scale = (abs(pv) + abs(fv)) * max(1.0, (1 + i).pow(n))
            assertTrue("$loan", abs(balance + fv) / scale < 1e-9)
            if (loan.pmt < 0) assertEquals("$loan", iy, loan.solveIY(), 1e-5)
            assertEquals("$loan", pv, loan.solvePV(), 1e-4)
        }
    }

    /** No sequence of keys may crash the calculator or leave it unable to draw. */
    @Test fun randomKeysNeverCrash() {
        val random = Random(7)
        repeat(300) {
            val calc = Calculator()
            val history = mutableListOf<Key>()
            repeat(400) {
                val key = if (random.nextInt(25) == 0) Key.CE else Key.entries.random(random)
                history += key
                try {
                    calc.press(key)
                    calc.display
                } catch (e: Throwable) {
                    throw AssertionError("after ${history.takeLast(25)}", e)
                }
            }
            Calculator().restore(calc.save())
        }
    }
}
