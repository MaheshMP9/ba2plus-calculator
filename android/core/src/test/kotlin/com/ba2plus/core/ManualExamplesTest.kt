package com.ba2plus.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Worked examples from the device manual: keystrokes in, display out. */
class ManualExamplesTest {
    /** Each line is `keys => expected display`; an empty expectation is not checked. */
    private fun run(script: String, calc: Calculator = Calculator()): Calculator {
        for (line in script.trimIndent().lines().filter { it.isNotBlank() }) {
            val (keys, expected) = line.split("=>").map { it.trim() }
            calc.press(keys)
            assertEquals("after: $keys", expected, calc.display.text)
        }
        return calc
    }

    @Test fun lessonsMatchTheCalculator() {
        assertEquals("ids are unique", lessons.size, lessons.map { it.id }.toSet().size)
        for (lesson in lessons) {
            val calc = Calculator()
            for (step in lesson.steps) {
                step.keys.forEach { assertTrue("${lesson.id}: $it", calc.press(it) != Outcome.IGNORED) }
                assertEquals("${lesson.id}: ${step.script}", step.expect, calc.display.text)
            }
        }
    }

    @Test fun math() = run("""
        6 + 4 = => 10.00
        6 − 4 = => 2.00
        6 × 4 = => 24.00
        6 ÷ 4 = => 1.50
        3 yˣ 1.25 = => 3.95
        7 × ( 3 + 5 ) = => 56.00
        453 × 4 % = => 18.12
        14 ÷ 25 % = => 56.00
        498 + 7 % => 34.86
        = => 532.86
        69.99 − 10 % => 7.00
        = => 62.99
        6.3 x² => 39.69
        52 @nCr 5 = => 2,598,960.00
        8 @nPr 3 = => 336.00
        15.5 √x => 3.94
        3.2 1/x => 0.31
        5 @x! => 120.00
        203.45 LN => 5.32
        .69315 @eˣ => 2.00
        2 ÷ 3 = @ROUND => 0.67
        × 3 = => 2.01
        11.54 @SIN => 0.20
        120 @COS => -0.50
        76 @TAN => 4.01
        .2 INV @SIN => 11.54
        -.5 INV @COS => 120.00
        4 INV @TAN => 75.96
        .5 @HYP @SIN => 0.52
        .5 @HYP @COS => 1.13
        .5 @HYP @TAN => 0.46
        5 @HYP INV @SIN => 2.31
        5 @HYP INV @COS => 2.29
        .5 @HYP INV @TAN => 0.55
    """).let { }

    @Test fun constants() = run("""
        3 × @K 8 = => 24.00
        7 = => 56.00
        45 = => 360.00
        100 + @K 5 % = => 105.00
        200 = => 210.00
        10 − @K 4 = => 6.00
        1 = => -3.00
        5 + 1 = => 6.00
    """).let { }

    @Test fun loans() = run("""
        @RESET ENTER => RST 0.00
        30 @xP/Y N => N= 360.00
        8.5 I/Y => I/Y= 8.50
        75000 PV => PV= 75,000.00
        CPT PMT => PMT= -576.69
        @P/Y 4 ENTER => P/Y= 4.00
        @QUIT => 0.00
        30 @xP/Y N => N= 120.00
        CPT PMT => PMT= -1,732.71
        @RESET ENTER 4 @xP/Y N => N= 48.00
        13.51 I/Y -125 PMT CPT PV => PV= 4,615.73
        + 5100 +|− = => -484.27
        @RESET ENTER 24 N 20 I/Y -525 PV CPT PMT => PMT= 26.72
        @RESET ENTER @P/Y => P/Y= 12.00
        ↓ 4 ENTER => C/Y= 4.00
        @BGN @SET => BGN
        @QUIT 10 @xP/Y N 7 I/Y 25000 FV CPT PMT => PMT= -143.92
        CPT N => N= 120.00
        CPT I/Y => I/Y= 7.00
        CPT PV => PV= 0.00
    """).let { }

