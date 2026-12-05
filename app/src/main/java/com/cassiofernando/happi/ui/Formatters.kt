package com.cassiofernando.happi.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.cassiofernando.happi.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.absoluteValue

/** Happi ships English and Portuguese; other system languages fall back to English formatting. */
fun supportedLocale(locale: Locale): Locale = if (locale.language.equals("pt", ignoreCase = true)) {
    Locale.forLanguageTag("pt-BR")
} else {
    Locale.ENGLISH
}

@Composable
fun rememberHappiLocale(): Locale {
    val configuration = LocalConfiguration.current
    return remember(configuration) {
        supportedLocale(configuration.locales[0] ?: Locale.getDefault())
    }
}

fun formatMonthDay(date: LocalDate, locale: Locale): String {
    val month = date.month.getDisplayName(TextStyle.SHORT, locale).removeSuffix(".").trim()
    return if (locale.language == "pt") {
        "${date.dayOfMonth} de ${month.lowercase(locale)}"
    } else {
        "${month.replaceFirstChar { it.titlecase(locale) }} ${date.dayOfMonth}"
    }
}

fun formatFullDate(date: LocalDate, locale: Locale): String = if (locale.language == "pt") {
    "%02d/%02d/%04d".format(locale, date.dayOfMonth, date.monthValue, date.year)
} else {
    val month = date.month.getDisplayName(TextStyle.SHORT, locale).removeSuffix(".").trim()
    "${month.replaceFirstChar { it.titlecase(locale) }} ${date.dayOfMonth}, ${date.year}"
}

fun formatMonthYear(month: YearMonth, locale: Locale): String {
    val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    val titled = name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    return "$titled ${month.year}"
}

fun formatMonthShort(month: Month, locale: Locale): String {
    val name = month.getDisplayName(TextStyle.SHORT_STANDALONE, locale).removeSuffix(".").trim()
    return name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}

fun formatWeekdayShort(dayOfWeek: DayOfWeek, locale: Locale): String {
    val name = dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, locale).removeSuffix(".").trim()
    return name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}

@Composable
fun countdownShort(daysUntil: Long): String {
    val days = daysUntil.absoluteValue.toInt()
    return when (daysUntil) {
        0L -> stringResource(R.string.countdown_today)
        1L -> stringResource(R.string.countdown_tomorrow)
        else -> stringResource(R.string.days_short, days)
    }
}

@Composable
fun countdownLong(daysUntil: Long): String {
    val days = daysUntil.absoluteValue.toInt()
    return when (daysUntil) {
        0L -> stringResource(R.string.countdown_today)
        1L -> stringResource(R.string.countdown_tomorrow)
        else -> pluralStringResource(R.plurals.countdown_days, days, days)
    }
}

@Composable
fun countdownNumber(daysUntil: Long): String = if (daysUntil == 0L) "🎉" else daysUntil.absoluteValue.toString()

@Composable
fun countdownUnit(daysUntil: Long): String = when (daysUntil) {
    0L -> stringResource(R.string.countdown_today)
    1L -> stringResource(R.string.countdown_tomorrow)
    else -> stringResource(R.string.countdown_days_unit)
}

fun initialOf(name: String): String = name.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty()
