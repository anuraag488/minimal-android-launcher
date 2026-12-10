package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.NotificationCategoryFilter
import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationRuleDefaults
import com.anu.launcher.model.NotificationTextMatchMode
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationRuleEngine
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.util.UUID

data class NotificationRuleEditorSeed(
    val existingRule: NotificationRule? = null,
    val fromNotification: ActiveNotificationItem? = null
)

private val RuleHighlightSwatches = listOf(
    0xFFF59E0B.toInt(), // Amber
    0xFF3B82F6.toInt(), // Blue
    0xFF10B981.toInt(), // Emerald
    0xFFEF4444.toInt(), // Red
    0xFF8B5CF6.toInt(), // Violet
    0xFF06B6D4.toInt(), // Cyan
    0xFFF97316.toInt(), // Orange
    0xFFEC4899.toInt()  // Pink
)

private val SnoozeDurationPresets = listOf(5, 15, 30, 60, 120)

@Composable
fun NotificationRulesDialog(
    rules: List<NotificationRule>,
    onDismiss: () -> Unit,
    onCreateRule: () -> Unit,
    onEditRule: (NotificationRule) -> Unit,
    onToggleRule: (ruleId: String, enabled: Boolean) -> Unit,
    onDeleteRule: (ruleId: String) -> Unit
) {
    val palette = LocalLauncherPalette.current

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.86f
    ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_rule),
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Notification Rules",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${rules.count { it.enabled }} active of ${rules.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }

                    TextButton(onClick = onCreateRule) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New rule", color = palette.primary)
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.done),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                HorizontalDivider(color = palette.divider)

                if (rules.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_rule),
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No notification rules yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Automate notifications by app, title, text, ongoing/media status, or time of day — or long-press any notification card to create a rule from it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        TextButton(onClick = onCreateRule) {
                            Text("Create your first rule", color = palette.primary)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(rules, key = { it.id }) { rule ->
                            val condSummary = remember(rule) { NotificationRuleEngine.summarizeConditions(rule) }
                            val badges = remember(rule) { NotificationRuleEngine.actionBadges(rule) }
                            val borderColor = if (rule.enabled && rule.actionHighlight) {
                                Color(rule.highlightColorArgb).copy(alpha = 0.7f)
                            } else {
                                palette.borderSubtle
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (rule.enabled) palette.cardSurface else palette.cardSurfaceSubtle)
                                    .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                                    .clickable { onEditRule(rule) }
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rule.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (rule.enabled) palette.textPrimary else palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = condSummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = rule.enabled,
                                        onCheckedChange = { onToggleRule(rule.id, it) }
                                    )
                                }

                                if (badges.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        badges.forEach { badge ->
                                            val isHighlightBadge = badge == "Highlight"
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(
                                                        if (isHighlightBadge) {
                                                            Color(rule.highlightColorArgb).copy(alpha = 0.22f)
                                                        } else {
                                                            palette.primaryContainer
                                                        }
                                                    )
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isHighlightBadge) {
                                                        Color(rule.highlightColorArgb)
                                                    } else {
                                                        palette.onPrimaryContainer
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { onEditRule(rule) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("Edit", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                                    }
                                    TextButton(
                                        onClick = { onDeleteRule(rule.id) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("Delete", style = MaterialTheme.typography.labelSmall, color = palette.danger)
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.done))
                    }
                }
    }
}