    @Test fun annuities() = run("""
        @RESET ENTER @P/Y 1 ENTER @QUIT 20 N 5 I/Y 10000 FV CPT PV => PV= -3,768.89
        @CLR_TVM 10 N 10 I/Y -20000 PMT CPT PV => PV= 122,891.34
        @BGN @SET @QUIT CPT PV => PV= 135,180.48
        @CLR_TVM 5 N 15 I/Y -36000 PMT CPT PV => PV= 138,779.22
        @CLR_TVM 46 N 22 ÷ 12 = I/Y => I/Y= 1.83
        -6500 FV CPT PV => PV= 2,818.22
        -1200 PMT CPT PV => PV= 40,573.18
        110 ÷ 15 % = => 733.33
        + 110 = => 843.33
    """).let { }

    @Test fun variableFlowsInMemory() = run("""
        @RESET ENTER @P/Y 1 ENTER @QUIT 10 I/Y -5000 FV 1 N CPT PV => PV= 4,545.45
        STO 1 -7000 FV 2 N CPT PV => PV= 5,785.12
        STO + 1 -8000 FV 3 N CPT PV => PV= 6,010.52
        STO + 1 -10000 FV 4 N CPT PV => PV= 6,830.13
        STO + 1 RCL 1 => 23,171.23
        − 23000 = => 171.23
    """).let { }

    @Test fun bondYieldThenEffectiveRate() = run("""
        @RESET ENTER @P/Y 2 ENTER @QUIT 13 N -852.5 PV 9 % ÷ 2 × 1000 = => 45.00
        PMT => PMT= 45.00
        1000 FV CPT I/Y => I/Y= 12.37
        STO 1 @ICONV @CLR_WORK => NOM= 0.00
        RCL 1 ENTER => NOM= 12.37
        ↓ ↓ 2 ENTER => C/Y= 2.00
        ↑ CPT => EFF= 12.75
        ↑ CPT => NOM= 12.37
    """).let { }

    @Test fun amortization() = run("""
        @RESET ENTER 30 @xP/Y N 9.125 I/Y 120000 PV CPT PMT => PMT= -976.36
        @AMORT ↓ 9 ENTER ↓ => BAL= 119,407.46
        ↓ => PRN= -592.54
        ↓ => INT= -8,194.70
        ↓ 10 ENTER => P1= 10.00
        ↓ 21 ENTER ↓ => BAL= 118,551.85
        ↓ => PRN= -855.61
        ↓ => INT= -10,860.71
        ↓ CPT => P1= 22.00
        ↓ => P2= 33.00
        ↓ => BAL= 117,614.86
        ↓ => PRN= -936.99
        ↓ => INT= -10,779.33
        @RESET ENTER 30 @xP/Y N 10 I/Y 82000 PV CPT PMT => PMT= -719.61
        @AMORT ↓ 5 @xP/Y ENTER => P2= 60.00
        ↓ => BAL= 79,190.83
        ↓ ↓ => INT= -40,367.43
        @RESET ENTER @P/Y ↓ 2 ENTER @QUIT 20 @xP/Y N 13 I/Y 60000 PV CPT PMT => PMT= -688.52
        @AMORT ↓ 5 @xP/Y ENTER ↓ => BAL= 55,389.85
    """).let { }

    @Test fun cashFlowsWithEditing() = run("""
        @RESET ENTER CF => CFo= 0.00
        -7000 ENTER ↓ 3000 ENTER ↓ ↓ 5000 ENTER ↓ 4 ENTER ↓ 4000 ENTER ↓ => F03= 1.00
        ↑ => C03= 4,000.00
        @DEL => C03= 0.00
        ↑ ↑ => C02= 5,000.00
        @INS 4000 ENTER => C02= 4,000.00
        ↓ => F02= 1.00
        ↓ => C03= 5,000.00
        ↓ => F03= 4.00
        NPV 20 ENTER => I= 20.00
        ↓ => NPV 0.00
        CPT => NPV= 7,266.44
        IRR => IRR 0.00
        CPT => IRR= 52.71
    """).let { }

