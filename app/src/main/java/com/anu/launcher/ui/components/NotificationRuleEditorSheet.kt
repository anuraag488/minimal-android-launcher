package com.anu.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.anu.launcher.R
import com.anu.launcher.data.NotificationHistoryEntry
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.NotificationCategoryFilter
import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationRuleDefaults
import com.anu.launcher.model.NotificationTextMatchMode
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationRuleEngine
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.util.Locale
import java.util.UUID

data class RuleEditorSheetSeed(
    val existingRule: NotificationRule? = null,
    val fromNotification: ActiveNotificationItem? = null,
    val fromHistoryEntry: NotificationHistoryEntry? = null
)

private val RULE_HIGHLIGHT_SWATCHES = listOf(
    0xFFF59E0B.toInt(),
    0xFFEF4444.toInt(),
    0xFF10B981.toInt(),
    0xFF3B82F6.toInt(),
    0xFF8B5CF6.toInt(),
    0xFFEC4899.toInt(),
    0xFF06B6D4.toInt()
)

private fun formatMinuteOfDay(minuteOfDay: Int): String {
    val clamped = ((minuteOfDay % 1440) + 1440) % 1440
    val h = clamped / 60
    val m = clamped % 60
    return String.format(Locale.getDefault(), "%02d:%02d", h, m)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationRulesSheetDialog(
    rules: List<NotificationRule>,
    onDismiss: () -> Unit,
    onCreateRule: () -> Unit,
    onEditRule: (NotificationRule) -> Unit,
    onToggleRule: (String, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${rules.count { it.enabled }} of ${rules.size} active",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                TextButton(onClick = onCreateRule) {
                    Text("+ New", color = palette.primary, fontWeight = FontWeight.SemiBold)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            if (rules.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No notification rules yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onCreateRule) {
                            Text("Create your first rule", color = palette.primary)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rules, key = { it.id }) { rule ->
                        val conditionParts = remember(rule) {
                            buildList {
                                val apps = rule.effectiveAppLabels
                                if (apps.isNotEmpty()) {
                                    add(
                                        if (apps.size <= 2) apps.joinToString(", ")
                                        else "${apps.take(2).joinToString(", ")} +${apps.size - 2}"
                                    )
                                }
                                if (rule.titleMatchMode != NotificationTextMatchMode.IGNORE && rule.titlePattern.isNotBlank()) {
                                    add("Title ${rule.titleMatchMode.label.lowercase()}: \"${rule.titlePattern}\"")
                                }
                                if (rule.textMatchMode != NotificationTextMatchMode.IGNORE && rule.textPattern.isNotBlank()) {
                                    add("Text ${rule.textMatchMode.label.lowercase()}: \"${rule.textPattern}\"")
                                }
                                if (rule.flagFilter != NotificationFlagFilter.ANY) {
                                    add(rule.flagFilter.label)
                                }
                                if (rule.categoryFilter != NotificationCategoryFilter.ANY) {
                                    add(rule.categoryFilter.label)
                                }
                                if (rule.timeWindowEnabled) {
                                    add("${formatMinuteOfDay(rule.startMinuteOfDay)}–${formatMinuteOfDay(rule.endMinuteOfDay)}")
                                }
                            }
                        }
                        val actionChips = remember(rule) {
                            buildList {
                                if (rule.actionSkipHistory) add("Skip history")
                                if (rule.actionIncludeInCard) add("Show in card")
                                if (rule.actionPinToTop) add("Pin")
                                if (rule.actionHighlight) add("Highlight")
                                if (rule.actionAutoCopyOtp) add("Copy OTP")
                                if (rule.actionAutoTap && rule.autoTapActionQuery.isNotBlank()) add("Auto-tap")
                                if (rule.actionSnooze) add("Snooze ${NotificationWidgetConfig.formatSnoozeLabel(rule.snoozeDurationMinutes)}")
                                if (rule.actionAutoDismiss) add("Dismiss")
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                .clickable { onEditRule(rule) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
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
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (conditionParts.isEmpty()) "Matches all notifications" else conditionParts.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onToggleRule(rule.id, it) }
                                )
                            }
                            if (actionChips.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    actionChips.forEach { chip ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(palette.primaryContainer.copy(alpha = 0.72f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = chip,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.onPrimaryContainer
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
                                IconButton(
                                    onClick = { onEditRule(rule) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_edit),
                                        contentDescription = "Edit rule",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteRule(rule.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete),
                                        contentDescription = "Delete rule",
                                        tint = palette.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.done))
                }
            }
        }
    }
}

@Composable
fun NotificationRuleEditorSheetDialog(
    seed: RuleEditorSheetSeed,
    allApps: List<AppInfo>,
    activeNotifications: List<ActiveNotificationItem> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (NotificationRule) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val existing = seed.existingRule
    val fromNotif = seed.fromNotification
    val fromHist = seed.fromHistoryEntry

    val initialPkgs = remember(seed) {
        when {
            existing != null -> existing.effectivePackageNames.toSet()
            fromNotif != null && fromNotif.packageName.isNotBlank() -> setOf(fromNotif.packageName)
            fromHist != null && fromHist.packageName.isNotBlank() -> setOf(fromHist.packageName)
            else -> emptySet()
        }
    }
    val initialName = remember(seed) {
        when {
            existing != null -> existing.name
            fromNotif != null -> "${fromNotif.appName.ifBlank { fromNotif.packageName }} rule"
            fromHist != null -> "${fromHist.appName.ifBlank { fromHist.packageName }} rule"
            else -> ""
        }
    }
    val initialTitle = remember(seed) {
        when {
            existing != null -> existing.titlePattern
            fromNotif != null -> fromNotif.title.trim()
            fromHist != null -> fromHist.title.trim()
            else -> ""
        }
    }
    val initialTitleMode = remember(seed) {
        when {
            existing != null -> existing.titleMatchMode
            initialTitle.isNotBlank() -> NotificationTextMatchMode.CONTAINS
            else -> NotificationTextMatchMode.IGNORE
        }
    }
    val initialText = remember(seed) {
        when {
            existing != null -> existing.textPattern
            fromNotif != null -> fromNotif.text.trim()
            fromHist != null -> fromHist.text.trim()
            else -> ""
        }
    }
    val initialTextMode = remember(seed) {
        when {
            existing != null -> existing.textMatchMode
            initialTitle.isBlank() && initialText.isNotBlank() -> NotificationTextMatchMode.CONTAINS
            else -> NotificationTextMatchMode.IGNORE
        }
    }

    var name by remember(seed) { mutableStateOf(initialName) }
    var enabled by remember(seed) { mutableStateOf(existing?.enabled ?: true) }
    var selectedPackages by remember(seed) { mutableStateOf(initialPkgs) }
    var showAppPicker by remember { mutableStateOf(false) }
    var appSearch by remember { mutableStateOf("") }

    var titleMatchMode by remember(seed) { mutableStateOf(initialTitleMode) }
    var titlePattern by remember(seed) { mutableStateOf(initialTitle) }
    var textMatchMode by remember(seed) { mutableStateOf(initialTextMode) }
    var textPattern by remember(seed) { mutableStateOf(initialText) }
    var flagFilter by remember(seed) { mutableStateOf(existing?.flagFilter ?: NotificationFlagFilter.ANY) }
    var categoryFilter by remember(seed) {
        val initialCategory = when {
            existing != null -> existing.categoryFilter
            !fromNotif?.category.isNullOrBlank() -> NotificationCategoryFilter.fromNotificationCategory(fromNotif?.category)
            else -> NotificationCategoryFilter.ANY
        }
        mutableStateOf(initialCategory)
    }
    var timeWindowEnabled by remember(seed) { mutableStateOf(existing?.timeWindowEnabled ?: false) }
    var startMinute by remember(seed) { mutableIntStateOf(existing?.startMinuteOfDay ?: (9 * 60)) }
    var endMinute by remember(seed) { mutableIntStateOf(existing?.endMinuteOfDay ?: (18 * 60)) }

    var actionIncludeInCard by remember(seed) { mutableStateOf(existing?.actionIncludeInCard ?: false) }
    var actionPinToTop by remember(seed) { mutableStateOf(existing?.actionPinToTop ?: false) }
    var actionHighlight by remember(seed) { mutableStateOf(existing?.actionHighlight ?: false) }
    var highlightColorArgb by remember(seed) {
        mutableIntStateOf(existing?.highlightColorArgb ?: NotificationRuleDefaults.DEFAULT_HIGHLIGHT_COLOR_ARGB)
    }
    var actionAutoCopyOtp by remember(seed) { mutableStateOf(existing?.actionAutoCopyOtp ?: false) }
    var actionAutoTap by remember(seed) { mutableStateOf(existing?.actionAutoTap ?: false) }
    var autoTapQuery by remember(seed) { mutableStateOf(existing?.autoTapActionQuery ?: "") }
    var actionSnooze by remember(seed) { mutableStateOf(existing?.actionSnooze ?: false) }
    var snoozeMinutes by remember(seed) {
        mutableIntStateOf(existing?.snoozeDurationMinutes ?: NotificationRuleDefaults.DEFAULT_SNOOZE_MINUTES)
    }
    var actionAutoDismiss by remember(seed) { mutableStateOf(existing?.actionAutoDismiss ?: false) }
    var actionSkipHistory by remember(seed) { mutableStateOf(existing?.actionSkipHistory ?: false) }

    val uniqueApps = remember(allApps) {
        allApps.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
    val appLabelByPackage = remember(uniqueApps, fromNotif, fromHist, existing) {
        buildMap {
            uniqueApps.forEach { put(it.packageName, it.label) }
            if (existing != null) {
                existing.effectivePackageNames.zip(existing.effectiveAppLabels).forEach { (p, l) ->
                    putIfAbsent(p, l)
                }
            }
            if (fromNotif != null && fromNotif.packageName.isNotBlank()) {
                putIfAbsent(fromNotif.packageName, fromNotif.appName.ifBlank { fromNotif.packageName })
            }
            if (fromHist != null && fromHist.packageName.isNotBlank()) {
                putIfAbsent(fromHist.packageName, fromHist.appName.ifBlank { fromHist.packageName })
            }
        }
    }

    val draftRule = NotificationRule(
        id = existing?.id ?: UUID.randomUUID().toString(),
        name = name.trim().ifEmpty { "Notification Rule" },
        enabled = enabled,
        packageNames = selectedPackages.toList(),
        appLabels = selectedPackages.map { appLabelByPackage[it] ?: it },
        titleMatchMode = titleMatchMode,
        titlePattern = titlePattern.trim(),
        textMatchMode = textMatchMode,
        textPattern = textPattern.trim(),
        flagFilter = flagFilter,
        categoryFilter = categoryFilter,
        timeWindowEnabled = timeWindowEnabled,
        startMinuteOfDay = startMinute,
        endMinuteOfDay = endMinute,
        actionIncludeInCard = actionIncludeInCard,
        actionPinToTop = actionPinToTop,
        actionHighlight = actionHighlight,
        highlightColorArgb = highlightColorArgb,
        actionAutoCopyOtp = actionAutoCopyOtp,
        actionAutoTap = actionAutoTap,
        autoTapActionQuery = autoTapQuery.trim(),
        actionSnooze = actionSnooze,
        snoozeDurationMinutes = snoozeMinutes,
        actionAutoDismiss = actionAutoDismiss,
        actionSkipHistory = actionSkipHistory
    )

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.92f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (existing != null) "Edit Notification Rule" else "New Notification Rule",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Rule name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SettingToggleRow(
                    title = "Rule enabled",
                    subtitle = "Apply this rule automatically to matching notifications",
                    checked = enabled,
                    onCheckedChange = { enabled = it }
                )

                HorizontalDivider(color = palette.divider)
                Text(
                    text = "Match conditions",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )

                val selectedLabels = selectedPackages.map { appLabelByPackage[it] ?: it }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .clickable { showAppPicker = !showAppPicker }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Apps",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (selectedLabels.isEmpty()) "Any app" else selectedLabels.joinToString(", "),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (showAppPicker) "Hide" else "Choose",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary
                    )
                }

                if (showAppPicker) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    ) {
                        OutlinedTextField(
                            value = appSearch,
                            onValueChange = { appSearch = it },
                            placeholder = { Text("Filter apps…") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (selectedPackages.isNotEmpty()) {
                            TextButton(onClick = { selectedPackages = emptySet() }) {
                                Text("Clear selection (Any app)", color = palette.primary)
                            }
                        }
                        val filteredApps = remember(uniqueApps, appSearch) {
                            val q = appSearch.trim()
                            if (q.isEmpty()) uniqueApps
                            else uniqueApps.filter {
                                it.label.contains(q, ignoreCase = true) ||
                                    it.packageName.contains(q, ignoreCase = true)
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filteredApps.forEach { app ->
                                val checked = app.packageName in selectedPackages
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedPackages = if (checked) {
                                                selectedPackages - app.packageName
                                            } else {
                                                selectedPackages + app.packageName
                                            }
                                        }
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            selectedPackages = if (it) {
                                                selectedPackages + app.packageName
                                            } else {
                                                selectedPackages - app.packageName
                                            }
                                        }
                                    )
                                    if (app.icon != null) {
                                        Image(
                                            bitmap = app.icon,
                                            contentDescription = app.label,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                val titleRegexError = remember(titleMatchMode, titlePattern) {
                    if (titleMatchMode == NotificationTextMatchMode.REGEX && titlePattern.trim().isNotEmpty()) {
                        runCatching { Regex(titlePattern.trim(), RegexOption.IGNORE_CASE); null }
                            .getOrElse { it.message?.substringBefore('\n') ?: "Invalid regular expression" }
                    } else {
                        null
                    }
                }
                val textRegexError = remember(textMatchMode, textPattern) {
                    if (textMatchMode == NotificationTextMatchMode.REGEX && textPattern.trim().isNotEmpty()) {
                        runCatching { Regex(textPattern.trim(), RegexOption.IGNORE_CASE); null }
                            .getOrElse { it.message?.substringBefore('\n') ?: "Invalid regular expression" }
                    } else {
                        null
                    }
                }

                Text(
                    text = "Title filter",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                RuleEnumChipRow(
                    options = NotificationTextMatchMode.entries,
                    selected = titleMatchMode,
                    labelOf = { it.label },
                    onSelect = { titleMatchMode = it }
                )
                if (titleMatchMode != NotificationTextMatchMode.IGNORE) {
                    OutlinedTextField(
                        value = titlePattern,
                        onValueChange = { titlePattern = it },
                        label = { Text("Title ${titleMatchMode.label.lowercase()}") },
                        isError = titleRegexError != null,
                        supportingText = titleRegexError?.let { err ->
                            { Text(err, color = palette.danger, style = MaterialTheme.typography.labelSmall) }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "Message / body filter",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                RuleEnumChipRow(
                    options = NotificationTextMatchMode.entries,
                    selected = textMatchMode,
                    labelOf = { it.label },
                    onSelect = { textMatchMode = it }
                )
                if (textMatchMode != NotificationTextMatchMode.IGNORE) {
                    OutlinedTextField(
                        value = textPattern,
                        onValueChange = { textPattern = it },
                        label = { Text("Body ${textMatchMode.label.lowercase()}") },
                        isError = textRegexError != null,
                        supportingText = textRegexError?.let { err ->
                            { Text(err, color = palette.danger, style = MaterialTheme.typography.labelSmall) }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "Notification type",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                RuleEnumChipRow(
                    options = NotificationFlagFilter.entries,
                    selected = flagFilter,
                    labelOf = { it.label },
                    onSelect = { flagFilter = it }
                )

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                RuleEnumChipRow(
                    options = NotificationCategoryFilter.entries,
                    selected = categoryFilter,
                    labelOf = { it.label },
                    onSelect = { categoryFilter = it }
                )

                SettingToggleRow(
                    title = "Active time window",
                    subtitle = if (timeWindowEnabled) {
                        "${formatMinuteOfDay(startMinute)} – ${formatMinuteOfDay(endMinute)}"
                    } else {
                        "Apply at all hours"
                    },
                    checked = timeWindowEnabled,
                    onCheckedChange = { timeWindowEnabled = it }
                )
                if (timeWindowEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimeStepperChip(
                            label = "Start: ${formatMinuteOfDay(startMinute)}",
                            onMinus = { startMinute = (startMinute - 30 + 1440) % 1440 },
                            onPlus = { startMinute = (startMinute + 30) % 1440 },
                            modifier = Modifier.weight(1f)
                        )
                        TimeStepperChip(
                            label = "End: ${formatMinuteOfDay(endMinute)}",
                            onMinus = { endMinute = (endMinute - 30 + 1440) % 1440 },
                            onPlus = { endMinute = (endMinute + 30) % 1440 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = palette.divider)
                Text(
                    text = "Actions",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )

                SettingToggleRow(
                    title = "Skip notification history",
                    subtitle = "Do not save matching notifications into Notification History",
                    checked = actionSkipHistory,
                    onCheckedChange = { actionSkipHistory = it }
                )
                SettingToggleRow(
                    title = "Force show in card",
                    subtitle = "Show even if ongoing/non-clearable notifications are hidden",
                    checked = actionIncludeInCard,
                    onCheckedChange = { actionIncludeInCard = it }
                )
                SettingToggleRow(
                    title = "Pin to top",
                    subtitle = "Keep matching notifications pinned above others",
                    checked = actionPinToTop,
                    onCheckedChange = { actionPinToTop = it }
                )
                SettingToggleRow(
                    title = "Highlight card border",
                    subtitle = "Accent matching notifications with a custom color",
                    checked = actionHighlight,
                    onCheckedChange = { actionHighlight = it }
                )
                if (actionHighlight) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        RULE_HIGHLIGHT_SWATCHES.forEach { argb ->
                            val isSelected = highlightColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 28.dp else 24.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) palette.textPrimary else palette.borderSubtle,
                                        shape = CircleShape
                                    )
                                    .clickable { highlightColorArgb = argb }
                            )
                        }
                    }
                }
                SettingToggleRow(
                    title = "Auto-copy OTP",
                    subtitle = "Copy verification codes automatically to clipboard",
                    checked = actionAutoCopyOtp,
                    onCheckedChange = { actionAutoCopyOtp = it }
                )
                SettingToggleRow(
                    title = "Auto-tap action button",
                    subtitle = "Automatically trigger a matching notification button (e.g. Mark as read)",
                    checked = actionAutoTap,
                    onCheckedChange = { actionAutoTap = it }
                )
                if (actionAutoTap) {
                    OutlinedTextField(
                        value = autoTapQuery,
                        onValueChange = { autoTapQuery = it },
                        label = { Text("Button label contains") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val isDestructiveWithoutCondition = (actionAutoDismiss || actionSnooze) && !draftRule.hasAnyCondition
                SettingToggleRow(
                    title = "Auto-snooze",
                    subtitle = "Snooze matching notifications automatically",
                    checked = actionSnooze,
                    onCheckedChange = {
                        actionSnooze = it
                        if (it) actionAutoDismiss = false
                    }
                )
                if (actionSnooze) {
                    GridStepperRow(
                        title = "Snooze duration",
                        value = snoozeMinutes,
                        min = NotificationRuleDefaults.MIN_SNOOZE_MINUTES,
                        max = NotificationRuleDefaults.MAX_SNOOZE_MINUTES,
                        step = 5,
                        valueSuffix = "m",
                        onChange = { snoozeMinutes = it }
                    )
                }
                SettingToggleRow(
                    title = "Auto-dismiss",
                    subtitle = "Automatically clear matching notifications",
                    checked = actionAutoDismiss,
                    onCheckedChange = {
                        actionAutoDismiss = it
                        if (it) actionSnooze = false
                    }
                )
                if (isDestructiveWithoutCondition) {
                    Text(
                        text = "Add at least one match condition (Apps, Title, Message, Type, Category, or Time window) before enabling Auto-snooze or Auto-dismiss.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.danger
                    )
                } else if (!draftRule.hasAnyAction) {
                    Text(
                        text = "Select at least one action to save this rule.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }

                HorizontalDivider(color = palette.divider)

                var showTestResults by remember { mutableStateOf(false) }
                val matchedActiveNotifs = remember(draftRule, activeNotifications) {
                    if (activeNotifications.isEmpty()) emptyList()
                    else {
                        val probeRule = draftRule.copy(enabled = true)
                        val nowMs = System.currentTimeMillis()
                        activeNotifications.filter { notif ->
                            NotificationRuleEngine.matches(
                                rule = probeRule,
                                packageName = notif.packageName,
                                title = notif.title,
                                text = notif.text,
                                isOngoing = notif.isOngoing,
                                isMedia = notif.isMedia,
                                category = notif.category,
                                nowMillis = nowMs
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .clickable { showTestResults = !showTestResults }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Test against active notifications",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary
                            )
                            Text(
                                text = if (activeNotifications.isEmpty()) {
                                    "No active notifications right now"
                                } else {
                                    "${matchedActiveNotifs.size} of ${activeNotifications.size} active notification${if (activeNotifications.size == 1) "" else "s"} match"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (matchedActiveNotifs.isNotEmpty()) palette.textPrimary else palette.textMuted
                            )
                        }
                        Icon(
                            painter = painterResource(if (showTestResults) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                            contentDescription = if (showTestResults) "Hide test matches" else "Show test matches",
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (showTestResults) {
                        if (matchedActiveNotifs.isEmpty()) {
                            Text(
                                text = "None of the current notifications match these conditions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        } else {
                            matchedActiveNotifs.take(8).forEach { m ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.cardSurfaceElevated)
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = m.appName.ifBlank { m.packageName },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (m.title.isNotBlank()) {
                                        Text(
                                            text = m.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (m.text.isNotBlank()) {
                                        Text(
                                            text = m.text,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (matchedActiveNotifs.size > 8) {
                                Text(
                                    text = "+${matchedActiveNotifs.size - 8} more matches",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(modifier = Modifier.width(6.dp))
                val hasInvalidRegex = remember(titleMatchMode, titlePattern, textMatchMode, textPattern) {
                    val badTitle = titleMatchMode == NotificationTextMatchMode.REGEX &&
                        titlePattern.trim().isNotEmpty() &&
                        runCatching { Regex(titlePattern.trim(), RegexOption.IGNORE_CASE) }.isFailure
                    val badText = textMatchMode == NotificationTextMatchMode.REGEX &&
                        textPattern.trim().isNotEmpty() &&
                        runCatching { Regex(textPattern.trim(), RegexOption.IGNORE_CASE) }.isFailure
                    badTitle || badText
                }
                val canSaveRule = draftRule.hasAnyAction &&
                    !hasInvalidRegex &&
                    !((actionAutoDismiss || actionSnooze) && !draftRule.hasAnyCondition)
                TextButton(
                    enabled = canSaveRule,
                    onClick = { onSave(draftRule) }
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        fontWeight = FontWeight.SemiBold,
                        color = if (canSaveRule) palette.primary else palette.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> RuleEnumChipRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { option ->
            val isSel = option == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isSel) palette.primaryContainer else palette.cardSurfaceSubtle)
                    .border(
                        width = if (isSel) 1.5.dp else 1.dp,
                        color = if (isSel) palette.primary else palette.borderSubtle,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .clickable { onSelect(option) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = labelOf(option),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSel) palette.onPrimaryContainer else palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun TimeStepperChip(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "−",
            style = MaterialTheme.typography.labelLarge,
            color = palette.primary,
            modifier = Modifier
                .clickable(onClick = onMinus)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textPrimary
        )
        Text(
            text = "+",
            style = MaterialTheme.typography.labelLarge,
            color = palette.primary,
            modifier = Modifier
                .clickable(onClick = onPlus)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
