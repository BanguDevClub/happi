package com.cassiofernando.happi.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class FormattersTest {

    private val english = Locale.ENGLISH
    private val portuguese = Locale.forLanguageTag("pt-BR")

    @Test
    fun `unsupported system locales fall back to english`() {
        assertEquals(Locale.ENGLISH, supportedLocale(Locale.FRANCE))
        assertEquals("pt", supportedLocale(portuguese).language)
    }

    @Test
    fun `month day follows each language convention`() {
        val date = LocalDate.of(1995, 12, 7)

        assertEquals("Dec 7", formatMonthDay(date, english))
        assertEquals("7 de dez", formatMonthDay(date, portuguese))
    }

    @Test
    fun `full date follows each language convention`() {
        val date = LocalDate.of(1995, 12, 7)

        assertEquals("Dec 7, 1995", formatFullDate(date, english))
        assertEquals("07/12/1995", formatFullDate(date, portuguese))
    }

    @Test
    fun `initial handles blank names`() {
        assertEquals("M", initialOf("  marina"))
        assertEquals("", initialOf("   "))
    }
}