    @Test fun unevenLease() = run("""
        @RESET ENTER CF ↓ => C01= 0.00
        ↓ 3 ENTER ↓ -5000 ENTER ↓ 8 ENTER ↓ ↓ 3 ENTER ↓ -6000 ENTER ↓ 9 ENTER => F04= 9.00
        ↓ ↓ 2 ENTER ↓ -7000 ENTER ↓ 10 ENTER => F06= 10.00
        NPV 10 ÷ 12 ENTER => I= 0.83
        ↓ CPT => NPV= -138,088.44
        STO 0 => NPV -138,088.44
        @BGN @SET @QUIT RCL 0 +|− PV => PV= 138,088.44
        10 I/Y 36 N CPT PMT => PMT= -4,418.90
    """).let { }

    @Test fun bond() = run("""
        @RESET ENTER @BOND => SDT= 12-31-1990
        6.1296 ENTER ↓ 7 ENTER ↓ 12.3197 ENTER ↓ ↓ @SET => 360
        ↓ ↓ 8 ENTER ↓ CPT => PRI= 98.56
        ↓ => AI= 3.15
        ↑ ↑ CPT => YLD= 8.00
    """).let { }

    @Test fun depreciation() = run("""
        @RESET ENTER @DEPR => SL
        @SET @SET @SET => DBX= 200.00
        ↓ 7 ENTER ↓ 5.5 ENTER ↓ 100000 ENTER ↓ ↓ => YR= 1.00
        ↓ => DEP= 17,857.14
        ↓ => RBV= 82,142.86
        ↓ => RDV= 82,142.86
        ↓ ↓ ↓ ↓ ↓ ↓ CPT => YR= 2.00
        ↓ => DEP= 23,469.39
        ↓ => RBV= 58,673.47
        @DEPR @SET @CLR_WORK ↓ 31.5 ENTER ↓ 3.5 ENTER ↓ 1000000 ENTER ↓ ↓ CPT ↓ => DEP= 31,746.03
        ↓ => RBV= 943,121.69
    """).let { }

    @Test fun oneVariableStatistics() = run("""
        @DATA @CLR_WORK 63 ENTER ↓ => Y01= 1.00
        ↓ 69 ENTER ↓ 2 ENTER ↓ 71 ENTER ↓ ↓ 74 ENTER ↓ 3 ENTER ↓ 72 ENTER ↓ ↓ 66 ENTER ↓ ↓ 76 ENTER => X07= 76.00
        @STAT @CLR_WORK @SET @SET @SET @SET => 1-V
        ↓ => n= 10.00
        ↓ => x̄= 70.80
        ↓ => Sx= 4.08
    """).let { }

    @Test fun twoVariableStatistics() = run("""
        @DATA 7 ENTER ↓ 99000 ENTER ↓ 12 ENTER ↓ 152000 ENTER ↓ 4 ENTER ↓ 81000 ENTER => Y03= 81,000.00
        ↓ 5 ENTER ↓ 98000 ENTER ↓ 11 ENTER ↓ 145000 ENTER ↓ 9 ENTER ↓ 112000 ENTER => Y06= 112,000.00
        @STAT ↓ ↓ ↓ ↓ ↓ ↓ ↓ ↓ => a= 47,115.38
        ↓ => b= 8,423.08
        ↓ => r= 0.96
        ↓ 10 ENTER ↓ CPT => Y'= 131,346.15
        115000 ENTER ↑ CPT => X'= 8.06
    """).let { }

    @Test fun smallWorksheets() = run("""
        @DELTA @CLR_WORK 658 ENTER ↓ 700 ENTER ↓ CPT => %CH= 6.38
        -7 ENTER ↑ CPT => NEW= 611.94
        @CLR_WORK 500 ENTER ↓ 750 ENTER ↓ ↓ 5 ENTER ↑ CPT => %CH= 8.45
        ↓ CPT => #PD= 5.00
        @DATE @CLR_WORK 1.0496 ENTER ↓ 3.0196 ENTER ↓ CPT => DBD= 57.00
        ↑ CPT => DT2= FRI 3-01-1996
        ↑ CPT => DT1= THU 1-04-1996
        @MEM 95 ENTER => M0= 95.00
        × 2 ENTER => M0= 190.00
        ↓ => M1= 0.00
        @MEM @CLR_WORK => M0= 0.00
    """).let { }
}