@Composable
fun NotificationRuleEditorDialog(
    seed: NotificationRuleEditorSeed,
    allApps: List<AppInfo>,
    onDismiss: () -> Unit,
    onSave: (NotificationRule) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val existing = seed.existingRule
    val fromNotif = seed.fromNotification

    val initialRule = remember(seed) {
        existing ?: if (fromNotif != null) {
            NotificationRule(
                id = UUID.randomUUID().toString(),
                name = "${fromNotif.appName} rule",
                enabled = true,
                packageName = fromNotif.packageName,
                appLabel = fromNotif.appName,
                packageNames = listOf(fromNotif.packageName),
                appLabels = listOf(fromNotif.appName),
                titleMatchMode = if (fromNotif.title.isNotBlank() && !fromNotif.title.equals(fromNotif.appName, ignoreCase = true)) {
                    NotificationTextMatchMode.CONTAINS
                } else {
                    NotificationTextMatchMode.IGNORE
                },
                titlePattern = if (fromNotif.title.isNotBlank() && !fromNotif.title.equals(fromNotif.appName, ignoreCase = true)) {
                    fromNotif.title
                } else {
                    ""
                },
                textMatchMode = NotificationTextMatchMode.IGNORE,
                textPattern = "",
                flagFilter = when {
                    fromNotif.isOngoing -> NotificationFlagFilter.ONGOING_ONLY
                    fromNotif.isMedia -> NotificationFlagFilter.MEDIA_ONLY
                    else -> NotificationFlagFilter.ANY
                },
                actionIncludeInCard = fromNotif.isOngoing && !fromNotif.isMedia
            )
        } else {
            NotificationRule(
                id = UUID.randomUUID().toString(),
                name = ""
            )
        }
    }

    val initialSelectedApps = remember(initialRule.id) {
        val pkgs = initialRule.effectivePackageNames
        val lbls = initialRule.effectiveAppLabels
        linkedMapOf<String, String>().apply {
            pkgs.forEachIndexed { idx, pkg ->
                put(pkg, lbls.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: pkg)
            }
        }.toMap()
    }

    var name by remember(initialRule.id) { mutableStateOf(initialRule.name) }
    var selectedApps by remember(initialRule.id) { mutableStateOf(initialSelectedApps) }
    var titleMatchMode by remember(initialRule.id) { mutableStateOf(initialRule.titleMatchMode) }
    var titlePattern by remember(initialRule.id) { mutableStateOf(initialRule.titlePattern) }
    var textMatchMode by remember(initialRule.id) { mutableStateOf(initialRule.textMatchMode) }
    var textPattern by remember(initialRule.id) { mutableStateOf(initialRule.textPattern) }
    var flagFilter by remember(initialRule.id) { mutableStateOf(initialRule.flagFilter) }
    var categoryFilter by remember(initialRule.id) { mutableStateOf(initialRule.categoryFilter) }
    var timeWindowEnabled by remember(initialRule.id) { mutableStateOf(initialRule.timeWindowEnabled) }
    var startMinuteOfDay by remember(initialRule.id) { mutableIntStateOf(initialRule.startMinuteOfDay) }
    var endMinuteOfDay by remember(initialRule.id) { mutableIntStateOf(initialRule.endMinuteOfDay) }

    var actionIncludeInCard by remember(initialRule.id) { mutableStateOf(initialRule.actionIncludeInCard) }
    var actionPinToTop by remember(initialRule.id) { mutableStateOf(initialRule.actionPinToTop) }
    var actionHighlight by remember(initialRule.id) { mutableStateOf(initialRule.actionHighlight) }
    var highlightColorArgb by remember(initialRule.id) { mutableIntStateOf(initialRule.highlightColorArgb) }
    var actionAutoCopyOtp by remember(initialRule.id) { mutableStateOf(initialRule.actionAutoCopyOtp) }
    var actionAutoTap by remember(initialRule.id) { mutableStateOf(initialRule.actionAutoTap) }
    var autoTapActionQuery by remember(initialRule.id) { mutableStateOf(initialRule.autoTapActionQuery) }
    var actionSnooze by remember(initialRule.id) { mutableStateOf(initialRule.actionSnooze) }
    var snoozeDurationMinutes by remember(initialRule.id) { mutableIntStateOf(initialRule.snoozeDurationMinutes) }
    var actionAutoDismiss by remember(initialRule.id) { mutableStateOf(initialRule.actionAutoDismiss) }

    var pickingApp by remember { mutableStateOf(false) }
    var appSearchQuery by remember { mutableStateOf("") }

    val availableActionLabels = remember(fromNotif) {
        fromNotif?.actions
            ?.filter { !it.hasRemoteInput && it.title.isNotBlank() }
            ?.map { it.title }
            ?.distinct()
            .orEmpty()
    }

    val selectedPkgList = selectedApps.keys.toList()
    val selectedLabelList = selectedApps.values.toList()
    val previewRule = NotificationRule(
        id = initialRule.id,
        name = name.trim().ifEmpty {
            when {
                selectedLabelList.size == 1 -> "${selectedLabelList.first()} rule"
                selectedLabelList.size > 1 -> "${selectedLabelList.first()} +${selectedLabelList.size - 1} rule"
                categoryFilter != NotificationCategoryFilter.ANY -> "${categoryFilter.label} notifications rule"
                else -> "Notification Rule"
            }
        },
        enabled = initialRule.enabled,
        packageName = selectedPkgList.firstOrNull(),
        appLabel = selectedLabelList.firstOrNull(),
        packageNames = selectedPkgList,
        appLabels = selectedLabelList,
        titleMatchMode = titleMatchMode,
        titlePattern = titlePattern.trim(),
        textMatchMode = textMatchMode,
        textPattern = textPattern.trim(),
        flagFilter = flagFilter,
        categoryFilter = categoryFilter,
        timeWindowEnabled = timeWindowEnabled,
        startMinuteOfDay = startMinuteOfDay,
        endMinuteOfDay = endMinuteOfDay,
        actionIncludeInCard = actionIncludeInCard,
        actionPinToTop = actionPinToTop,
        actionHighlight = actionHighlight,
        highlightColorArgb = highlightColorArgb,
        actionAutoCopyOtp = actionAutoCopyOtp,
        actionAutoTap = actionAutoTap,
        autoTapActionQuery = autoTapActionQuery.trim(),
        actionSnooze = actionSnooze,
        snoozeDurationMinutes = snoozeDurationMinutes,
        actionAutoDismiss = actionAutoDismiss
    )

    val isDestructiveWithoutCondition = (actionAutoDismiss || actionSnooze) && !previewRule.hasAnyCondition
    val canSave = previewRule.hasAnyAction && !isDestructiveWithoutCondition

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.90f
    ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (pickingApp) {
                            if (selectedApps.isEmpty()) "Choose Apps (Any)" else "Choose Apps (${selectedApps.size})"
                        } else if (existing != null) {
                            "Edit Notification Rule"
                        } else {
                            "New Notification Rule"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(
                        onClick = { if (pickingApp) pickingApp = false else onDismiss() },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.cancel),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                HorizontalDivider(color = palette.divider)

                if (pickingApp) {
                    val uniqueApps = remember(allApps) {
                        allApps.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
                    }
                    val filteredApps = remember(uniqueApps, appSearchQuery, selectedApps) {
                        val q = appSearchQuery.trim()
                        val matching = if (q.isEmpty()) uniqueApps else uniqueApps.filter {
                            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
                        }
                        matching.sortedWith(
                            compareByDescending<AppInfo> { it.packageName in selectedApps }
                                .thenBy { it.label.lowercase() }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(14.dp)
                    ) {
                        OutlinedTextField(
                            value = appSearchQuery,
                            onValueChange = { appSearchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            placeholder = { Text("Search installed apps…") }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 390.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            item(key = "any_app_opt") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selectedApps.isEmpty()) palette.primaryContainer else palette.cardSurfaceSubtle)
                                        .clickable {
                                            selectedApps = emptyMap()
                                            pickingApp = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_apps),
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = if (selectedApps.isEmpty()) "Any app (selected)" else "Any app (clear selection)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                            items(filteredApps, key = { it.packageName }) { app ->
                                val selected = app.packageName in selectedApps
                                val toggleApp = {
                                    selectedApps = if (selected) {
                                        selectedApps - app.packageName
                                    } else {
                                        selectedApps + (app.packageName to app.label)
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
                                        .clickable(onClick = toggleApp)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = selected,
                                        onCheckedChange = { toggleApp() }
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    AppIconImage(app = app, size = 30.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = palette.divider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedApps.isEmpty()) {
                                    "Matches any app"
                                } else {
                                    "${selectedApps.size} app${if (selectedApps.size == 1) "" else "s"} selected"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted
                            )
                            Row {
                                if (selectedApps.isNotEmpty()) {
                                    TextButton(onClick = { selectedApps = emptyMap() }) {
                                        Text("Clear", color = palette.textSecondary)
                                    }
                                }
                                TextButton(onClick = { pickingApp = false }) {
                                    Text(stringResource(R.string.done), color = palette.primary)
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Rule name") },
                            placeholder = { Text("e.g. Copy Bank OTPs, Pin Delivery") }
                        )

                        Text(
                            text = "Conditions (all set conditions must match)",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )

                        // 1. Multi-app package selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                .clickable { pickingApp = true }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (selectedApps.size > 1) "Apps (${selectedApps.size} — matches any selected)" else "Apps",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                    Text(
                                        text = NotificationRuleEngine.summarizeApps(selectedLabelList, selectedPkgList),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (selectedApps.isEmpty()) "Select" else "Edit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primary
                                )
                            }
                            if (selectedApps.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    selectedApps.entries.forEach { (pkg, lbl) ->
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(palette.primaryContainer)
                                                .clickable { selectedApps = selectedApps - pkg }
                                                .padding(horizontal = 9.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = lbl,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.onPrimaryContainer,
                                                maxLines = 1
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                painter = painterResource(R.drawable.ic_close),
                                                contentDescription = "Remove $lbl",
                                                tint = palette.onPrimaryContainer,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 1b. Notification category condition
                        Text(
                            text = "Notification category",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                        if (fromNotif != null) {
                            val detectedCat = NotificationCategoryFilter.fromNotificationCategory(fromNotif.category)
                            val detectedText = if (detectedCat != NotificationCategoryFilter.ANY) {
                                detectedCat.label
                            } else {
                                fromNotif.category?.takeIf { it.isNotBlank() } ?: "Uncategorized"
                            }
                            Text(
                                text = "Selected notification category: $detectedText",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NotificationCategoryFilter.entries.forEach { cat ->
                                RuleChoicePill(
                                    label = cat.label,
                                    selected = categoryFilter == cat,
                                    onClick = { categoryFilter = cat }
                                )
                            }
                        }

                        // 2. Title condition
                        Text(
                            text = "Title match",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NotificationTextMatchMode.entries.forEach { mode ->
                                RuleChoicePill(
                                    label = mode.label,
                                    selected = titleMatchMode == mode,
                                    onClick = { titleMatchMode = mode }
                                )
                            }
                        }
                        if (titleMatchMode != NotificationTextMatchMode.IGNORE) {
                            OutlinedTextField(
                                value = titlePattern,
                                onValueChange = { titlePattern = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        if (titleMatchMode == NotificationTextMatchMode.REGEX) "Regex pattern…" else "Title text…"
                                    )
                                }
                            )
                        }

                        // 3. Body text condition
                        Text(
                            text = "Text / body match",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NotificationTextMatchMode.entries.forEach { mode ->
                                RuleChoicePill(
                                    label = mode.label,
                                    selected = textMatchMode == mode,
                                    onClick = { textMatchMode = mode }
                                )
                            }
                        }
                        if (textMatchMode != NotificationTextMatchMode.IGNORE) {
                            OutlinedTextField(
                                value = textPattern,
                                onValueChange = { textPattern = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        if (textMatchMode == NotificationTextMatchMode.REGEX) "Regex pattern…" else "Message body text…"
                                    )
                                }
                            )
                        }

                        // 4. Ongoing / Media flag condition
                        Text(
                            text = "Ongoing / Media filter",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NotificationFlagFilter.entries.forEach { filter ->
                                RuleChoicePill(
                                    label = filter.label,
                                    selected = flagFilter == filter,
                                    onClick = { flagFilter = filter }
                                )
                            }
                        }

                        // 5. Time window condition
                        RuleActionToggleRow(
                            title = "Limit to time window",
                            subtitle = if (timeWindowEnabled) {
                                "Active ${NotificationRuleEngine.formatMinuteOfDay(startMinuteOfDay)} to ${NotificationRuleEngine.formatMinuteOfDay(endMinuteOfDay)}" +
                                    if (startMinuteOfDay > endMinuteOfDay) " (overnight)" else ""
                            } else {
                                "Applies at any time of day"
                            },
                            checked = timeWindowEnabled,
                            onCheckedChange = { timeWindowEnabled = it }
                        )
                        if (timeWindowEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TimeWindowStepper(
                                    label = "Start",
                                    minuteOfDay = startMinuteOfDay,
                                    onChange = { startMinuteOfDay = it },
                                    modifier = Modifier.weight(1f)
                                )
                                TimeWindowStepper(
                                    label = "End",
                                    minuteOfDay = endMinuteOfDay,
                                    onChange = { endMinuteOfDay = it },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        HorizontalDivider(color = palette.divider)

                        Text(
                            text = "Actions (you can combine multiple)",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )

                        // Action 1: Include in card
                        RuleActionToggleRow(
                            title = "Include in card",
                            subtitle = "Always show in Notification Widget even when 'Hide ongoing & non-clearable' is enabled",
                            checked = actionIncludeInCard,
                            onCheckedChange = { actionIncludeInCard = it }
                        )

                        // Action 2: Pin to top
                        RuleActionToggleRow(
                            title = "Pin to top",
                            subtitle = "Keep matching notifications pinned at the top of the list",
                            checked = actionPinToTop,
                            onCheckedChange = { actionPinToTop = it }
                        )

                        // Action 3: Highlight
                        RuleActionToggleRow(
                            title = "Highlight",
                            subtitle = "Show a custom accent border & subtle card glow",
                            checked = actionHighlight,
                            onCheckedChange = { actionHighlight = it }
                        )
                        if (actionHighlight) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RuleHighlightSwatches.forEach { argb ->
                                    val isSelected = highlightColorArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(if (isSelected) 32.dp else 28.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) Color.White else palette.borderSubtle,
                                                shape = CircleShape
                                            )
                                            .clickable { highlightColorArgb = argb },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_check),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Action 4: Auto-copy OTP
                        RuleActionToggleRow(
                            title = "Auto-copy OTP",
                            subtitle = "Automatically extract a 4–8 digit verification code and copy it to clipboard",
                            checked = actionAutoCopyOtp,
                            onCheckedChange = { actionAutoCopyOtp = it }
                        )

                        // Action 5: Auto-tap action
                        RuleActionToggleRow(
                            title = "Auto-tap action",
                            subtitle = "Automatically press a matching notification button (e.g. Mark as read)",
                            checked = actionAutoTap,
                            onCheckedChange = { actionAutoTap = it }
                        )
                        if (actionAutoTap) {
                            OutlinedTextField(
                                value = autoTapActionQuery,
                                onValueChange = { autoTapActionQuery = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("Action button label contains") },
                                placeholder = { Text("e.g. Mark as read") }
                            )
                            if (availableActionLabels.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    availableActionLabels.forEach { lbl ->
                                        RuleChoicePill(
                                            label = lbl,
                                            selected = autoTapActionQuery.equals(lbl, ignoreCase = true),
                                            onClick = { autoTapActionQuery = lbl }
                                        )
                                    }
                                }
                            }
                        }

                        // Action 6: Snooze
                        RuleActionToggleRow(
                            title = "Snooze",
                            subtitle = "Snooze matching notifications for a set duration",
                            checked = actionSnooze,
                            onCheckedChange = {
                                actionSnooze = it
                                if (it) actionAutoDismiss = false
                            }
                        )
                        if (actionSnooze) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SnoozeDurationPresets.forEach { mins ->
                                    val label = if (mins >= 60) "${mins / 60}h" else "${mins}m"
                                    RuleChoicePill(
                                        label = label,
                                        selected = snoozeDurationMinutes == mins,
                                        onClick = { snoozeDurationMinutes = mins }
                                    )
                                }
                            }
                        }

                        // Action 7: Auto-dismiss
                        RuleActionToggleRow(
                            title = "Auto-dismiss",
                            subtitle = "Automatically dismiss matching notifications from Android",
                            checked = actionAutoDismiss,
                            onCheckedChange = {
                                actionAutoDismiss = it
                                if (it) actionSnooze = false
                            }
                        )

                        if (isDestructiveWithoutCondition) {
                            Text(
                                text = "Add at least one condition (Apps, Category, Title, Text, Flag, or Time window) before enabling Auto-dismiss or Snooze.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.danger
                            )
                        } else if (!previewRule.hasAnyAction) {
                            Text(
                                text = "Select at least one action to save this rule.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }

                    HorizontalDivider(color = palette.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel))
                        }
                        TextButton(
                            onClick = { onSave(previewRule) },
                            enabled = canSave
                        ) {
                            Text(stringResource(R.string.save))
                        }
                    }
                }
    }
}

@Composable
private fun RuleChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.primary else palette.borderSubtle,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun RuleActionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TimeWindowStepper(
    label: String,
    minuteOfDay: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = { onChange((minuteOfDay - 30 + 1440) % 1440) },
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_remove),
                contentDescription = "Earlier $label",
                tint = palette.textPrimary,
                modifier = Modifier.size(15.dp)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
            Text(
                text = NotificationRuleEngine.formatMinuteOfDay(minuteOfDay),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary
            )
        }
        IconButton(
            onClick = { onChange((minuteOfDay + 30) % 1440) },
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = "Later $label",
                tint = palette.textPrimary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
