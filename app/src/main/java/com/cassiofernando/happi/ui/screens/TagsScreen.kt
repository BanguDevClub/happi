package com.cassiofernando.happi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cassiofernando.happi.R
import com.cassiofernando.happi.data.BirthdayRepository
import com.cassiofernando.happi.ui.CreateTagOutcome
import com.cassiofernando.happi.ui.HappiUiState
import com.cassiofernando.happi.ui.components.HappiEmptyState
import com.cassiofernando.happi.ui.components.HappiPrimaryButton
import com.cassiofernando.happi.ui.components.HappiSubHeader
import com.cassiofernando.happi.ui.components.HappiTagInputField
import com.cassiofernando.happi.ui.components.tagColor
import com.cassiofernando.happi.ui.preview.PreviewData
import com.cassiofernando.happi.ui.theme.HappiTheme
import com.cassiofernando.happi.ui.toggleAppLanguage

private const val MAX_TAG_LENGTH = 24

@Composable
fun TagsScreen(
    uiState: HappiUiState,
    onBack: () -> Unit,
    onCreateTag: (String) -> CreateTagOutcome,
    onRenameTag: (String, String) -> Unit,
    onDeleteTag: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var newTag by rememberSaveable { mutableStateOf("") }
    var creationError by rememberSaveable { mutableStateOf("") }
    var tagToDelete by rememberSaveable { mutableStateOf("") }
    var tagToRename by rememberSaveable { mutableStateOf("") }
    var renameValue by rememberSaveable { mutableStateOf("") }
    var renameError by rememberSaveable { mutableStateOf("") }
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val tagDuplicateMessage = stringResource(R.string.tag_duplicate)
    val tagNameRequiredMessage = stringResource(R.string.tag_name_required)

    fun create() {
        when (onCreateTag(BirthdayRepository.cleanTagName(newTag))) {
            CreateTagOutcome.Created -> {
                newTag = ""
                creationError = ""
            }

            CreateTagOutcome.Duplicate -> {
                creationError = tagDuplicateMessage
            }

            CreateTagOutcome.Invalid -> {
                creationError = tagNameRequiredMessage
            }
        }
    }

    fun openRename(tag: String) {
        tagToRename = tag
        renameValue = tag
        renameError = ""
    }

    fun confirmRename() {
        val cleaned = BirthdayRepository.cleanTagName(renameValue)
        when {
            cleaned.isEmpty() -> renameError = tagNameRequiredMessage

            uiState.tags.any { !it.equals(tagToRename, ignoreCase = true) && it.equals(cleaned, true) } ->
                renameError = tagDuplicateMessage

            else -> {
                onRenameTag(tagToRename, cleaned)
                tagToRename = ""
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        HappiSubHeader(
            title = stringResource(R.string.title_manage_tags),
            subtitle = stringResource(R.string.manage_tags_subtitle),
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
                bottom = 24.dp + navBarPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "intro") {
                Text(
                    text = stringResource(R.string.manage_tags_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item(key = "createTag") {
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
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HappiTagInputField(
                                value = newTag,
                                onValueChange = { candidate ->
                                    newTag = candidate
                                    creationError = ""
                                },
                                placeholder = stringResource(R.string.tags_new_placeholder),
                                onDone = ::create,
                                maxLength = MAX_TAG_LENGTH,
                                isError = creationError.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                            )
                            HappiPrimaryButton(
                                text = stringResource(R.string.action_create),
                                onClick = ::create,
                            )
                        }
                        if (creationError.isNotEmpty()) {
                            Text(
                                text = creationError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                            )
                        }
                    }
                }
            }
            if (uiState.tags.isEmpty()) {
                item(key = "emptyTags") {
                    HappiEmptyState(
                        icon = Icons.Rounded.Sell,
                        title = stringResource(R.string.empty_tags_title),
                        body = stringResource(R.string.empty_tags_body),
                    )
                }
            } else {
                items(uiState.tags, key = { it }) { tag ->
                    val usage = uiState.birthdays.count { birthday ->
                        birthday.tags.any { it.equals(tag, ignoreCase = true) }
                    }
                    TagRow(
                        tag = tag,
                        usage = usage,
                        onRename = { openRename(tag) },
                        onDelete = { tagToDelete = tag },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (tagToRename.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { tagToRename = "" },
            title = { Text(stringResource(R.string.rename_tag_title)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = renameValue,
                        onValueChange = { candidate ->
                            renameValue = candidate.take(MAX_TAG_LENGTH)
                            renameError = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.tag_name_label)) },
                        singleLine = true,
                        isError = renameError.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            cursorColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                    if (renameError.isNotEmpty()) {
                        Text(
                            text = renameError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = ::confirmRename) {
                    Text(stringResource(R.string.action_rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { tagToRename = "" }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (tagToDelete.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { tagToDelete = "" },
            title = { Text(stringResource(R.string.delete_tag_title, tagToDelete)) },
            text = { Text(stringResource(R.string.delete_tag_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val tag = tagToDelete
                        tagToDelete = ""
                        onDeleteTag(tag)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { tagToDelete = "" }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
private fun TagRow(
    tag: String,
    usage: Int,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(tagColor(tag), CircleShape),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pluralStringResource(R.plurals.tag_usage, usage, usage),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRename) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.cd_edit_tag, tag),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.cd_delete_tag, tag),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Preview(name = "Manage tags", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun TagsScreenPreview() {
    HappiTheme {
        TagsScreen(
            uiState = PreviewData.upcomingState(),
            onBack = {},
            onCreateTag = { CreateTagOutcome.Created },
            onRenameTag = { _, _ -> },
            onDeleteTag = {},
        )
    }
}
