package com.cassiofernando.happi.domain

import com.cassiofernando.happi.data.Birthday
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale

data class UpcomingBirthday(val birthday: Birthday, val nextDate: LocalDate, val daysUntil: Long)

data class BirthdayGroup(val tag: String?, val birthdays: List<UpcomingBirthday>) {
    val earliestDays: Long
        get() = birthdays.minOf { it.daysUntil }
}

object BirthdayMath {

    /**
     * Next time this birthday happens, today included. February 29 is observed on
     * February 28 when the next year is not a leap year.
     */
    fun nextOccurrence(birthDate: LocalDate, today: LocalDate): LocalDate {
        var occurrence = occurrenceInYear(
            month = birthDate.monthValue,
            day = birthDate.dayOfMonth,
            year = today.year,
        )
        if (occurrence.isBefore(today)) {
            occurrence = occurrenceInYear(
                month = birthDate.monthValue,
                day = birthDate.dayOfMonth,
                year = today.year + 1,
            )
        }
        return occurrence
    }

    fun toUpcoming(birthday: Birthday, today: LocalDate): UpcomingBirthday {
        val nextDate = nextOccurrence(birthday.date, today)
        return UpcomingBirthday(
            birthday = birthday,
            nextDate = nextDate,
            daysUntil = ChronoUnit.DAYS.between(today, nextDate),
        )
    }

    fun upcoming(
        birthdays: List<Birthday>,
        today: LocalDate,
        activeTag: String? = null,
        query: String = "",
    ): List<UpcomingBirthday> {
        val normalizedQuery = query.trim()
        return birthdays
            .asSequence()
            .filter { matchesTag(it, activeTag) }
            .filter { normalizedQuery.isEmpty() || it.name.contains(normalizedQuery, ignoreCase = true) }
            .map { toUpcoming(it, today) }
            .sortedWith(upcomingComparator)
            .toList()
    }

    fun monthBirthdays(
        birthdays: List<Birthday>,
        month: YearMonth,
        today: LocalDate,
        activeTag: String? = null,
    ): List<UpcomingBirthday> = birthdays
        .asSequence()
        .filter { it.date.monthValue == month.monthValue }
        .filter { matchesTag(it, activeTag) }
        .map { toUpcoming(it, today) }
        .sortedWith(compareBy({ it.birthday.date.dayOfMonth }, { it.birthday.name.lowercase(Locale.ROOT) }))
        .toList()

    /** Groups are ordered by urgency; birthdays may appear under more than one tag. */
    fun groupByTag(items: List<UpcomingBirthday>): List<BirthdayGroup> {
        val grouped = LinkedHashMap<String?, MutableList<UpcomingBirthday>>()
        items.forEach { item ->
            val tags = item.birthday.tags.ifEmpty { listOf(null) }
            tags.forEach { tag ->
                grouped.getOrPut(tag) { mutableListOf() }.add(item)
            }
        }
        return grouped
            .map { (tag, birthdays) -> BirthdayGroup(tag, birthdays) }
            .sortedWith(
                compareBy<BirthdayGroup> { it.tag == null }
                    .thenBy { it.earliestDays }
                    .thenBy { it.tag?.lowercase(Locale.ROOT).orEmpty() },
            )
    }

    fun matchesTag(birthday: Birthday, activeTag: String?): Boolean =
        activeTag == null || birthday.tags.any { it.equals(activeTag, ignoreCase = true) }

    private fun occurrenceInYear(month: Int, day: Int, year: Int): LocalDate =
        if (month == 2 && day == 29 && !Year.isLeap(year.toLong())) {
            LocalDate.of(year, 2, 28)
        } else {
            LocalDate.of(year, month, day)
        }

    private val upcomingComparator = compareBy<UpcomingBirthday>(
        { it.daysUntil },
        { it.nextDate },
        { it.birthday.name.lowercase(Locale.ROOT) },
    )
}
