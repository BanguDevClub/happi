package com.cassiofernando.happi.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cassiofernando.happi.R
import com.cassiofernando.happi.domain.UpcomingBirthday
import com.cassiofernando.happi.ui.formatFullDate
import com.cassiofernando.happi.ui.formatMonthYear
import com.cassiofernando.happi.ui.formatWeekdayShort
import com.cassiofernando.happi.ui.rememberHappiLocale
import com.cassiofernando.happi.ui.theme.ExpressiveEasing
import com.cassiofernando.happi.ui.theme.StandardEasing
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private val weekStartSunday = listOf(
    DayOfWeek.SUNDAY,
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
)

@Composable
fun MonthCalendarCard(
    month: YearMonth,
    selectedDay: Int?,
    today: LocalDate,
    birthdays: List<UpcomingBirthday>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = rememberHappiLocale()
    val previousDescription = stringResource(R.string.action_previous_month)
    val nextDescription = stringResource(R.string.action_next_month)
    val birthdayDays = remember(birthdays) {
        birthdays.map { it.birthday.date.dayOfMonth }.toSet()
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HappiCircleIconButton(
                    icon = Icons.Rounded.ChevronLeft,
                    onClick = onPreviousMonth,
                    contentDescription = previousDescription,
                )
                Text(
                    text = formatMonthYear(month, locale),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                HappiCircleIconButton(
                    icon = Icons.Rounded.ChevronRight,
                    onClick = onNextMonth,
                    contentDescription = nextDescription,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                weekStartSunday.forEach { dayOfWeek ->
                    Text(
                        text = formatWeekdayShort(dayOfWeek, locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            AnimatedContent(
                targetState = month,
                transitionSpec = {
                    val movingForward = targetState > initialState
                    val enter = slideInHorizontally(
                        animationSpec = tween(280, easing = ExpressiveEasing),
                    ) { width -> if (movingForward) width / 3 else -width / 3 } +
                        fadeIn(animationSpec = tween(180))
                    val exit = slideOutHorizontally(
                        animationSpec = tween(200, easing = StandardEasing),
                    ) { width -> if (movingForward) -width / 5 else width / 5 } +
                        fadeOut(animationSpec = tween(120))
                    enter togetherWith exit
                },
                label = "calendarMonth",
            ) { targetMonth ->
                MonthGrid(
                    month = targetMonth,
                    selectedDay = selectedDay,
                    today = today,
                    birthdayDays = birthdayDays,
                    onSelectDay = onSelectDay,
                )
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selectedDay: Int?,
    today: LocalDate,
    birthdayDays: Set<Int>,
    onSelectDay: (Int) -> Unit,
) {
    val locale = rememberHappiLocale()
    val cells = remember(month) {
        val offset = month.atDay(1).dayOfWeek.value % 7
        val weekCount = (offset + month.lengthOfMonth() + 6) / 7
        List(weekCount * 7) { index ->
            val day = index - offset + 1
            day.takeIf { it in 1..month.lengthOfMonth() }
        }
    }
    val todayInMonth = YearMonth.from(today) == month
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        cells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                week.forEach { day ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                    ) {
                        if (day != null) {
                            DayCell(
                                day = day,
                                selected = selectedDay == day,
                                today = todayInMonth && day == today.dayOfMonth,
                                hasBirthday = day in birthdayDays,
                                dateLabel = formatFullDate(month.atDay(day), locale),
                                onClick = { onSelectDay(day) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    selected: Boolean,
    today: Boolean,
    hasBirthday: Boolean,
    dateLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val background by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary
            hasBirthday -> MaterialTheme.colorScheme.surfaceContainer
            else -> androidx.compose.ui.graphics.Color.Transparent
        },
        label = "dayBackground",
    )
    val contentColor = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        hasBirthday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .then(
                if (today && !selected) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
                } else {
                    Modifier
                },
            )
            .pressable(onClickLabel = dateLabel, onClick = onClick)
            .semantics {
                contentDescription = dateLabel
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = day.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (hasBirthday || today) FontWeight.SemiBold else FontWeight.Normal,
                    fontFeatureSettings = "tnum",
                ),
                color = contentColor,
                textAlign = TextAlign.Center,
            )
            if (hasBirthday) {
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        ),
                )
            }
        }
    }
}
