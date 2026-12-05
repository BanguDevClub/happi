package com.cassiofernando.happi.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cassiofernando.happi.R
import com.cassiofernando.happi.ui.HappiUiState
import com.cassiofernando.happi.ui.components.BirthdayCard
import com.cassiofernando.happi.ui.components.HappiEmptyState
import com.cassiofernando.happi.ui.components.HappiHeader
import com.cassiofernando.happi.ui.components.HappiTextPill
import com.cassiofernando.happi.ui.components.MonthCalendarCard
import com.cassiofernando.happi.ui.components.TagFilterRail
import com.cassiofernando.happi.ui.formatMonthShort
import com.cassiofernando.happi.ui.formatMonthYear
import com.cassiofernando.happi.ui.preview.PreviewData
import com.cassiofernando.happi.ui.rememberHappiLocale
import com.cassiofernando.happi.ui.theme.HappiTheme
import com.cassiofernando.happi.ui.toggleAppLanguage

@Composable
fun CalendarScreen(
    uiState: HappiUiState,
    onManageTags: () -> Unit,
    onOpenBackup: () -> Unit,
    onSelectTag: (String?) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Int) -> Unit,
    onClearSelectedDay: () -> Unit,
    onEditBirthday: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = rememberHappiLocale()
    val selectedDay = uiState.selectedDay
    val agendaTitle = if (selectedDay != null) {
        stringResource(
            R.string.calendar_day_title,
            selectedDay,
            formatMonthShort(uiState.calendarMonth.month, locale),
        )
    } else {
        stringResource(
            R.string.calendar_birthdays_in,
            formatMonthYear(uiState.calendarMonth, locale),
        )
    }
    Column(modifier = modifier.fillMaxSize()) {
        HappiHeader(
            subtitle = stringResource(R.string.subtitle_calendar),
            onSwitchLanguage = ::toggleAppLanguage,
            onManageTags = onManageTags,
            onOpenBackup = onOpenBackup,
            tagRail = {
                TagFilterRail(
                    tags = uiState.tags,
                    activeTag = uiState.activeTag,
                    onSelect = onSelectTag,
                )
            },
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "calendar") {
                MonthCalendarCard(
                    month = uiState.calendarMonth,
                    selectedDay = uiState.selectedDay,
                    today = uiState.today,
                    birthdays = uiState.calendarBirthdays,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onSelectDay = onSelectDay,
                )
            }
            item(key = "agendaHeader") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = agendaTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (selectedDay != null) {
                        Spacer(Modifier.width(8.dp))
                        HappiTextPill(
                            text = stringResource(R.string.action_full_month),
                            onClick = onClearSelectedDay,
                        )
                    }
                }
            }
            if (uiState.agenda.isEmpty()) {
                item(key = "emptyAgenda") {
                    HappiEmptyState(
                        icon = Icons.Rounded.EventBusy,
                        title = stringResource(
                            if (selectedDay != null) R.string.empty_day_title else R.string.empty_month_title,
                        ),
                        body = stringResource(
                            if (selectedDay != null) R.string.empty_day_body else R.string.empty_month_body,
                        ),
                    )
                }
            } else {
                items(
                    items = uiState.agenda,
                    key = { item -> item.birthday.id },
                ) { item ->
                    BirthdayCard(
                        item = item,
                        onClick = { onEditBirthday(item.birthday.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Preview(name = "Calendar", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun CalendarScreenPreview() {
    HappiTheme {
        CalendarScreen(
            uiState = PreviewData.calendarState(selectedDay = 7),
            onManageTags = {},
            onOpenBackup = {},
            onSelectTag = {},
            onPreviousMonth = {},
            onNextMonth = {},
            onSelectDay = {},
            onClearSelectedDay = {},
            onEditBirthday = {},
        )
    }
}
