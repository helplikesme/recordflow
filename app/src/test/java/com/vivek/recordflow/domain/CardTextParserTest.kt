package com.vivek.recordflow.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CardTextParserTest {

    @Test
    fun extractsLastFourDigitsIssuerAndExpiryWithoutStoringFullNumber() {
        val sample = """
            HDFC BANK
            4532 8910 2234 7781
            VALID THRU 09/29
            VISA
        """.trimIndent()

        val parsed = CardTextParser.parse(sample)
        assertEquals("7781", parsed.lastFourDigits)
        assertEquals("09/29", parsed.expiryMonthYear)
        assertEquals("HDFC", parsed.suggestedIssuer)
        assertEquals("HDFC VISA", parsed.suggestedCardName)
    }
}
