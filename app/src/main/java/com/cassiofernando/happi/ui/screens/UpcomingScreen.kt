package com.cassiofernando.happi.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cassiofernando.happi.R
import com.cassiofernando.happi.domain.BirthdayMath
import com.cassiofernando.happi.ui.HappiUiState
import com.cassiofernando.happi.ui.components.BirthdayCard
import com.cassiofernando.happi.ui.components.BirthdayGroupHeader
import com.cassiofernando.happi.ui.components.HappiEmptyState
import com.cassiofernando.happi.ui.components.HappiHeader
import com.cassiofernando.happi.ui.components.HeroBirthdayCard
import com.cassiofernando.happi.ui.components.SearchAndGroupRow
import com.cassiofernando.happi.ui.components.TagFilterRail
import com.cassiofernando.happi.ui.preview.PreviewData
import com.cassiofernando.happi.ui.theme.HappiTheme
import com.cassiofernando.happi.ui.theme.MonoTextStyle
import com.cassiofernando.happi.ui.toggleAppLanguage

@Composable
fun UpcomingScreen(
    uiState: HappiUiState,
    onManageTags: () -> Unit,
    onOpenBackup: () -> Unit,
    onAddBirthday: () -> Unit,
    onEditBirthday: (String) -> Unit,
    onSelectTag: (String?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleGrouping: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        HappiHeader(
            subtitle = stringResource(R.string.subtitle_upcoming),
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
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "search") {
                SearchAndGroupRow(
                    query = uiState.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    grouped = uiState.groupByTag,
                    onToggleGrouping = onToggleGrouping,
                )
            }

            if (uiState.upcoming.isNotEmpty()) {
                item(key = "hero") {
                    HeroBirthdayCard(
                        item = uiState.upcoming.first(),
                        onClick = { onEditBirthday(uiState.upcoming.first().birthday.id) },
                    )
                }
            }

            item(key = "sectionHeader") {
                SectionHeader(
                    title = if (uiState.groupByTag) {
                        stringResource(R.string.title_grouped)
                    } else {
                        stringResource(R.string.title_upcoming)
                    },
                    count = uiState.upcoming.size,
                )
            }

            when {
                uiState.upcoming.isEmpty() && !uiState.hasBirthdays -> {
                    item(key = "emptyBirthdays") {
                        HappiEmptyState(
                            icon = Icons.Rounded.Cake,
                            title = stringResource(R.string.empty_birthdays_title),
                            body = stringResource(R.string.empty_birthdays_body),
                            actionLabel = stringResource(R.string.action_add_birthday),
                            onAction = onAddBirthday,
                        )
                    }
                }

                uiState.upcoming.isEmpty() && uiState.isFiltering -> {
                    item(key = "emptySearch") {
                        HappiEmptyState(
                            icon = Icons.Rounded.SearchOff,
                            title = stringResource(R.string.empty_search_title),
                            body = stringResource(R.string.empty_search_body),
                            actionLabel = stringResource(R.string.action_clear_filters),
                            onAction = onClearFilters,
                        )
                    }
                }

                uiState.groupByTag -> {
                    uiState.groups.forEachIndexed { index, group ->
                        val groupKey = group.tag?.let { "tag:$it" } ?: "untagged"
                        item(key = "groupHeader-$groupKey") {
                            BirthdayGroupHeader(
                                tag = group.tag,
                                count = group.birthdays.size,
                                modifier = Modifier.padding(top = if (index == 0) 0.dp else 4.dp),
                            )
                        }
                        items(
                            items = group.birthdays,
                            key = { item -> "birthday-$groupKey-${item.birthday.id}" },
                        ) { item ->
                            BirthdayCard(
                                item = item,
                                onClick = { onEditBirthday(item.birthday.id) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }

                else -> {
                    items(
                        items = uiState.upcoming,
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
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = title,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "sectionTitle",
            modifier = Modifier.weight(1f),
        ) { currentTitle ->
            Text(
                text = currentTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            AnimatedContent(targetState = count, label = "sectionCount") { currentCount ->
                Text(
                    text = currentCount.toString(),
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Preview(name = "Upcoming", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun UpcomingScreenPreview() {
    HappiTheme {
        UpcomingScreen(
            uiState = PreviewData.upcomingState(),
            onManageTags = {},
            onOpenBackup = {},
            onAddBirthday = {},
            onEditBirthday = {},
            onSelectTag = {},
            onSearchQueryChange = {},
            onToggleGrouping = {},
            onClearFilters = {},
        )
    }
}
