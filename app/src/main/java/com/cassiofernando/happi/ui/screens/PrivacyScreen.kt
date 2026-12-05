package com.cassiofernando.happi.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cassiofernando.happi.R
import com.cassiofernando.happi.ui.components.HappiSecondaryButton
import com.cassiofernando.happi.ui.components.HappiSubHeader
import com.cassiofernando.happi.ui.theme.HappiTheme
import com.cassiofernando.happi.ui.toggleAppLanguage

private const val PRIVACY_CONTACT_URL = "https://github.com/BanguDevClub/happi/issues"

private data class PolicySection(@StringRes val title: Int, @StringRes val body: Int)

private val policySections = listOf(
    PolicySection(R.string.privacy_data_title, R.string.privacy_data_body),
    PolicySection(R.string.privacy_sharing_title, R.string.privacy_sharing_body),
    PolicySection(R.string.privacy_transfers_title, R.string.privacy_transfers_body),
    PolicySection(R.string.privacy_retention_title, R.string.privacy_retention_body),
    PolicySection(R.string.privacy_security_title, R.string.privacy_security_body),
    PolicySection(R.string.privacy_children_title, R.string.privacy_children_body),
    PolicySection(R.string.privacy_changes_title, R.string.privacy_changes_body),
)

@Composable
fun PrivacyScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(modifier = modifier.fillMaxSize()) {
        HappiSubHeader(
            title = stringResource(R.string.privacy_title),
            subtitle = stringResource(R.string.privacy_updated),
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
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.privacy_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
            items(policySections, key = { it.title }) { section ->
                PolicySectionCard(
                    title = stringResource(section.title),
                    body = stringResource(section.body),
                )
            }
            item(key = "contact") {
                PolicySectionCard(
                    title = stringResource(R.string.privacy_contact_title),
                    body = stringResource(R.string.privacy_contact_body),
                ) {
                    HappiSecondaryButton(
                        text = stringResource(R.string.privacy_contact_action),
                        onClick = {
                            try {
                                uriHandler.openUri(PRIVACY_CONTACT_URL)
                            } catch (_: RuntimeException) {
                                // Keep the policy readable even when no browser can handle the link.
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun PolicySectionCard(title: String, body: String, action: (@Composable () -> Unit)? = null) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (action != null) {
                Spacer(Modifier.height(14.dp))
                action()
            }
        }
    }
}

@Preview(name = "Privacy policy", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun PrivacyScreenPreview() {
    HappiTheme {
        PrivacyScreen(onBack = {})
    }
}
