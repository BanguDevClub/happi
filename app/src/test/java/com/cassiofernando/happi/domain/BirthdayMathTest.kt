package com.cassiofernando.happi.domain

import com.cassiofernando.happi.data.Birthday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BirthdayMathTest {

    private val today = LocalDate.of(2026, 12, 4)

    private fun birthday(id: String, name: String, date: LocalDate, tags: List<String> = emptyList()) =
        Birthday(id = id, name = name, epochDay = date.toEpochDay(), tags = tags)

    @Test
    fun `birthday today counts zero days`() {
        val person = birthday("1", "Marina", LocalDate.of(1995, 12, 4))
        val upcoming = BirthdayMath.toUpcoming(person, today)

        assertEquals(today, upcoming.nextDate)
        assertEquals(0L, upcoming.daysUntil)
    }

    @Test
    fun `birthday tomorrow counts one day`() {
        val person = birthday("1", "Marina", LocalDate.of(1995, 12, 5))
        val upcoming = BirthdayMath.toUpcoming(person, today)

        assertEquals(today.plusDays(1), upcoming.nextDate)
        assertEquals(1L, upcoming.daysUntil)
    }

    @Test
    fun `past birthday rolls to next year`() {
        val person = birthday("1", "Marina", LocalDate.of(1995, 12, 3))
        val upcoming = BirthdayMath.toUpcoming(person, today)

        assertEquals(LocalDate.of(2027, 12, 3), upcoming.nextDate)
        assertEquals(364L, upcoming.daysUntil)
    }

    @Test
    fun `leap day is observed on february 28 outside leap years`() {
        val person = birthday("1", "Bia", LocalDate.of(2000, 2, 29))

        assertEquals(
            LocalDate.of(2027, 2, 28),
            BirthdayMath.nextOccurrence(person.date, LocalDate.of(2027, 1, 1)),
        )
        assertEquals(
            LocalDate.of(2027, 2, 28),
            BirthdayMath.nextOccurrence(person.date, LocalDate.of(2027, 2, 28)),
        )
        assertEquals(
            LocalDate.of(2028, 2, 29),
            BirthdayMath.nextOccurrence(person.date, LocalDate.of(2028, 2, 27)),
        )
    }

    @Test
    fun `upcoming sorts by proximity then name`() {
        val people = listOf(
            birthday("3", "Zoe", LocalDate.of(1990, 12, 10)),
            birthday("2", "Ana", LocalDate.of(1991, 12, 4)),
            birthday("1", "Rafa", LocalDate.of(1992, 12, 4)),
        )

        val result = BirthdayMath.upcoming(people, today)

        assertEquals(listOf("Ana", "Rafa", "Zoe"), result.map { it.birthday.name })
    }

    @Test
    fun `upcoming filters by tag and query`() {
        val people = listOf(
            birthday("1", "Marina Silva", LocalDate.of(1995, 12, 7), listOf("Family", "VIP")),
            birthday("2", "Rafael Costa", LocalDate.of(1994, 12, 8), listOf("Friends")),
            birthday("3", "Mariana Souza", LocalDate.of(1994, 12, 9), listOf("Family")),
        )

        val family = BirthdayMath.upcoming(people, today, activeTag = "family")
        val searched = BirthdayMath.upcoming(people, today, query = "mari")
        val both = BirthdayMath.upcoming(people, today, activeTag = "Family", query = "silva")

        assertEquals(listOf("Marina Silva", "Mariana Souza"), family.map { it.birthday.name })
        assertEquals(listOf("Marina Silva", "Mariana Souza"), searched.map { it.birthday.name })
        assertEquals(listOf("Marina Silva"), both.map { it.birthday.name })
    }

    @Test
    fun `month birthdays ignore year and sort by day`() {
        val people = listOf(
            birthday("1", "Marina", LocalDate.of(1995, 12, 22)),
            birthday("2", "Rafael", LocalDate.of(1992, 12, 4)),
            birthday("3", "Lucas", LocalDate.of(1990, 1, 15)),
        )

        val result = BirthdayMath.monthBirthdays(people, java.time.YearMonth.of(2026, 12), today)

        assertEquals(listOf("Rafael", "Marina"), result.map { it.birthday.name })
    }

    @Test
    fun `grouping orders tagged groups by proximity and untagged last`() {
        val people = listOf(
            birthday("1", "Family soon", LocalDate.of(1995, 12, 10), listOf("Family")),
            birthday("2", "Work sooner", LocalDate.of(1995, 12, 6), listOf("Work")),
            birthday("3", "Untagged today", LocalDate.of(1995, 12, 4)),
        )
        val grouped = BirthdayMath.groupByTag(BirthdayMath.upcoming(people, today))

        assertEquals(listOf("Work", "Family", null), grouped.map { it.tag })
        assertEquals("Untagged today", grouped.last().birthdays.single().birthday.name)
    }

    @Test
    fun `tag matching is case insensitive`() {
        val person = birthday("1", "Marina", LocalDate.of(1995, 12, 7), listOf("Família"))

        assertTrue(BirthdayMath.matchesTag(person, "família"))
        assertTrue(BirthdayMath.matchesTag(person, null))
        assertFalse(BirthdayMath.matchesTag(person, "Amigos"))
    }
}
