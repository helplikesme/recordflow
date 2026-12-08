package com.vivek.recordflow.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ReceiptTextParserTest {

    @Test
    fun parsesMerchantBilledToTotalDateAndFlexibleFields() {
        val sample = """
            Tax Invoice
            Croma Electronics Pvt Ltd
            Invoice No: INV-2026-99
            Date: 08/12/2026
            Billed To: Vivek Sharma
            Sub Total: 30,000.00
            Grand Total: ₹34,990.00
        """.trimIndent()

        val result = ReceiptTextParser.parse(sample)
        assertEquals("Croma Electronics Pvt Ltd", result.suggestedMerchant)
        assertEquals("Vivek Sharma", result.suggestedBilledTo)
        assertEquals(34990.0, result.suggestedAmountInr ?: 0.0, 0.01)
        assertEquals("INV-2026-99", result.extractedFields["Invoice No"])
        assertNotNull(result.suggestedDateMillis)
    }

    @Test
    fun fallsBackToHighestCurrencyValueAndExtractsPatientName() {
        val sample = """
            Apollo Pharmacy
            Patient Name: Ramesh Kumar
            Item A Rs. 120.50
            Item B Rs. 450.00
        """.trimIndent()

        val result = ReceiptTextParser.parse(sample)
        assertEquals("Apollo Pharmacy", result.suggestedMerchant)
        assertEquals("Ramesh Kumar", result.suggestedBilledTo)
        assertEquals(450.0, result.suggestedAmountInr ?: 0.0, 0.01)
    }
}
