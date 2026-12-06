package com.cassiofernando.happi.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cassiofernando.happi.R
import com.cassiofernando.happi.data.BirthdayRepository
import com.cassiofernando.happi.domain.BirthdayMath
import com.cassiofernando.happi.ui.CreateTagOutcome
import com.cassiofernando.happi.ui.HappiUiState
import com.cassiofernando.happi.ui.components.BirthdayAvatar
import com.cassiofernando.happi.ui.components.CountdownPill
import com.cassiofernando.happi.ui.components.HappiPrimaryButton
import com.cassiofernando.happi.ui.components.HappiSecondaryButton
import com.cassiofernando.happi.ui.components.HappiSubHeader
import com.cassiofernando.happi.ui.components.HappiTagInputField
import com.cassiofernando.happi.ui.components.TagText
import com.cassiofernando.happi.ui.components.pressable
import com.cassiofernando.happi.ui.formatFullDate
import com.cassiofernando.happi.ui.formatMonthDay
import com.cassiofernando.happi.ui.initialOf
import com.cassiofernando.happi.ui.preview.PreviewData
import com.cassiofernando.happi.ui.rememberHappiLocale
import com.cassiofernando.happi.ui.theme.HappiTheme
import com.cassiofernando.happi.ui.theme.MonoTextStyle
import com.cassiofernando.happi.ui.toggleAppLanguage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

