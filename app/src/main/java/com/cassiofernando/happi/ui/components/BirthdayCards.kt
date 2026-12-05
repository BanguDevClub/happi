package com.cassiofernando.happi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassiofernando.happi.R
import com.cassiofernando.happi.domain.UpcomingBirthday
import com.cassiofernando.happi.ui.formatMonthDay
import com.cassiofernando.happi.ui.initialOf
import com.cassiofernando.happi.ui.rememberHappiLocale
import com.cassiofernando.happi.ui.theme.MonoTextStyle
import com.cassiofernando.happi.ui.theme.PlusJakartaSans
import com.cassiofernando.happi.ui.theme.Rubik

@Composable
fun BirthdayCard(item: UpcomingBirthday, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val locale = rememberHappiLocale()
    val urgent = item.daysUntil <= 3
    val editLabel = stringResource(R.string.action_edit_birthday)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .pressable(onClickLabel = editLabel, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BirthdayAvatar(
                name = item.birthday.name,
                urgent = urgent,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.birthday.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatMonthDay(item.birthday.date, locale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                CountdownPill(daysUntil = item.daysUntil, urgent = urgent)
                if (item.birthday.tags.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.birthday.tags.take(2).forEach { tag ->
                            TagText(tag = tag)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeroBirthdayCard(item: UpcomingBirthday, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val locale = rememberHappiLocale()
    val scheme = MaterialTheme.colorScheme
    val editLabel = stringResource(R.string.action_edit_birthday)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .pressable(onClickLabel = editLabel, onClick = onClick)
            .background(Brush.linearGradient(listOf(scheme.primary, scheme.primaryContainer))),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.98f, -size.height * 0.08f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.minDimension * 0.4f,
                center = Offset(size.width * 0.1f, size.height * 1.05f),
            )
        }
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.title_next_birthday),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onPrimary.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.birthday.name,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 24.sp,
                            lineHeight = 28.sp,
                        ),
                        color = scheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatMonthDay(item.birthday.date, locale),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onPrimary.copy(alpha = 0.9f),
                    )
                }
                Spacer(Modifier.width(12.dp))
                HeroCountdown(
                    daysUntil = item.daysUntil,
                    modifier = Modifier.widthIn(min = 80.dp),
                )
            }
            if (item.birthday.tags.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item.birthday.tags.take(3).forEach { tag ->
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.18f),
                            contentColor = scheme.onPrimary,
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCountdown(daysUntil: Long, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.primary,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = com.cassiofernando.happi.ui.countdownNumber(daysUntil),
                style = MaterialTheme.typography.headlineLarge,
                color = scheme.primary,
                maxLines = 1,
            )
            Text(
                text = com.cassiofernando.happi.ui.countdownUnit(daysUntil),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun BirthdayAvatar(name: String, urgent: Boolean, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val background = if (urgent) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (urgent) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.primary
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initialOf(name),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = Rubik,
                fontWeight = FontWeight.SemiBold,
            ),
            color = contentColor,
        )
    }
}

@Composable
fun CountdownPill(daysUntil: Long, urgent: Boolean, modifier: Modifier = Modifier) {
    val background = if (urgent) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (urgent) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = background,
        contentColor = contentColor,
    ) {
        Text(
            text = com.cassiofernando.happi.ui.countdownShort(daysUntil),
            style = MonoTextStyle,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun TagText(tag: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.widthIn(max = 78.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(tagColor(tag)),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = tag,
            style = MaterialTheme.typography.labelSmall,
            color = tagColor(tag),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun BirthdayGroupHeader(tag: String?, count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tag != null) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(tagColor(tag)),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = tag ?: stringResource(R.string.untagged),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = count.toString(),
            style = MonoTextStyle,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        )
    }
}

@Composable
fun HappiEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(18.dp))
                HappiPrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    modifier = Modifier.heightIn(min = 46.dp),
                )
            }
        }
    }
}
