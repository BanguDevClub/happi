package com.cassiofernando.happi.ui.screens

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassiofernando.happi.R
import com.cassiofernando.happi.data.BirthdayDraft
import com.cassiofernando.happi.data.BirthdayTextFormat
import com.cassiofernando.happi.data.MAX_IMPORT_CHARACTERS
import com.cassiofernando.happi.data.identityKey
import com.cassiofernando.happi.ui.HappiUiState
import com.cassiofernando.happi.ui.components.HappiPrimaryButton
import com.cassiofernando.happi.ui.components.HappiSecondaryButton
import com.cassiofernando.happi.ui.components.HappiSubHeader
import com.cassiofernando.happi.ui.components.pressable
import com.cassiofernando.happi.ui.preview.PreviewData
import com.cassiofernando.happi.ui.theme.HappiTheme
import com.cassiofernando.happi.ui.theme.MonoTextStyle
import com.cassiofernando.happi.ui.toggleAppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private data class ImportPreview(
    val drafts: List<BirthdayDraft>,
    val validCount: Int,
    val newCount: Int,
    val duplicateCount: Int,
    val invalidLineCount: Int,
)

@Composable
fun BackupScreen(
    uiState: HappiUiState,
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenLicenses: () -> Unit,
    onImportBirthdays: (List<BirthdayDraft>) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var isBusy by remember { mutableStateOf(false) }
    var importPreview by remember { mutableStateOf<ImportPreview?>(null) }

    val exportErrorMessage = stringResource(R.string.backup_export_error)
    val importReadErrorMessage = stringResource(R.string.backup_import_read_error)
    val importTooLargeMessage = stringResource(R.string.backup_import_too_large)
    val importEmptyMessage = stringResource(R.string.backup_import_empty)
    val importNoNewMessage = stringResource(R.string.backup_import_no_new)

    val birthdays = uiState.birthdays
    val today = uiState.today

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                val content = withContext(Dispatchers.Default) {
                    BirthdayTextFormat.export(birthdays)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                        output.write(content.toByteArray(Charsets.UTF_8))
                        output.flush()
                    } ?: throw IOException("Unable to open export destination")
                }
                onShowMessage(
                    resources.getQuantityString(
                        R.plurals.backup_export_success,
                        birthdays.size,
                        birthdays.size,
                    ),
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onShowMessage(exportErrorMessage)
            } finally {
                isBusy = false
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                val parsed = withContext(Dispatchers.IO) {
                    val text = readImportText(context.contentResolver, uri)
                    BirthdayTextFormat.parse(text, today)
                }
                if (parsed.birthdays.isEmpty()) {
                    onShowMessage(importEmptyMessage)
                    return@launch
                }
                val knownKeys = birthdays.mapTo(mutableSetOf()) { it.identityKey() }
                var newCount = 0
                var duplicateCount = 0
                parsed.birthdays.forEach { draft ->
                    if (knownKeys.add(draft.identityKey())) {
                        newCount++
                    } else {
                        duplicateCount++
                    }
                }
                if (newCount == 0) {
                    onShowMessage(importNoNewMessage)
                    return@launch
                }
                importPreview = ImportPreview(
                    drafts = parsed.birthdays,
                    validCount = parsed.birthdays.size,
                    newCount = newCount,
                    duplicateCount = duplicateCount,
                    invalidLineCount = parsed.invalidLineCount,
                )
            } catch (error: ImportTooLargeException) {
                onShowMessage(importTooLargeMessage)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onShowMessage(importReadErrorMessage)
            } finally {
                isBusy = false
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        HappiSubHeader(
            title = stringResource(R.string.backup_title),
            subtitle = stringResource(R.string.backup_subtitle),
            onBack = onBack,
            onSwitchLanguage = ::toggleAppLanguage,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 24.dp + navBarPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "intro") {
                IntroCard()
            }
            item(key = "export") {
                BackupActionCard(
                    icon = Icons.Rounded.FileDownload,
                    title = stringResource(R.string.backup_export_title),
                    body = stringResource(R.string.backup_export_body),
                ) {
                    if (birthdays.isEmpty()) {
                        Text(
                            text = stringResource(R.string.backup_export_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    HappiPrimaryButton(
                        text = stringResource(R.string.action_export),
                        onClick = {
                            exportLauncher.launch("happi-birthdays-${uiState.today}.txt")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = birthdays.isNotEmpty() && !isBusy,
                        leadingIcon = Icons.Rounded.FileDownload,
                    )
                }
            }
            item(key = "import") {
                BackupActionCard(
                    icon = Icons.Rounded.FileUpload,
                    title = stringResource(R.string.backup_import_title),
                    body = stringResource(R.string.backup_import_body),
                ) {
                    HappiSecondaryButton(
                        text = stringResource(R.string.action_import),
                        onClick = {
                            importLauncher.launch(
                                arrayOf(
                                    "text/plain",
                                    "text/*",
                                    "application/octet-stream",
                                ),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isBusy,
                        leadingIcon = Icons.Rounded.FileUpload,
                    )
                }
            }
            item(key = "format") {
                FormatCard()
            }
            item(key = "privacy") {
                SettingsEntryCard(
                    icon = Icons.Rounded.Lock,
                    title = stringResource(R.string.privacy_title),
                    subtitle = stringResource(R.string.privacy_card_subtitle),
                    onClick = onOpenPrivacy,
                )
            }
            item(key = "licenses") {
                SettingsEntryCard(
                    icon = Icons.Rounded.Info,
                    title = stringResource(R.string.licenses_title),
                    subtitle = stringResource(R.string.licenses_card_subtitle),
                    onClick = onOpenLicenses,
                )
            }
        }
    }

    importPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { importPreview = null },
            title = { Text(stringResource(R.string.backup_import_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.backup_import_found, preview.validCount))
                    Text(
                        text = stringResource(R.string.backup_import_new, preview.newCount),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (preview.duplicateCount > 0) {
                        Text(stringResource(R.string.backup_import_duplicates, preview.duplicateCount))
                    }
                    if (preview.invalidLineCount > 0) {
                        Text(stringResource(R.string.backup_import_invalid, preview.invalidLineCount))
                    }
                    Text(
                        text = stringResource(R.string.backup_import_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        importPreview = null
                        onImportBirthdays(preview.drafts)
                    },
                ) {
                    Text(stringResource(R.string.action_import_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { importPreview = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
private fun IntroCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = stringResource(R.string.backup_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun BackupActionCard(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
private fun FormatCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.backup_format_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.backup_format_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = stringResource(R.string.backup_format_sample),
                    style = MonoTextStyle.copy(fontSize = 12.sp, lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsEntryCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .pressable(onClickLabel = title, onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private class ImportTooLargeException : Exception()

private fun readImportText(resolver: ContentResolver, uri: Uri): String {
    val stream = resolver.openInputStream(uri) ?: throw IOException("Unable to open import file")
    stream.bufferedReader(Charsets.UTF_8).use { reader ->
        val result = StringBuilder()
        val buffer = CharArray(8 * 1024)
        while (true) {
            val count = reader.read(buffer)
            if (count < 0) break
            result.append(buffer, 0, count)
            if (result.length > MAX_IMPORT_CHARACTERS) {
                throw ImportTooLargeException()
            }
        }
        return result.toString()
    }
}

@Preview(name = "Backup and restore", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun BackupScreenPreview() {
    HappiTheme {
        BackupScreen(
            uiState = PreviewData.upcomingState(),
            onBack = {},
            onOpenPrivacy = {},
            onOpenLicenses = {},
            onImportBirthdays = {},
            onShowMessage = {},
        )
    }
}
