package com.anu.launcher.feature.notifications
import com.anu.launcher.core.ui.CompactIconButton
import com.anu.launcher.core.ui.ConfirmableDangerIconButton
import com.anu.launcher.core.ui.ExpressiveOptionChip
import com.anu.launcher.core.ui.GridStepperRow
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.LauncherSwitch
import com.anu.launcher.core.ui.PickerSearchField
import com.anu.launcher.core.ui.PickerSheetHeader
import com.anu.launcher.core.ui.PickerStatusPlaceholder
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.core.ui.launcherCheckboxColors
import com.anu.launcher.core.ui.launcherOutlinedTextFieldColors
import com.anu.launcher.core.ui.rememberLauncherIconShape

import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.model.NotificationWidgetConfig

import com.anu.launcher.model.AppSearchMatcher
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.anu.launcher.core.ui.R
import com.anu.launcher.data.NotificationHistoryEntry
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.NotificationCategoryFilter
import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationRuleDefaults
import com.anu.launcher.model.NotificationTextMatchMode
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
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            NotificationSheetIconHeader(
                iconRes = R.drawable.ic_rule,
                title = "Notification Rules",
                subtitle = "${rules.count { it.enabled }} of ${rules.size} active",
                trailingActions = {
                    TextButton(onClick = onCreateRule) {
                        Text("+ New", color = palette.primary, fontWeight = FontWeight.SemiBold)
                    }
                },
                onDismiss = onDismiss
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            if (rules.isEmpty()) {
                PickerStatusPlaceholder(
                    message = "No notification rules yet",
                    height = 160.dp,
                    actionLabel = "Create your first rule",
                    onAction = onCreateRule
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rules, key = { it.id }, contentType = { "rule_row" }) { rule ->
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
                                if (rule.actionIncludeInNotificationsWidget) add("Show in card")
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
                                .clip(MaterialTheme.shapes.medium)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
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
                                LauncherSwitch(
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
                                                .clip(PillShape)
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
                                CompactIconButton(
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
                                ConfirmableDangerIconButton(
                                    contentDescription = "Delete rule",
                                    iconSize = 16.dp,
                                    buttonSize = 28.dp,
                                    onConfirm = { onDeleteRule(rule.id) }
                                )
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
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}

private fun validateRuleRegex(mode: NotificationTextMatchMode, pattern: String): String? {
    val trimmed = pattern.trim()
    if (mode != NotificationTextMatchMode.REGEX || trimmed.isEmpty()) return null
    return try {
        Regex(trimmed, RegexOption.IGNORE_CASE).let { null }
    } catch (t: Throwable) {
        t.message?.substringBefore('\n') ?: "Invalid regular expression"
    }
}

private fun initialRuleDraftFromSeed(seed: RuleEditorSheetSeed): NotificationRule {
    val existing = seed.existingRule
    if (existing != null) return existing
    val fromNotif = seed.fromNotification
    val fromHist = seed.fromHistoryEntry
    val pkg = fromNotif?.packageName?.takeIf { it.isNotBlank() }
        ?: fromHist?.packageName?.takeIf { it.isNotBlank() }
    val appLabel = fromNotif?.appName?.ifBlank { pkg.orEmpty() }
        ?: fromHist?.appName?.ifBlank { pkg.orEmpty() }
        ?: ""
    val title = (fromNotif?.title ?: fromHist?.title).orEmpty().trim()
    val text = (fromNotif?.text ?: fromHist?.text).orEmpty().trim()
    val category = if (!fromNotif?.category.isNullOrBlank()) {
        NotificationCategoryFilter.fromNotificationCategory(fromNotif.category)
    } else {
        NotificationCategoryFilter.ANY
    }
    return NotificationRule(
        id = UUID.randomUUID().toString(),
        name = if (appLabel.isNotBlank()) "$appLabel rule" else "",
        packageNames = listOfNotNull(pkg),
        appLabels = if (pkg != null) listOf(appLabel.ifBlank { pkg }) else emptyList(),
        titleMatchMode = if (title.isNotBlank()) NotificationTextMatchMode.CONTAINS else NotificationTextMatchMode.IGNORE,
        titlePattern = title,
        textMatchMode = if (title.isBlank() && text.isNotBlank()) NotificationTextMatchMode.CONTAINS else NotificationTextMatchMode.IGNORE,
        textPattern = text,
        categoryFilter = category
    )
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

    var draft by remember(seed) { mutableStateOf(initialRuleDraftFromSeed(seed)) }
    var showAppPicker by remember { mutableStateOf(false) }
    var appSearch by remember { mutableStateOf("") }

    val uniqueApps = remember(allApps) {
        allApps.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
    val appLabelByPackage = remember(uniqueApps, fromNotif, fromHist, existing) {
        buildMap {
            uniqueApps.forEach { put(it.packageName, it.label) }
            if (existing != null) {
                existing.effectivePackageNames.zip(existing.effectiveAppLabels).forEach { (p, l) -> putIfAbsent(p, l) }
            }
            if (fromNotif != null && fromNotif.packageName.isNotBlank()) {
                putIfAbsent(fromNotif.packageName, fromNotif.appName.ifBlank { fromNotif.packageName })
            }
            if (fromHist != null && fromHist.packageName.isNotBlank()) {
                putIfAbsent(fromHist.packageName, fromHist.appName.ifBlank { fromHist.packageName })
            }
        }
    }

    val selectedPackages = remember(draft.packageNames) { draft.effectivePackageNames.toSet() }
    val normalizedRule = remember(draft, appLabelByPackage) {
        val pkgs = draft.effectivePackageNames
        draft.copy(
            name = draft.name.trim().ifEmpty { "Notification Rule" },
            packageNames = pkgs,
            appLabels = pkgs.map { appLabelByPackage[it] ?: it },
            titlePattern = draft.titlePattern.trim(),
            textPattern = draft.textPattern.trim(),
            autoTapActionQuery = draft.autoTapActionQuery.trim()
        )
    }
    val titleRegexError = remember(draft.titleMatchMode, draft.titlePattern) {
        validateRuleRegex(draft.titleMatchMode, draft.titlePattern)
    }
    val textRegexError = remember(draft.textMatchMode, draft.textPattern) {
        validateRuleRegex(draft.textMatchMode, draft.textPattern)
    }
    val updateDraft: (NotificationRule.() -> NotificationRule) -> Unit = { transform ->
        draft = draft.transform()
    }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            PickerSheetHeader(
                title = if (existing != null) "Edit Notification Rule" else "New Notification Rule",
                onClose = onDismiss
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { updateDraft { copy(name = it) } },
                    label = { Text("Rule name") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = launcherOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                SettingToggleRow(
                    title = "Rule enabled",
                    subtitle = "Apply this rule automatically to matching notifications",
                    checked = draft.enabled,
                    onCheckedChange = { updateDraft { copy(enabled = it) } }
                )

                HorizontalDivider(color = palette.divider)
                Text(
                    text = "Match conditions",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )

                RuleTargetAppsSection(
                    uniqueApps = uniqueApps,
                    appLabelByPackage = appLabelByPackage,
                    selectedPackages = selectedPackages,
                    showAppPicker = showAppPicker,
                    appSearch = appSearch,
                    onToggleAppPicker = { showAppPicker = !showAppPicker },
                    onAppSearchChange = { appSearch = it },
                    onSelectedPackagesChange = { next ->
                        val ordered = next.toList()
                        updateDraft {
                            copy(
                                packageNames = ordered,
                                appLabels = ordered.map { appLabelByPackage[it] ?: it }
                            )
                        }
                    }
                )

                RuleMatchConditionsSection(
                    draft = draft,
                    titleRegexError = titleRegexError,
                    textRegexError = textRegexError,
                    onUpdate = updateDraft
                )

                HorizontalDivider(color = palette.divider)
                RuleActionsSection(
                    draft = draft,
                    normalizedRule = normalizedRule,
                    onUpdate = updateDraft
                )

                HorizontalDivider(color = palette.divider)
                RuleLiveTestSection(
                    draftRule = normalizedRule,
                    activeNotifications = activeNotifications
                )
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
                    Text(stringResource(R.string.cancel), color = palette.textSecondary)
                }
                Spacer(modifier = Modifier.width(6.dp))
                val hasInvalidRegex = titleRegexError != null || textRegexError != null
                val canSaveRule = normalizedRule.hasAnyAction &&
                    !hasInvalidRegex &&
                    !(draft.actionAutoTap && draft.autoTapActionQuery.isBlank()) &&
                    !((draft.actionAutoDismiss || draft.actionSnooze) && !normalizedRule.hasAnyCondition)
                TextButton(
                    enabled = canSaveRule,
                    onClick = { onSave(normalizedRule) }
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
private fun RuleTargetAppsSection(
    uniqueApps: List<AppInfo>,
    appLabelByPackage: Map<String, String>,
    selectedPackages: Set<String>,
    showAppPicker: Boolean,
    appSearch: String,
    onToggleAppPicker: () -> Unit,
    onAppSearchChange: (String) -> Unit,
    onSelectedPackagesChange: (Set<String>) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val selectedLabels = selectedPackages.map { appLabelByPackage[it] ?: it }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .clickable(onClick = onToggleAppPicker)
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

    if (!showAppPicker) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .padding(8.dp)
    ) {
        PickerSearchField(
            query = appSearch,
            onQueryChange = onAppSearchChange,
            placeholder = "Filter apps…"
        )
        if (selectedPackages.isNotEmpty()) {
            TextButton(onClick = { onSelectedPackagesChange(emptySet()) }) {
                Text("Clear selection (Any app)", color = palette.primary)
            }
        }
        val filteredApps = remember(uniqueApps, appSearch, selectedPackages) {
            val q = appSearch.trim()
            if (q.isEmpty()) {
                if (selectedPackages.isEmpty()) uniqueApps
                else uniqueApps.sortedWith(
                    compareByDescending<AppInfo> { it.packageName in selectedPackages }
                        .thenBy { it.label.lowercase() }
                )
            } else {
                uniqueApps.mapNotNull { app ->
                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                    if (rank >= 0) app to rank else null
                }.sortedWith(
                    compareBy<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.label.lowercase() }
                ).map { it.first }
            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 180.dp)
        ) {
            items(filteredApps, key = { it.packageName }, contentType = { "rule_app_row" }) { app ->
                val checked = app.packageName in selectedPackages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectedPackagesChange(
                                if (checked) selectedPackages - app.packageName else selectedPackages + app.packageName
                            )
                        }
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        colors = launcherCheckboxColors(),
                        checked = checked,
                        onCheckedChange = { isNowChecked ->
                            onSelectedPackagesChange(
                                if (isNowChecked) selectedPackages + app.packageName else selectedPackages - app.packageName
                            )
                        }
                    )
                    val appIcon = app.icon
                    if (appIcon != null) {
                        Image(
                            bitmap = appIcon,
                            contentDescription = app.label,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(rememberLauncherIconShape())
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

@Composable
private fun RuleTextFilterBlock(
    heading: String,
    fieldPrefix: String,
    mode: NotificationTextMatchMode,
    pattern: String,
    regexError: String?,
    onModeChange: (NotificationTextMatchMode) -> Unit,
    onPatternChange: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Text(
        text = heading,
        style = MaterialTheme.typography.labelMedium,
        color = palette.textSecondary
    )
    RuleEnumChipRow(
        options = NotificationTextMatchMode.entries,
        selected = mode,
        labelOf = { it.label },
        onSelect = onModeChange
    )
    if (mode != NotificationTextMatchMode.IGNORE) {
        OutlinedTextField(
            value = pattern,
            onValueChange = onPatternChange,
            label = { Text("$fieldPrefix ${mode.label.lowercase()}") },
            isError = regexError != null,
            supportingText = regexError?.let { err ->
                { Text(err, color = palette.danger, style = MaterialTheme.typography.labelSmall) }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = launcherOutlinedTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RuleMatchConditionsSection(
    draft: NotificationRule,
    titleRegexError: String?,
    textRegexError: String?,
    onUpdate: (NotificationRule.() -> NotificationRule) -> Unit
) {
    val palette = LocalLauncherPalette.current

    RuleTextFilterBlock(
        heading = "Title filter",
        fieldPrefix = "Title",
        mode = draft.titleMatchMode,
        pattern = draft.titlePattern,
        regexError = titleRegexError,
        onModeChange = { onUpdate { copy(titleMatchMode = it) } },
        onPatternChange = { onUpdate { copy(titlePattern = it) } }
    )
    RuleTextFilterBlock(
        heading = "Message / body filter",
        fieldPrefix = "Body",
        mode = draft.textMatchMode,
        pattern = draft.textPattern,
        regexError = textRegexError,
        onModeChange = { onUpdate { copy(textMatchMode = it) } },
        onPatternChange = { onUpdate { copy(textPattern = it) } }
    )

    Text(text = "Notification type", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    RuleEnumChipRow(
        options = NotificationFlagFilter.entries,
        selected = draft.flagFilter,
        labelOf = { it.label },
        onSelect = { onUpdate { copy(flagFilter = it) } }
    )

    Text(text = "Category", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    RuleEnumChipRow(
        options = NotificationCategoryFilter.entries,
        selected = draft.categoryFilter,
        labelOf = { it.label },
        onSelect = { onUpdate { copy(categoryFilter = it) } }
    )

    SettingToggleRow(
        title = "Active time window",
        subtitle = if (draft.timeWindowEnabled) {
            "${formatMinuteOfDay(draft.startMinuteOfDay)} – ${formatMinuteOfDay(draft.endMinuteOfDay)}"
        } else {
            "Apply at all hours"
        },
        checked = draft.timeWindowEnabled,
        onCheckedChange = { onUpdate { copy(timeWindowEnabled = it) } }
    )
    if (draft.timeWindowEnabled) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimeStepperChip(
                label = "Start: ${formatMinuteOfDay(draft.startMinuteOfDay)}",
                onMinus = { onUpdate { copy(startMinuteOfDay = (startMinuteOfDay - 30 + 1440) % 1440) } },
                onPlus = { onUpdate { copy(startMinuteOfDay = (startMinuteOfDay + 30) % 1440) } },
                modifier = Modifier.weight(1f)
            )
            TimeStepperChip(
                label = "End: ${formatMinuteOfDay(draft.endMinuteOfDay)}",
                onMinus = { onUpdate { copy(endMinuteOfDay = (endMinuteOfDay - 30 + 1440) % 1440) } },
                onPlus = { onUpdate { copy(endMinuteOfDay = (endMinuteOfDay + 30) % 1440) } },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RuleActionsSection(
    draft: NotificationRule,
    normalizedRule: NotificationRule,
    onUpdate: (NotificationRule.() -> NotificationRule) -> Unit
) {
    val palette = LocalLauncherPalette.current

    Text(
        text = "Actions",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = palette.primary
    )

    SettingToggleRow(
        title = "Skip notification history",
        subtitle = "Do not save matching notifications into Notification History",
        checked = draft.actionSkipHistory,
        onCheckedChange = { onUpdate { copy(actionSkipHistory = it) } }
    )
    SettingToggleRow(
        title = "Force show in card",
        subtitle = "Show even if ongoing/non-clearable notifications are hidden",
        checked = draft.actionIncludeInNotificationsWidget,
        onCheckedChange = { onUpdate { copy(actionIncludeInNotificationsWidget = it) } }
    )
    SettingToggleRow(
        title = "Pin to top",
        subtitle = "Keep matching notifications pinned above others",
        checked = draft.actionPinToTop,
        onCheckedChange = { onUpdate { copy(actionPinToTop = it) } }
    )
    SettingToggleRow(
        title = "Highlight card border",
        subtitle = "Accent matching notifications with a custom color",
        checked = draft.actionHighlight,
        onCheckedChange = { onUpdate { copy(actionHighlight = it) } }
    )
    if (draft.actionHighlight) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            RULE_HIGHLIGHT_SWATCHES.forEach { argb ->
                val isSelected = draft.highlightColorArgb == argb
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
                        .clickable { onUpdate { copy(highlightColorArgb = argb) } }
                )
            }
        }
    }
    SettingToggleRow(
        title = "Auto-copy OTP",
        subtitle = "Copy verification codes automatically to clipboard",
        checked = draft.actionAutoCopyOtp,
        onCheckedChange = { onUpdate { copy(actionAutoCopyOtp = it) } }
    )
    SettingToggleRow(
        title = "Auto-tap action button",
        subtitle = "Automatically trigger a matching notification button (e.g. Mark as read)",
        checked = draft.actionAutoTap,
        onCheckedChange = { onUpdate { copy(actionAutoTap = it) } }
    )
    if (draft.actionAutoTap) {
        OutlinedTextField(
            value = draft.autoTapActionQuery,
            onValueChange = { onUpdate { copy(autoTapActionQuery = it) } },
            label = { Text("Button label contains") },
            isError = draft.autoTapActionQuery.isBlank(),
            supportingText = if (draft.autoTapActionQuery.isBlank()) {
                {
                    Text(
                        text = "Enter part of the notification button label to match",
                        color = palette.danger,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            } else {
                null
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = launcherOutlinedTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
    val isDestructiveWithoutCondition = (draft.actionAutoDismiss || draft.actionSnooze) && !normalizedRule.hasAnyCondition
    SettingToggleRow(
        title = "Auto-snooze",
        subtitle = "Snooze matching notifications automatically",
        checked = draft.actionSnooze,
        onCheckedChange = { on ->
            onUpdate { copy(actionSnooze = on, actionAutoDismiss = if (on) false else actionAutoDismiss) }
        }
    )
    if (draft.actionSnooze) {
        GridStepperRow(
            title = "Snooze duration",
            value = draft.snoozeDurationMinutes,
            min = NotificationRuleDefaults.MIN_SNOOZE_MINUTES,
            max = NotificationRuleDefaults.MAX_SNOOZE_MINUTES,
            step = 5,
            valueSuffix = "m",
            onChange = { onUpdate { copy(snoozeDurationMinutes = it) } }
        )
    }
    SettingToggleRow(
        title = "Auto-dismiss",
        subtitle = "Automatically clear matching notifications",
        checked = draft.actionAutoDismiss,
        onCheckedChange = { on ->
            onUpdate { copy(actionAutoDismiss = on, actionSnooze = if (on) false else actionSnooze) }
        }
    )
    if (isDestructiveWithoutCondition) {
        Text(
            text = "Add at least one match condition (Apps, Title, Message, Type, Category, or Time window) before enabling Auto-snooze or Auto-dismiss.",
            style = MaterialTheme.typography.labelSmall,
            color = palette.danger
        )
    } else if (!normalizedRule.hasAnyAction) {
        Text(
            text = "Select at least one action to save this rule.",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
    }
}

@Composable
private fun RuleLiveTestSection(
    draftRule: NotificationRule,
    activeNotifications: List<ActiveNotificationItem>
) {
    val palette = LocalLauncherPalette.current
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
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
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
                    key(m.key) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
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

@Composable
private fun <T> RuleEnumChipRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { option ->
            ExpressiveOptionChip(
                label = labelOf(option),
                selected = option == selected,
                onClick = { onSelect(option) },
                horizontalPadding = 10.dp,
                verticalPadding = 5.dp,
                compactText = true
            )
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
            .clip(MaterialTheme.shapes.small)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.small)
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