private const val NO_DATE = Long.MIN_VALUE
private const val MAX_NAME_LENGTH = 60
private const val MAX_TAG_LENGTH = 24

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBirthdayScreen(
    uiState: HappiUiState,
    birthdayId: String?,
    onBack: () -> Unit,
    onSave: (String?, String, LocalDate, List<String>) -> Unit,
    onDelete: (String) -> Unit,
    onCreateTag: (String) -> CreateTagOutcome,
    modifier: Modifier = Modifier,
) {
    val locale = rememberHappiLocale()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val existing = remember(birthdayId, uiState.birthdays) {
        birthdayId?.let { id -> uiState.birthdays.firstOrNull { it.id == id } }
    }
    val isEditing = birthdayId != null

    if (!uiState.isLoading && isEditing && existing == null) {
        androidx.compose.runtime.LaunchedEffect(birthdayId) { onBack() }
        return
    }

    var name by rememberSaveable(birthdayId, existing?.id) {
        mutableStateOf(existing?.name.orEmpty())
    }
    var epochDay by rememberSaveable(birthdayId, existing?.id) {
        mutableLongStateOf(existing?.epochDay ?: NO_DATE)
    }
    var selectedTags by rememberSaveable(
        birthdayId,
        existing?.id,
        stateSaver = stringListSaver,
    ) {
        mutableStateOf(existing?.tags.orEmpty())
    }
    var newTag by rememberSaveable { mutableStateOf("") }
    var tagError by rememberSaveable { mutableStateOf("") }
    var attemptedSave by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    val selectedDate = epochDay.takeIf { it != NO_DATE }?.let(LocalDate::ofEpochDay)
    val previewDays = selectedDate?.let { date ->
        ChronoUnit.DAYS.between(uiState.today, BirthdayMath.nextOccurrence(date, uiState.today))
    }
    val nameError = attemptedSave && name.isBlank()
    val dateError = attemptedSave && selectedDate == null
    val tagCount = selectedTags.size
    val tagDuplicateMessage = stringResource(R.string.tag_duplicate)
    val tagNameRequiredMessage = stringResource(R.string.tag_name_required)

    fun addTag() {
        val cleaned = BirthdayRepository.cleanTagName(newTag)
        when (onCreateTag(cleaned)) {
            CreateTagOutcome.Created -> {
                if (!selectedTags.contains(cleaned)) {
                    selectedTags = selectedTags + cleaned
                }
                newTag = ""
                tagError = ""
                focusManager.clearFocus()
            }

            CreateTagOutcome.Duplicate -> {
                val existingTag = uiState.tags.firstOrNull { it.equals(cleaned, ignoreCase = true) }
                if (existingTag != null && !selectedTags.contains(existingTag)) {
                    selectedTags = selectedTags + existingTag
                }
                tagError = tagDuplicateMessage
            }

            CreateTagOutcome.Invalid -> {
                tagError = tagNameRequiredMessage
            }
        }
    }

    fun save() {
        attemptedSave = true
        val date = selectedDate ?: return
        if (name.isBlank()) return
        keyboard?.hide()
        focusManager.clearFocus()
        onSave(birthdayId, name.trim(), date, selectedTags.toList())
        onBack()
    }

    Column(modifier = modifier.fillMaxSize()) {
        HappiSubHeader(
            title = stringResource(
                if (isEditing) R.string.action_edit_birthday else R.string.title_new_birthday,
            ),
            subtitle = stringResource(R.string.edit_saved_locally),
            onBack = onBack,
            onSwitchLanguage = ::toggleAppLanguage,
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 28.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "preview") {
                Column {
                    Text(
                        text = stringResource(R.string.preview_card),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                    )
                    PreviewBirthdayCard(
                        name = name,
                        date = selectedDate,
                        daysUntil = previewDays,
                        tags = selectedTags,
                    )
                }
            }
            item(key = "form") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    ),
                    shadowElevation = 1.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        NameField(
                            value = name,
                            onValueChange = { candidate ->
                                if (candidate.length <= MAX_NAME_LENGTH) name = candidate
                            },
                            isError = nameError,
                            onNext = { focusManager.clearFocus() },
                        )
                        if (nameError) {
                            Text(
                                text = stringResource(R.string.name_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }

                        DateField(
                            date = selectedDate,
                            isError = dateError,
                            onClick = { showDatePicker = true },
                        )
                        if (dateError) {
                            Text(
                                text = stringResource(R.string.date_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }

                        TagsSection(
                            tags = uiState.tags,
                            selectedTags = selectedTags,
                            selectedCount = tagCount,
                            newTag = newTag,
                            tagError = tagError,
                            onToggleTag = { tag ->
                                selectedTags = if (selectedTags.contains(tag)) {
                                    selectedTags - tag
                                } else {
                                    selectedTags + tag
                                }
                            },
                            onNewTagChange = { candidate ->
                                newTag = candidate
                                tagError = ""
                            },
                            onAddTag = ::addTag,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HappiSecondaryButton(
                                text = stringResource(R.string.action_cancel),
                                onClick = onBack,
                                modifier = Modifier.weight(1f),
                            )
                            HappiPrimaryButton(
                                text = stringResource(
                                    if (isEditing) R.string.action_save_changes else R.string.action_save_birthday,
                                ),
                                onClick = ::save,
                                leadingIcon = Icons.Rounded.Cake,
                                modifier = Modifier.weight(2f),
                            )
                        }

                        if (existing != null) {
                            TextButton(
                                onClick = { showDeleteDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_delete),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val selectableDates = remember(uiState.today) {
            PastOrTodaySelectableDates(uiState.today)
        }
        val initialMonth = (selectedDate ?: uiState.today.minusYears(25)).withDayOfMonth(1)
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.toUtcMillis(),
            initialDisplayedMonthMillis = initialMonth.toUtcMillis(),
            selectableDates = selectableDates,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            epochDay = utcMillisToLocalDate(millis).toEpochDay()
                            showDatePicker = false
                        }
                    },
                    enabled = pickerState.selectedDateMillis != null,
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(
                state = pickerState,
                title = {
                    Text(
                        text = stringResource(R.string.form_date_label),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                    )
                },
                showModeToggle = false,
            )
        }
    }

    if (showDeleteDialog && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_birthday_title)) },
            text = { Text(stringResource(R.string.delete_birthday_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        keyboard?.hide()
                        onDelete(existing.id)
                        // Navigation happens once the repository emits the updated list and
                        // the guard above sees that this birthday no longer exists. Popping
                        // here as well would pop the app back stack twice and leave it blank.
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
private fun NameField(value: String, onValueChange: (String) -> Unit, isError: Boolean, onNext: () -> Unit) {
    Column {
        Text(
            text = stringResource(R.string.form_name_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = stringResource(R.string.form_name_placeholder),
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            isError = isError,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                errorContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                cursorColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

@Composable
private fun DateField(date: LocalDate?, isError: Boolean, onClick: () -> Unit) {
    val locale = rememberHappiLocale()
    val label = stringResource(R.string.form_date_label)
    val displayValue = date?.let { formatFullDate(it, locale) }
        ?: stringResource(R.string.form_date_placeholder)
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .pressable(onClickLabel = label, onClick = onClick),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                if (isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (date == null) {
                        MaterialTheme.colorScheme.outline
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TagsSection(
    tags: List<String>,
    selectedTags: List<String>,
    selectedCount: Int,
    newTag: String,
    tagError: String,
    onToggleTag: (String) -> Unit,
    onNewTagChange: (String) -> Unit,
    onAddTag: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.form_tags_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = pluralStringResource(
                    R.plurals.form_selected_tags,
                    selectedCount,
                    selectedCount,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        if (tags.isEmpty()) {
            Text(
                text = stringResource(R.string.form_no_tags),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tags.forEach { tag ->
                    TagChip(
                        tag = tag,
                        selected = selectedTags.any { it.equals(tag, ignoreCase = true) },
                        onClick = { onToggleTag(tag) },
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HappiTagInputField(
                value = newTag,
                onValueChange = onNewTagChange,
                placeholder = stringResource(R.string.form_create_tag_placeholder),
                onDone = onAddTag,
                maxLength = MAX_TAG_LENGTH,
                isError = tagError.isNotEmpty(),
                modifier = Modifier.weight(1f),
            )
            HappiPrimaryButton(
                text = stringResource(R.string.form_add_tag),
                onClick = onAddTag,
                modifier = Modifier.heightIn(min = 48.dp),
                leadingIcon = Icons.Rounded.Add,
            )
        }
        if (tagError.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = tagError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun TagChip(tag: String, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "tagChipBackground",
    )
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .pressable(onClickLabel = tag, onClick = onClick)
            .background(background)
            .border(
                width = 1.dp,
                color = if (selected) background else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = tag,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun PreviewBirthdayCard(name: String, date: LocalDate?, daysUntil: Long?, tags: List<String>) {
    val locale = rememberHappiLocale()
    val displayName = name.trim().ifBlank { stringResource(R.string.preview_name_placeholder) }
    val displayDate = date?.let { formatMonthDay(it, locale) }
        ?: stringResource(R.string.form_date_placeholder)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BirthdayAvatar(
                name = displayName,
                urgent = daysUntil != null && daysUntil <= 3,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = displayDate,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                AnimatedContent(
                    targetState = daysUntil,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "previewCountdown",
                ) { currentDays ->
                    if (currentDays != null) {
                        CountdownPill(
                            daysUntil = currentDays,
                            urgent = currentDays <= 3,
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Text(
                                text = "--",
                                style = MonoTextStyle,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                if (tags.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.take(2).forEach { tag -> TagText(tag = tag) }
                    }
                }
            }
        }
    }
}

private class PastOrTodaySelectableDates(private val today: LocalDate) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val date = utcMillisToLocalDate(utcTimeMillis)
        return !date.isAfter(today) && date.year >= 1900
    }

    override fun isSelectableYear(year: Int): Boolean = year in 1900..today.year
}

private fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

@Preview(name = "Edit birthday", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun EditBirthdayScreenPreview() {
    HappiTheme {
        EditBirthdayScreen(
            uiState = PreviewData.upcomingState(),
            birthdayId = "1",
            onBack = {},
            onSave = { _, _, _, _ -> },
            onDelete = {},
            onCreateTag = { CreateTagOutcome.Created },
        )
    }
}

private val stringListSaver = listSaver<List<String>, String>(
    save = { it },
    restore = { it },
)
