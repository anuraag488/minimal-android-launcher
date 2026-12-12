package com.anu.launcher.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.anu.launcher.R
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface

/**
 * Theme-aware popup menu that matches Dark, AMOLED, Light, Wallpaper, and Transparent Frosted Glass
 * themes cleanly without falling back to opaque default Material 3 DropdownMenu surfaces.
 */
@Composable
fun LauncherPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    alignment: Alignment = Alignment.TopEnd,
    offset: IntOffset = IntOffset(0, 0),
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(18.dp)

    Popup(
        alignment = alignment,
        offset = offset,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 188.dp, max = 264.dp)
                .heightIn(max = 420.dp),
            shape = shape,
            color = Color.Transparent,
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier
                    .frostedGlassSurface(
                        palette = palette,
                        shape = shape,
                        surfaceColor = palette.dialogSurface,
                        borderWidth = 1.dp,
                        elevatedSheen = true
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
fun LauncherPopupMenuItem(
    text: String,
    iconRes: Int? = null,
    selected: Boolean = false,
    badgeText: String? = null,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val resolvedTextColor = tint ?: if (selected) palette.primary else palette.textPrimary
    val resolvedIconColor = tint ?: if (selected) palette.primary else palette.textSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = resolvedIconColor,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = resolvedTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!badgeText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) palette.primary else palette.textMuted
            )
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = "Selected",
                tint = palette.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun LauncherPopupMenuDivider() {
    HorizontalDivider(
        color = LocalLauncherPalette.current.divider,
        modifier = Modifier.padding(vertical = 4.dp)
    )
}
