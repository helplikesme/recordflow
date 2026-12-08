package com.vivek.recordflow.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ReceiptTextParserTest {

    @Test
    fun parsesMerchantTotalAndDateFromBillText() {
        val sample = """
            Croma Electronics Pvt Ltd
            Tax Invoice #8841
            Date: 08/12/2026
            Air Conditioner 1.5T    34,990.00
            Grand Total: ₹34,990.00
        """.trimIndent()

        val result = ReceiptTextParser.parse(sample)
        assertEquals("Croma Electronics Pvt Ltd", result.suggestedMerchant)
        assertEquals(34990.0, result.suggestedAmountInr ?: 0.0, 0.01)
        assertNotNull(result.suggestedDateMillis)
    }

    @Test
    fun fallsBackToHighestCurrencyValueWhenTotalLabelMissing() {
        val sample = """
            Apollo Pharmacy
            Item A Rs. 120.50
            Item B Rs. 450.00
        """.trimIndent()

        val result = ReceiptTextParser.parse(sample)
        assertEquals("Apollo Pharmacy", result.suggestedMerchant)
        assertEquals(450.0, result.suggestedAmountInr ?: 0.0, 0.01)
    }
}
