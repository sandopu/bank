package com.bankflow.app

import com.bankflow.app.sms.BankSmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BankSmsParserTest {

    @Test
    fun parsesSbiUpiWithoutCurrencyPrefix() {
        val sms = "Dear UPI user A/C X3109 debited by 250.0 on date 05Dec26 trf to SWIGGY Refno 434012345678"
        val parsed = BankSmsParser.parse(sms, "JD-SBIINB")
        assertNotNull(parsed)
        assertEquals(250.0, parsed!!.amount, 0.001)
        assertEquals("DEBIT", parsed.type)
        assertEquals("State Bank of India", parsed.bankName)
        assertEquals("3109", parsed.accountLast4)
        assertEquals("Dining", parsed.category)
    }

    @Test
    fun parsesHdfcMultilineUpiAlert() {
        val sms = "Sent Rs.685.00\nFrom HDFC Bank A/C *4821\nTo Third Wave Coffee\nOn 05/12/26\nAvl Bal: INR 1,83,565.40"
        val parsed = BankSmsParser.parse(sms, "VM-HDFCBK")
        assertNotNull(parsed)
        assertEquals(685.0, parsed!!.amount, 0.001)
        assertEquals(183565.40, parsed.availableBalance!!, 0.001)
        assertEquals("HDFC Bank", parsed.bankName)
        assertEquals("4821", parsed.accountLast4)
    }

    @Test
    fun parsesColonCurrencyAndSlashDashSuffix() {
        val sms = "A/c *7714 Debited for Rs:1,500/- on 05-12-2026 at BESCOM Electricity. Never share OTP/PIN."
        val parsed = BankSmsParser.parse(sms, "AX-AXISBK")
        assertNotNull(parsed)
        assertEquals(1500.0, parsed!!.amount, 0.001)
        assertEquals("DEBIT", parsed.type)
        assertEquals("Bills & Utilities", parsed.category)
    }

    @Test
    fun parsesCreditSalaryAlert() {
        val sms = "Your A/c XX3109 is credited by Rs. 1,45,000.00 info: Employer Monthly Salary NEFT. Avl Bal Rs. 1,78,420.00."
        val parsed = BankSmsParser.parse(sms, "JD-SBIINB")
        assertNotNull(parsed)
        assertEquals(145000.0, parsed!!.amount, 0.001)
        assertEquals("CREDIT", parsed.type)
        assertEquals("Income", parsed.category)
    }

    @Test
    fun parsesUsChaseDebitAlert() {
        val sms = "Chase Alert: \$64.80 was charged on your Chase Debit Card ending 4821 at Whole Foods Market. Available Balance: \$6,415.20."
        val parsed = BankSmsParser.parse(sms, "CHASE")
        assertNotNull(parsed)
        assertEquals(64.80, parsed!!.amount, 0.001)
        assertEquals("USD", parsed.currency)
        assertEquals("Groceries", parsed.category)
    }

    @Test
    fun ignoresPureOtpMessage() {
        val sms = "849201 is your One Time Password (OTP) for HDFC NetBanking login. Do not share with anyone."
        val parsed = BankSmsParser.parse(sms, "VM-HDFCBK")
        assertNull(parsed)
    }
}
