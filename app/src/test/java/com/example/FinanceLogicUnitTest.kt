package com.example

import com.example.domain.FinanceCalculator
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class FinanceLogicUnitTest {

    @Test
    fun `convert Bs to USD preserves precision and formats Venezuelan display`() {
        val bs = BigDecimal("600.00")
        val rate = BigDecimal("1087.00")
        val usd = MoneyFormatter.convertBsToUsd(bs, rate)

        assertEquals(BigDecimal("0.551978"), usd)
        assertEquals("0,55 USD", MoneyFormatter.formatUsd(usd))
        assertEquals("600,00 Bs", MoneyFormatter.formatBs(bs))
        assertEquals("1.087,00", MoneyFormatter.formatRate(rate))
    }

    @Test
    fun `median calculation handles odd, even, and invalid non-positive prices`() {
        val odd = listOf(
            BigDecimal("1090.00"),
            BigDecimal("1080.00"),
            BigDecimal("1087.00"),
            BigDecimal("0"),
            BigDecimal("-15.00")
        )
        assertEquals(BigDecimal("1087.00"), MoneyFormatter.calculateMedian(odd))

        val even = listOf(
            BigDecimal("1080.00"),
            BigDecimal("1086.00"),
            BigDecimal("1088.00"),
            BigDecimal("1095.00")
        )
        assertEquals(0, BigDecimal("1087.00").compareTo(MoneyFormatter.calculateMedian(even)))

        assertNull(MoneyFormatter.calculateMedian(listOf(BigDecimal.ZERO, BigDecimal("-10"))))
    }

    @Test
    fun `Venezuelan input parsing accepts comma decimal and rejects zero or negative amounts`() {
        assertEquals(0, BigDecimal("1087.50").compareTo(MoneyFormatter.parsePositiveAmount("1.087,50")))
        assertEquals(0, BigDecimal("600.00").compareTo(MoneyFormatter.parsePositiveAmount("600,00")))
        assertNull(MoneyFormatter.parsePositiveAmount(""))
        assertNull(MoneyFormatter.parsePositiveAmount("0"))
        assertNull(MoneyFormatter.parsePositiveAmount("0,00"))
        assertNull(MoneyFormatter.parsePositiveAmount("-10,50"))

        // Initial balance allows zero
        assertNotNull(MoneyFormatter.parseNonNegativeAmount("0,00"))
        assertNull(MoneyFormatter.parseNonNegativeAmount("-1,00"))
    }

    @Test
    fun `fixed expense day clamps to last day of shorter months`() {
        assertEquals("2026-02-28", DateUtils.resolveDueDateForMonth("2026-02", 31))
        assertEquals("2024-02-29", DateUtils.resolveDueDateForMonth("2024-02", 31))
        assertEquals("2026-04-30", DateUtils.resolveDueDateForMonth("2026-04", 31))
        assertEquals("2026-11-15", DateUtils.resolveDueDateForMonth("2026-11", 15))
        assertEquals("28/02/2026", DateUtils.formatDisplayDate("2026-02-28"))
    }

    @Test
    fun `budget progress flags 80 percent warning and exceeded state`() {
        val under = FinanceCalculator.calculateBudgetProgress(BigDecimal("100"), BigDecimal("79.99"))!!
        assertFalse(under.isWarning80)
        assertFalse(under.isExceeded)

        val warn = FinanceCalculator.calculateBudgetProgress(BigDecimal("100"), BigDecimal("80.00"))!!
        assertTrue(warn.isWarning80)
        assertFalse(warn.isExceeded)

        val over = FinanceCalculator.calculateBudgetProgress(BigDecimal("100"), BigDecimal("115.00"))!!
        assertFalse(over.isWarning80)
        assertTrue(over.isExceeded)
        assertEquals(0, BigDecimal("-15.00").compareTo(over.availableUsd))
    }

    @Test
    fun `Pago movil commission applies 0_30 percent with 14 Bs minimum`() {
        assertEquals(0, BigDecimal("14.00").compareTo(FinanceCalculator.calculatePagoMovilCommission(BigDecimal("100.00"))))
        assertEquals(0, BigDecimal("14.00").compareTo(FinanceCalculator.calculatePagoMovilCommission(BigDecimal("1000.00"))))
        assertEquals(0, BigDecimal("14.00").compareTo(FinanceCalculator.calculatePagoMovilCommission(BigDecimal("4666.00"))))
        assertEquals(0, BigDecimal("14.00").compareTo(FinanceCalculator.calculatePagoMovilCommission(BigDecimal("4667.00"))))
        assertEquals(0, BigDecimal("15.00").compareTo(FinanceCalculator.calculatePagoMovilCommission(BigDecimal("5000.00"))))
        assertEquals(0, BigDecimal("30.00").compareTo(FinanceCalculator.calculatePagoMovilCommission(BigDecimal("10000.00"))))
    }
}
