package com.cassiofernando.happi.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BirthdayTextFormatTest {

    private val today = LocalDate.of(2026, 12, 4)

    private fun birthday(name: String, date: LocalDate, tags: List<String> = emptyList()) = Birthday(
        id = name,
        name = name,
        epochDay = date.toEpochDay(),
        tags = tags,
    )

    @Test
    fun `export writes a sorted readable listing`() {
        val birthdays = listOf(
            birthday("Rafael Costa", LocalDate.of(1992, 12, 4)),
            birthday(
                "Marina Silva",
                LocalDate.of(1995, 12, 7),
                listOf("Family", "VIP"),
            ),
        )

        val exported = BirthdayTextFormat.export(birthdays)

        assertEquals(
            "Marina Silva | 1995-12-07 | Family | VIP\n" +
                "Rafael Costa | 1992-12-04\n",
            exported,
        )
    }

    @Test
    fun `export escapes pipes and backslashes`() {
        val exported = BirthdayTextFormat.export(
            listOf(
                birthday(
                    name = "A | B\\C",
                    date = LocalDate.of(1990, 1, 2),
                    tags = listOf("VIP|Plus", "Back\\slash"),
                ),
            ),
        )

        assertEquals(
            "A \\| B\\\\C | 1990-01-02 | VIP\\|Plus | Back\\\\slash\n",
            exported,
        )
    }

    @Test
    fun `parse reads basic lines, BOM and CRLF`() {
        val parsed = BirthdayTextFormat.parse(
            text = "\uFEFFMarina Silva | 1995-12-07 | Family | VIP\r\n" +
                "Rafael Costa | 1992-12-04\r\n",
            today = today,
        )

        assertEquals(0, parsed.invalidLineCount)
        assertEquals(
            listOf(
                BirthdayDraft(
                    name = "Marina Silva",
                    date = LocalDate.of(1995, 12, 7),
                    tags = listOf("Family", "VIP"),
                ),
                BirthdayDraft(
                    name = "Rafael Costa",
                    date = LocalDate.of(1992, 12, 4),
                ),
            ),
            parsed.birthdays,
        )
    }

    @Test
    fun `parse unescapes pipes and backslashes`() {
        val parsed = BirthdayTextFormat.parse(
            text = "A \\| B\\\\C | 1990-01-02 | VIP\\|Plus | Back\\\\slash\n",
            today = today,
        )

        assertEquals(
            BirthdayDraft(
                name = "A | B\\C",
                date = LocalDate.of(1990, 1, 2),
                tags = listOf("VIP|Plus", "Back\\slash"),
            ),
            parsed.birthdays.single(),
        )
        assertEquals(0, parsed.invalidLineCount)
    }

    @Test
    fun `parse preserves literal backslashes that are not escapes`() {
        val parsed = BirthdayTextFormat.parse(
            text = "C:\\Users\\Person | 1990-01-02\n",
            today = today,
        )

        assertEquals("C:\\Users\\Person", parsed.birthdays.single().name)
        assertEquals(0, parsed.invalidLineCount)
    }

    @Test
    fun `parse ignores blank and trailing separator fields`() {
        val parsed = BirthdayTextFormat.parse(
            text = "\n  \nMarina Silva | 1995-12-07 |\n\n",
            today = today,
        )

        assertEquals(0, parsed.invalidLineCount)
        assertEquals(emptyList<String>(), parsed.birthdays.single().tags)
    }

    @Test
    fun `parse counts malformed, future and out-of-range lines`() {
        val parsed = BirthdayTextFormat.parse(
            text = """
                Valid Person | 2000-01-02
                broken
                 | 2000-01-02
                No Date | nope
                Future Person | 2027-01-01
                Too Old | 1899-12-31
                Not Leap | 2023-02-29
            """.trimIndent(),
            today = today,
        )

        assertEquals(1, parsed.birthdays.size)
        assertEquals("Valid Person", parsed.birthdays.single().name)
        assertEquals(6, parsed.invalidLineCount)
    }

    @Test
    fun `parse accepts leap days in leap years`() {
        val parsed = BirthdayTextFormat.parse(
            text = "Leap Person | 2024-02-29\n",
            today = today,
        )

        assertEquals(LocalDate.of(2024, 2, 29), parsed.birthdays.single().date)
        assertEquals(0, parsed.invalidLineCount)
    }

    @Test
    fun `round trip preserves names, dates and tags`() {
        val birthdays = listOf(
            birthday(
                name = "Pipe | Person",
                date = LocalDate.of(1988, 7, 9),
                tags = listOf("A\\B", "C|D"),
            ),
            birthday("Plain", LocalDate.of(2001, 1, 1)),
        )

        val parsed = BirthdayTextFormat.parse(
            text = BirthdayTextFormat.export(birthdays),
            today = today,
        )

        assertEquals(
            birthdays
                .sortedBy { normalizedNameForKey(it.name) }
                .map { BirthdayDraft(it.name, it.date, it.tags) },
            parsed.birthdays,
        )
    }

    @Test
    fun `export of no birthdays is empty`() {
        assertEquals("", BirthdayTextFormat.export(emptyList()))
    }

    @Test
    fun `identity key ignores case and repeated spaces`() {
        val existing = birthday(" Marina   Silva ", LocalDate.of(1995, 12, 7))
        val draft = BirthdayDraft("marina silva", LocalDate.of(1995, 12, 7))

        assertEquals(existing.identityKey(), draft.identityKey())
        assertTrue(existing.identityKey() != draft.copy(date = LocalDate.of(1995, 12, 8)).identityKey())
    }
}
