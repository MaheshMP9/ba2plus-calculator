package com.ba2plus.core

/** One instruction in a lesson: what to do, the keys to press, and what the display should then read. */
data class Step(val text: String, val script: String, val expect: String) {
    val keys: List<Key> = keys(script)
}

data class Lesson(
    val id: String, val group: String, val title: String,
    /** The problem being solved. */
    val goal: String,
    val steps: List<Step>,
    /** What the answer means. */
    val takeaway: String,
)

private const val BASICS = "Getting started"
private const val TVM = "Time value of money"
private const val FLOWS = "Cash flows, NPV and IRR"
private const val INVEST = "Bonds and depreciation"
private const val STATS = "Statistics"
private const val BUSINESS = "Business tools"

private val reset = Step("Start fresh: reset the calculator to its factory settings.", "@RESET ENTER", "RST 0.00")
private val quit = Step("Leave the worksheet and go back to normal mode.", "@QUIT", "0.00")
private val yearly = Step("This problem has one payment a year, so set P/Y to 1. C/Y follows along.", "@P/Y 1 ENTER", "P/Y= 1.00")

val lessons: List<Lesson> = listOf(
    Lesson(
        "first-sum", BASICS, "Your first sums",
        "Add, then see how the calculator treats a longer sum. As delivered, it works strictly from left to right.",
        listOf(
            Step("Clear anything left over with 2ND then CPT. The gold word above CPT is QUIT.", "@QUIT", "0.00"),
            Step("Add 6 and 4.", "6 + 4 =", "10.00"),
            Step("Now key 3 + 2 × 4. It adds first, because that is the order you typed.", "3 + 2 × 4 =", "20.00"),
            Step("Parentheses change the order: 7 × (3 + 5).", "7 × ( 3 + 5 ) =", "56.00"),
        ),
        "Left-to-right order is called Chn (chain). You can switch to algebraic order (AOS) under 2ND FORMAT.",
    ),
    Lesson(
        "fix-typo", BASICS, "Fixing a typing mistake",
        "You meant to work out 3 × 1234.56 but typed .86 at the end.",
        listOf(
            Step("Begin the sum.", "@QUIT 3 ×", "3.00"),
            Step("Type the wrong number.", "1234.86", "1,234.86"),
            Step("Press → twice to rub out the last two digits.", "BACK BACK", "1,234."),
            Step("Type the right digits.", "56", "1,234.56"),
            Step("Finish the sum.", "=", "3,703.68"),
        ),
        "→ removes one digit. CE|C clears the whole entry, and pressing it again clears the sum.",
    ),
    Lesson(
        "percent", BASICS, "Percentages, tax and discounts",
        "Find 4% of 453, add 7% tax to 498, and take 10% off 69.99.",
        listOf(
            Step("4% of 453.", "@QUIT 453 × 4 % =", "18.12"),
            Step("Add 7% tax. After +, the % key works out 7% of 498 for you.", "498 + 7 %", "34.86"),
            Step("Press = for the total.", "=", "532.86"),
            Step("Take 10% off 69.99.", "69.99 − 10 % =", "62.99"),
        ),
        "After + or −, % means “percent of the first number”. That makes tax, tips and discounts quick.",
    ),
    Lesson(
        "memory", BASICS, "Using the memories",
        "Keep a number for later in one of the ten memories, and add to it.",
        listOf(
            Step("Store 14.95 in memory 3.", "@QUIT 14.95 STO 3", "14.95"),
            Step("Add 5.05 to what is in memory 3. The display does not change.", "5.05 STO + 3", "5.05"),
            Step("Recall memory 3.", "RCL 3", "20.00"),
            Step("Clear memory 3 by storing zero in it.", "0 STO 3", "0.00"),
        ),
        "STO and RCL work with memories 0 to 9. 2ND MEM lists all ten.",
    ),
    Lesson(
        "last-answer", BASICS, "Reusing the last answer",
        "Work out 3 + 1, then use that answer as a power of 2.",
        listOf(
            Step("The first sum.", "@QUIT 3 + 1 =", "4.00"),
            Step("Start 2 to the power of…", "2 yˣ", "2.00"),
            Step("…the last answer. ANS is above the = key.", "@ANS", "4.00"),
            Step("Finish.", "=", "16.00"),
        ),
        "ANS also remembers worksheet results, so you can carry a payment or a price into another worksheet.",
    ),
    Lesson(
        "decimals", BASICS, "Changing the decimal places",
        "Show four decimal places instead of two, then change back.",
        listOf(
            Step("Open the format settings. DEC is the number of decimal places.", "@FORMAT", "DEC= 2.00"),
            Step("Type 4 and press ENTER.", "4 ENTER", "DEC= 4.0000"),
            Step("Go back and divide 2 by 3.", "@QUIT 2 ÷ 3 =", "0.6667"),
            Step("Set it back to 2.", "@FORMAT 2 ENTER", "DEC= 2.00"),
            Step("Leave the settings.", "@QUIT", "0.00"),
        ),
        "Only the display is rounded; the full number is kept. Enter 9 for as many decimals as needed.",
    ),
    Lesson(
        "mortgage-payment", TVM, "Monthly mortgage payment",
        "You borrow 75,000 for 30 years at 8.5% a year. What is the monthly payment?",
        listOf(
            reset,
            Step("Type 30 years, then 2ND xP/Y to turn years into 360 months. Store it in N.", "30 @xP/Y N", "N= 360.00"),
            Step("Enter the yearly interest rate.", "8.5 I/Y", "I/Y= 8.50"),
            Step("Enter the loan. It is money you receive, so it is positive.", "75000 PV", "PV= 75,000.00"),
            Step("Compute the payment: CPT, then PMT.", "CPT PMT", "PMT= -576.69"),
        ),
        "You pay 576.69 a month. It is negative because the money leaves your pocket.",
    ),
    Lesson(
        "mortgage-rate", TVM, "Finding an interest rate",
        "A 75,000 loan over 30 years costs 576.69 a month. What rate are you paying?",
        listOf(
            reset,
            Step("360 monthly payments.", "30 @xP/Y N", "N= 360.00"),
            Step("The loan you received.", "75000 PV", "PV= 75,000.00"),
            Step("The payment. Use +|− to make it negative, because you pay it.", "-576.69 PMT", "PMT= -576.69"),
            Step("Compute the rate.", "CPT I/Y", "I/Y= 8.50"),
        ),
        "The rate is 8.5% a year. If you see Error 5 here, the loan and the payment probably have the same sign.",
    ),
    Lesson(
        "savings-growth", TVM, "Growth of savings",
        "You put 5,000 in the bank at 5% a year. What is it worth after 20 years?",
        listOf(
            reset, yearly, quit,
            Step("20 years.", "20 N", "N= 20.00"),
            Step("5% interest.", "5 I/Y", "I/Y= 5.00"),
            Step("You pay the money in, so it is negative.", "-5000 PV", "PV= -5,000.00"),
            Step("Compute the future value.", "CPT FV", "FV= 13,266.49"),
        ),
        "Your 5,000 grows to 13,266.49.",
    ),
    Lesson(
        "retirement", TVM, "Saving at the start of each month",
        "You invest 200 at the beginning of every month for 20 years at 7.5%. How much will you have?",
        listOf(
            reset,
            Step("Payments come at the start of the month, so switch END to BGN.", "@BGN @SET", "BGN"),
            quit,
            Step("240 monthly deposits.", "20 @xP/Y N", "N= 240.00"),
            Step("The yearly rate.", "7.5 I/Y", "I/Y= 7.50"),
            Step("Each deposit is money paid out.", "-200 PMT", "PMT= -200.00"),
            Step("Compute the final amount.", "CPT FV", "FV= 111,438.31"),
        ),
        "You would have 111,438.31. Remember to set BGN back to END afterwards: most loans pay at the end of the period.",
    ),
    Lesson(
        "amortization", TVM, "Interest and balance over time",
        "A 120,000 mortgage at 9.125% for 30 years. How much is repaid in the first nine months?",
        listOf(
            reset,
            Step("360 monthly payments.", "30 @xP/Y N", "N= 360.00"),
            Step("The rate. The display rounds to 9.13, but 9.125 is kept.", "9.125 I/Y", "I/Y= 9.13"),
            Step("The loan.", "120000 PV", "PV= 120,000.00"),
            Step("Compute the payment.", "CPT PMT", "PMT= -976.36"),
            Step("Open the amortization worksheet. P1 is the first payment to look at.", "@AMORT", "P1= 1.00"),
            Step("Move down and set the last payment, P2, to 9.", "↓ 9 ENTER", "P2= 9.00"),
            Step("Move down for the balance still owed.", "↓", "BAL= 119,407.46"),
            Step("Down again for the loan repaid.", "↓", "PRN= -592.54"),
            Step("And again for the interest paid.", "↓", "INT= -8,194.70"),
        ),
        "Nine payments repay only 592.54 of the loan and cost 8,194.70 in interest. Press ↓ then CPT to jump to the next nine.",
    ),
    Lesson(
        "npv", FLOWS, "Is the machine worth it? (NPV)",
        "A machine costs 7,000 and earns 3,000 in year 1, 5,000 in years 2 to 5 and 4,000 in year 6. You want a 20% return.",
        listOf(
            reset,
            Step("Open the cash flow worksheet.", "CF", "CFo= 0.00"),
            Step("Enter the cost as a negative number.", "-7000 ENTER", "CFo= -7,000.00"),
            Step("Move down and enter year 1.", "↓ 3000 ENTER", "C01= 3,000.00"),
            Step("F01 is how many times that amount repeats. Leave it at 1.", "↓", "F01= 1.00"),
            Step("Enter 5,000 as the next amount.", "↓ 5000 ENTER", "C02= 5,000.00"),
            Step("It happens four years in a row.", "↓ 4 ENTER", "F02= 4.00"),
            Step("Enter the last year.", "↓ 4000 ENTER", "C03= 4,000.00"),
            Step("Press NPV and enter the 20% you want to earn.", "NPV 20 ENTER", "I= 20.00"),
            Step("Move down and compute.", "↓ CPT", "NPV= 7,625.99"),
        ),
        "The NPV is above zero, so the machine beats your 20% target by 7,625.99 in today's money.",
    ),
    Lesson(
        "irr", FLOWS, "What does it really earn? (IRR)",
        "The same machine, but the 4,000 arrives in year 2 and 5,000 in years 3 to 6. What yearly return does it give?",
        listOf(
            reset,
            Step("Enter the cost.", "CF -7000 ENTER", "CFo= -7,000.00"),
            Step("Year 1.", "↓ 3000 ENTER", "C01= 3,000.00"),
            Step("Skip past F01 and enter year 2.", "↓ ↓ 4000 ENTER", "C02= 4,000.00"),
            Step("Skip past F02 and enter 5,000.", "↓ ↓ 5000 ENTER", "C03= 5,000.00"),
            Step("Four years of it.", "↓ 4 ENTER", "F03= 4.00"),
            Step("Press IRR, then CPT.", "IRR CPT", "IRR= 52.71"),
        ),
        "The machine returns 52.71% a year. IRR needs at least one amount out and one in, otherwise you get Error 5.",
    ),
    Lesson(
        "bond", INVEST, "Price of a bond",
        "A 7% bond pays twice a year and matures on 31 Dec 1997. You buy on 12 June 1996 and want an 8% yield.",
        listOf(
            reset,
            Step("Open the bond worksheet and type the purchase date as MM.DDYY.", "@BOND 6.1296 ENTER", "SDT= 6-12-1996"),
            Step("The coupon rate.", "↓ 7 ENTER", "CPN= 7.00"),
            Step("The maturity date.", "↓ 12.3197 ENTER", "RDT= 12-31-1997"),
            Step("The redemption value stays at 100% of par.", "↓", "RV= 100.00"),
            Step("Move to the day count and switch it to 30/360.", "↓ @SET", "360"),
            Step("Two coupons a year is already set.", "↓", "2/Y"),
            Step("The yield you want.", "↓ 8 ENTER", "YLD= 8.00"),
            Step("Compute the price.", "↓ CPT", "PRI= 98.56"),
            Step("Move down for the accrued interest.", "↓", "AI= 3.15"),
        ),
        "Pay 98.56 per 100 of face value, plus 3.15 for interest built up since the last coupon.",
    ),
    Lesson(
        "depreciation", INVEST, "Straight-line depreciation",
        "A building costs 1,000,000, lasts 31.5 years and is first used in mid-March.",
        listOf(
            reset,
            Step("Open depreciation. SL means straight line.", "@DEPR", "SL"),
            Step("The life in years.", "↓ 31.5 ENTER", "LIF= 31.50"),
            Step("Mid-March is month 3.5.", "↓ 3.5 ENTER", "M01= 3.50"),
            Step("The cost.", "↓ 1000000 ENTER", "CST= 1,000,000.00"),
            Step("No salvage value.", "↓", "SAL= 0.00"),
            Step("Look at year 1.", "↓", "YR= 1.00"),
            Step("Depreciation for the year.", "↓", "DEP= 25,132.28"),
            Step("Book value left.", "↓", "RBV= 974,867.72"),
        ),
        "Year 1 is smaller because it is not a full year. From YR, press CPT to move to year 2.",
    ),
    Lesson(
        "regression", STATS, "Predicting from data",
        "Six offices have 7, 12, 4, 5, 11 and 9 salespeople. What might an office with 10 people sell?",
        listOf(
            Step("Open the data worksheet and clear old data.", "@DATA @CLR_WORK", "X01= 0.00"),
            Step("First office: 7 people…", "7 ENTER", "X01= 7.00"),
            Step("…selling 99,000 a month.", "↓ 99000 ENTER", "Y01= 99,000.00"),
            Step("Second office.", "↓ 12 ENTER ↓ 152000 ENTER", "Y02= 152,000.00"),
            Step("Third office.", "↓ 4 ENTER ↓ 81000 ENTER", "Y03= 81,000.00"),
            Step("Fourth office.", "↓ 5 ENTER ↓ 98000 ENTER", "Y04= 98,000.00"),
            Step("Fifth office.", "↓ 11 ENTER ↓ 145000 ENTER", "Y05= 145,000.00"),
            Step("Sixth office.", "↓ 9 ENTER ↓ 112000 ENTER", "Y06= 112,000.00"),
            Step("Open the results. LIN is a straight-line fit.", "@STAT @CLR_WORK", "LIN"),
            Step("Go up to X' and enter 10 people.", "↑ ↑ ↑ ↑ ↑ ↑ ↑ 10 ENTER", "X'= 10.00"),
            Step("Move down and compute Y'.", "↓ CPT", "Y'= 131,346.15"),
        ),
        "About 131,346 a month. Scroll through the results to see the averages, the slope b and the fit r.",
    ),
    Lesson(
        "change", BUSINESS, "Percent change",
        "Sales were forecast at 658 and came in at 700. How far above forecast is that?",
        listOf(
            Step("Open the percent change worksheet and clear it.", "@DELTA @CLR_WORK", "OLD= 0.00"),
            Step("The old value.", "658 ENTER", "OLD= 658.00"),
            Step("The new value.", "↓ 700 ENTER", "NEW= 700.00"),
            Step("Compute the change.", "↓ CPT", "%CH= 6.38"),
        ),
        "Up 6.38%. The same worksheet does markups (cost to price) and yearly growth, using #PD for the years.",
    ),
    Lesson(
        "effective-rate", BUSINESS, "Comparing interest rates",
        "A bank offers 15% with interest added every quarter. What is the true yearly rate?",
        listOf(
            Step("Open the interest conversion worksheet and clear it.", "@ICONV @CLR_WORK", "NOM= 0.00"),
            Step("The advertised rate.", "15 ENTER", "NOM= 15.00"),
            Step("Move to C/Y and enter 4 times a year.", "↓ ↓ 4 ENTER", "C/Y= 4.00"),
            Step("Go back up to EFF and compute.", "↑ CPT", "EFF= 15.87"),
        ),
        "It is really 15.87% a year. Compare offers by EFF, not by the advertised rate.",
    ),
    Lesson(
        "days", BUSINESS, "Days between two dates",
        "A loan starts on 4 January 1996 and the first payment is due on 1 March 1996.",
        listOf(
            Step("Open the date worksheet and clear it.", "@DATE @CLR_WORK", "DT1= 12-31-1990"),
            Step("Type the first date as MM.DDYY.", "1.0496 ENTER", "DT1= 1-04-1996"),
            Step("The second date.", "↓ 3.0196 ENTER", "DT2= 3-01-1996"),
            Step("Compute the days between them.", "↓ CPT", "DBD= 57.00"),
        ),
        "57 days, including the leap day. Enter a date and DBD instead to find the other date and its weekday.",
    ),
    Lesson(
        "margin", BUSINESS, "Profit margin",
        "You sell something for 125 with a 20% margin. What did it cost you?",
        listOf(
            Step("Open the profit worksheet and clear it.", "@PROFIT @CLR_WORK", "CST= 0.00"),
            Step("The selling price.", "↓ 125 ENTER", "SEL= 125.00"),
            Step("The margin.", "↓ 20 ENTER", "MAR= 20.00"),
            Step("Go back up to the cost and compute.", "↑ ↑ CPT", "CST= 100.00"),
        ),
        "It cost 100. Margin is a share of the selling price; markup is a share of the cost.",
    ),
    Lesson(
        "breakeven", BUSINESS, "Breaking even",
        "Paddles sell for 20, cost 15 each to make, and fixed costs are 3,000. How many must you sell?",
        listOf(
            Step("Open the breakeven worksheet and clear it.", "@BRKEVN @CLR_WORK", "FC= 0.00"),
            Step("Fixed costs.", "3000 ENTER", "FC= 3,000.00"),
            Step("Cost per paddle.", "↓ 15 ENTER", "VC= 15.00"),
            Step("Price.", "↓ 20 ENTER", "P= 20.00"),
            Step("Profit stays at zero: that is what breaking even means.", "↓", "PFT= 0.00"),
            Step("Compute the quantity.", "↓ CPT", "Q= 600.00"),
        ),
        "Sell 600 paddles to cover your costs. Enter a profit target in PFT to see how many you need for that.",
    ),
)
