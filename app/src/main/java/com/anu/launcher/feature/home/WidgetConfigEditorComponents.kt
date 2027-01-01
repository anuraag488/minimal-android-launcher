package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.launcherCheckboxColors
import com.anu.launcher.core.ui.launcherOutlinedTextFieldColors

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.core.ui.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.theme.LocalLauncherPalette

internal enum class WidgetConfigEditorTab(val label: String, val iconRes: Int) {
    THIS_WIDGET("This Widget", R.drawable.ic_edit),
    SHARED_SETTINGS("Shared Settings", R.drawable.ic_settings)
}

@Composable
internal fun WidgetConfigEditorBottomBar(
    selectedTab: WidgetConfigEditorTab,
    onSelectTab: (WidgetConfigEditorTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WidgetConfigEditorTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .background(if (selected) palette.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) palette.primary else androidx.compose.ui.graphics.Color.Transparent,
                        shape = MaterialTheme.shapes.small
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 8.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(tab.iconRes),
                    contentDescription = null,
                    tint = if (selected) palette.onPrimaryContainer else palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun NotificationAppFilterPickerBlock(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedPackages: List<String>,
    uniqueApps: List<AppInfo>,
    iconShape: IconShapeOption,
    onTogglePackage: (String) -> Unit,
    onClear: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val selectedSet = remember(selectedPackages) { selectedPackages.toSet() }
    val filteredApps = remember(uniqueApps, searchQuery, selectedSet) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            if (selectedSet.isEmpty()) {
                uniqueApps
            } else {
                uniqueApps.sortedWith(
                    compareByDescending<AppInfo> { it.packageName in selectedSet }
                        .thenBy { it.label.lowercase() }
                )
            }
        } else {
            uniqueApps.mapNotNull { app ->
                val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                if (rank >= 0) app to rank else null
            }.sortedWith(
                compareBy<Pair<AppInfo, Int>> { it.second }
                    .thenBy { it.first.label.lowercase() }
            ).map { it.first }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpanded),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
            if (selectedPackages.isNotEmpty()) {
                TextButton(onClick = onClear) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall, color = palette.danger)
                }
            }
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        if (expanded) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = launcherOutlinedTextFieldColors(),
                placeholder = { Text("Search apps…", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(filteredApps, key = { it.packageName }, contentType = { "app_filter_row" }) { app ->
                    val isChecked = app.packageName in selectedSet
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onTogglePackage(app.packageName) }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            colors = launcherCheckboxColors(),
                            checked = isChecked,
                            onCheckedChange = { onTogglePackage(app.packageName) },
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AppIconImage(
                            app = app,
                            size = 24.dp,
                            iconShape = iconShape,
                            showNotificationBadge = false
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
