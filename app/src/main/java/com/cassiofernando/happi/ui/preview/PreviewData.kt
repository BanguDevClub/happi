package com.cassiofernando.happi.ui.preview

import com.cassiofernando.happi.data.Birthday
import com.cassiofernando.happi.domain.BirthdayMath
import com.cassiofernando.happi.ui.HappiUiState
import java.time.LocalDate
import java.time.YearMonth

object PreviewData {
    val today: LocalDate = LocalDate.of(2026, 12, 4)

    val tags: List<String> = listOf("Family", "Friends", "Work", "VIP")

    val birthdays: List<Birthday> = listOf(
        Birthday(
            id = "1",
            name = "Marina Silva",
            epochDay = LocalDate.of(1995, 12, 7).toEpochDay(),
            tags = listOf("Family", "VIP"),
        ),
        Birthday(
            id = "2",
            name = "Rafael Costa",
            epochDay = LocalDate.of(1992, 12, 4).toEpochDay(),
            tags = listOf("Friends"),
        ),
        Birthday(
            id = "3",
            name = "Lucas Ferreira",
            epochDay = LocalDate.of(1990, 12, 15).toEpochDay(),
            tags = listOf("Work"),
        ),
        Birthday(
            id = "4",
            name = "Beatriz Almeida",
            epochDay = LocalDate.of(1998, 12, 22).toEpochDay(),
            tags = listOf("Family"),
        ),
        Birthday(
            id = "5",
            name = "Gabriel Santos",
            epochDay = LocalDate.of(1994, 1, 5).toEpochDay(),
            tags = listOf("Friends", "VIP"),
        ),
        Birthday(
            id = "6",
            name = "Sofia Oliveira",
            epochDay = LocalDate.of(1997, 1, 18).toEpochDay(),
            tags = listOf("Work"),
        ),
    )

    fun upcomingState(activeTag: String? = null, searchQuery: String = "", groupByTag: Boolean = false): HappiUiState {
        val upcoming = BirthdayMath.upcoming(birthdays, today, activeTag, searchQuery)
        return HappiUiState(
            isLoading = false,
            today = today,
            birthdays = birthdays,
            tags = tags,
            upcoming = upcoming,
            groups = if (groupByTag) BirthdayMath.groupByTag(upcoming) else emptyList(),
            activeTag = activeTag,
            searchQuery = searchQuery,
            groupByTag = groupByTag,
            calendarMonth = YearMonth.of(2026, 12),
            calendarBirthdays = BirthdayMath.monthBirthdays(birthdays, YearMonth.of(2026, 12), today),
            agenda = BirthdayMath.monthBirthdays(birthdays, YearMonth.of(2026, 12), today),
        )
    }

    fun calendarState(selectedDay: Int? = null): HappiUiState {
        val month = YearMonth.of(2026, 12)
        val monthBirthdays = BirthdayMath.monthBirthdays(birthdays, month, today)
        return HappiUiState(
            isLoading = false,
            today = today,
            birthdays = birthdays,
            tags = tags,
            upcoming = BirthdayMath.upcoming(birthdays, today),
            calendarMonth = month,
            selectedDay = selectedDay,
            calendarBirthdays = monthBirthdays,
            agenda = selectedDay?.let { day ->
                monthBirthdays.filter { it.birthday.date.dayOfMonth == day }
            } ?: monthBirthdays,
        )
    }
}
