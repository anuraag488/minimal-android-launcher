package com.anu.launcher.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.ui.theme.LocalLauncherPalette

@Composable
internal fun TokenBarReorderRow(
    title: String,
    subtitle: String,
    cardShape: Shape,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canRemove: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    moveUpDescription: String = "Move left",
    moveDownDescription: String = "Move right",
    removeDescription: String = "Remove",
    actionButtonSize: Dp = 30.dp,
    leadingIcon: @Composable () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, cardShape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leadingIcon()
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        CompactIconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(actionButtonSize)) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_up),
                contentDescription = moveUpDescription,
                tint = if (canMoveUp) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                modifier = Modifier.size(16.dp)
            )
        }
        CompactIconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(actionButtonSize)) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_down),
                contentDescription = moveDownDescription,
                tint = if (canMoveDown) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                modifier = Modifier.size(16.dp)
            )
        }
        CompactIconButton(onClick = onRemove, enabled = canRemove, modifier = Modifier.size(actionButtonSize)) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = removeDescription,
                tint = if (canRemove) palette.danger else palette.textHint.copy(alpha = 0.35f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
internal fun TokenBarSelectableRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    cardShape: Shape,
    onClick: () -> Unit,
    subtitleColor: Color = LocalLauncherPalette.current.textMuted,
    verticalPadding: Dp = 8.dp,
    actionDescription: String = if (selected) "Remove $title" else "Add $title",
    leadingIcon: @Composable () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(if (selected) palette.primaryContainer.copy(alpha = 0.45f) else palette.cardSurfaceSubtle)
            .border(
                width = if (selected) 1.dp else 0.75.dp,
                color = if (selected) palette.primary else palette.borderSubtle,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leadingIcon()
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            painter = painterResource(if (selected) R.drawable.ic_check else R.drawable.ic_add),
            contentDescription = actionDescription,
            tint = if (selected) palette.primary else palette.textSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun TokenBarResetDoneFooter(
    showReset: Boolean,
    resetLabel: String,
    onReset: () -> Unit,
    onDone: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Spacer(modifier = Modifier.height(10.dp))
    HorizontalDivider(color = palette.divider)
    Spacer(modifier = Modifier.height(4.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showReset) {
            TextButton(onClick = onReset) {
                Text(resetLabel, color = palette.textSecondary)
            }
        } else {
            Spacer(modifier = Modifier.width(1.dp))
        }
        TextButton(onClick = onDone) {
            Text("Done", color = palette.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}
