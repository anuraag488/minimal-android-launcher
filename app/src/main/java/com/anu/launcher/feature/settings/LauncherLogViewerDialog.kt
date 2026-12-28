package com.anu.launcher.feature.settings
import com.anu.launcher.core.ui.ConfirmableDangerIconButton
import com.anu.launcher.core.ui.ExpressiveOptionChip
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.launcherOutlinedTextFieldColors
import com.anu.launcher.core.ui.rememberLauncherIconShape

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.core.LauncherLogEntry
import com.anu.launcher.core.LauncherLogLevel
import com.anu.launcher.data.DebugLogExporter
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LauncherLogViewerDialog(
    verboseLoggingEnabled: Boolean,
    onExportDebugLogs: () -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var refreshNonce by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var entries by remember { mutableStateOf<List<LauncherLogEntry>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableStateOf<LauncherLogLevel?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    val expandedIds = remember { mutableStateMapOf<Int, Boolean>() }

    LaunchedEffect(refreshNonce) {
        isLoading = true
        val appCtx = context.applicationContext
        entries = withContext(Dispatchers.IO) {
            LauncherLogger.readStructuredEntries(appCtx, includeCrashLog = true)
        }
        isLoading = false
    }

    val countsByLevel = remember(entries) {
        entries.groupingBy { it.level }.eachCount()
    }
    val topTags = remember(entries) {
        entries
            .groupingBy { it.tag }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase() })
            .take(12)
            .map { it.key to it.value }
    }
    val filteredEntries = remember(entries, searchQuery, selectedLevel, selectedTag) {
        val q = searchQuery.trim()
        entries.filter { entry ->
            val levelOk = selectedLevel == null || entry.level == selectedLevel
            val tagOk = selectedTag == null || entry.tag == selectedTag
            val queryOk = q.isEmpty() ||
                entry.message.contains(q, ignoreCase = true) ||
                entry.tag.contains(q, ignoreCase = true) ||
                entry.details.contains(q, ignoreCase = true) ||
                entry.timestamp.contains(q, ignoreCase = true)
            levelOk && tagOk && queryOk
        }
    }

    fun copyTextToClipboard(label: String, text: String, toastMessage: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            onShowToast(toastMessage)
        }
    }

    fun formatEntryForCopy(entry: LauncherLogEntry): String = buildString {
        append(entry.timestamp)
        if (entry.pid.isNotBlank()) {
            append(" | PID ")
            append(entry.pid)
        }
        append(" | ")
        append(entry.level.code)
        append('/')
        append(entry.tag)
        append(": ")
        append(entry.message)
        if (entry.details.isNotBlank()) {
            appendLine()
            append(entry.details)
        }
    }

    val errorAndCrashCount = (countsByLevel[LauncherLogLevel.ERROR] ?: 0) +
        (countsByLevel[LauncherLogLevel.CRASH] ?: 0)
    val warnCount = countsByLevel[LauncherLogLevel.WARN] ?: 0
    val headerSubtitle = buildString {
        if (isLoading) {
            append("Loading logs…")
        } else if (entries.isEmpty()) {
            append(if (verboseLoggingEnabled) "No logs recorded yet (verbose on)" else "No logs recorded yet (errors & warnings only)")
        } else {
            append("${filteredEntries.size}/${entries.size} entries")
            if (errorAndCrashCount > 0) append(" • $errorAndCrashCount err")
            if (warnCount > 0) append(" • $warnCount warn")
            append(if (verboseLoggingEnabled) " • Verbose on" else " • Errors only")
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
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
                            .clip(rememberLauncherIconShape())
                            .background(if (errorAndCrashCount > 0) palette.warningContainer else palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_info),
                            contentDescription = null,
                            tint = if (errorAndCrashCount > 0) palette.onWarningContainer else palette.onPrimaryContainer,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Log Viewer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { refreshNonce++ },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = "Refresh logs",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (entries.isNotEmpty()) {
                        ConfirmableDangerIconButton(
                            contentDescription = "Clear all logs",
                            iconSize = 17.dp,
                            buttonSize = 32.dp,
                            onConfirm = {
                                coroutineScope.launch {
                                    val appCtx = context.applicationContext
                                    val (crashCleared, logsCleared) = withContext(Dispatchers.IO) {
                                        DebugLogExporter.clearSavedCrashAndErrorLogs(appCtx)
                                    }
                                    expandedIds.clear()
                                    selectedLevel = null
                                    selectedTag = null
                                    entries = emptyList()
                                    refreshNonce++
                                    val msg = when {
                                        crashCleared && logsCleared -> "Saved crash & launcher logs cleared"
                                        crashCleared -> "Saved crash log cleared"
                                        logsCleared -> "Saved launcher logs cleared"
                                        else -> "No saved logs to clear"
                                    }
                                    onShowToast(msg)
                                }
                            }
                        )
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
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search message, tag, or stack trace…") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = launcherOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Clear search",
                                tint = palette.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    null
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExpressiveOptionChip(
                    label = "All (${entries.size})",
                    selected = selectedLevel == null,
                    onClick = { selectedLevel = null },
                    horizontalPadding = 10.dp,
                    verticalPadding = 5.dp,
                    compactText = true
                )
                val levelOrder = listOf(
                    LauncherLogLevel.CRASH,
                    LauncherLogLevel.ERROR,
                    LauncherLogLevel.WARN,
                    LauncherLogLevel.INFO,
                    LauncherLogLevel.DEBUG
                )
                levelOrder.forEach { lvl ->
                    val count = countsByLevel[lvl] ?: 0
                    if (count > 0 || (lvl != LauncherLogLevel.CRASH && selectedLevel == lvl)) {
                        ExpressiveOptionChip(
                            label = "${lvl.label} ($count)",
                            selected = selectedLevel == lvl,
                            onClick = { selectedLevel = if (selectedLevel == lvl) null else lvl },
                            horizontalPadding = 10.dp,
                            verticalPadding = 5.dp,
                            compactText = true
                        )
                    }
                }
            }

            if (topTags.size > 1) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExpressiveOptionChip(
                        label = "All tags",
                        selected = selectedTag == null,
                        onClick = { selectedTag = null },
                        horizontalPadding = 9.dp,
                        verticalPadding = 4.dp,
                        compactText = true
                    )
                    topTags.forEach { (tag, count) ->
                        ExpressiveOptionChip(
                            label = "$tag ($count)",
                            selected = selectedTag == tag,
                            onClick = { selectedTag = if (selectedTag == tag) null else tag },
                            horizontalPadding = 9.dp,
                            verticalPadding = 4.dp,
                            compactText = true
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Loading saved logs…",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            } else if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (entries.isEmpty()) {
                                "No saved logs yet"
                            } else {
                                "No logs match the current filter"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted
                        )
                        if (entries.isEmpty() && !verboseLoggingEnabled) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Enable verbose debug logging in System settings to capture Debug & Info events across restarts.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textHint
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredEntries, key = { it.id }, contentType = { "log_entry" }) { entry ->
                        val isExpanded = expandedIds[entry.id] == true
                        val hasDetails = entry.details.isNotBlank()
                        val badgeBg = when (entry.level) {
                            LauncherLogLevel.CRASH, LauncherLogLevel.ERROR -> palette.errorContainer
                            LauncherLogLevel.WARN -> palette.warningContainer
                            LauncherLogLevel.INFO -> palette.primaryContainer
                            LauncherLogLevel.DEBUG -> palette.cardSurfaceElevated
                        }
                        val badgeFg = when (entry.level) {
                            LauncherLogLevel.CRASH, LauncherLogLevel.ERROR -> palette.onErrorContainer
                            LauncherLogLevel.WARN -> palette.onWarningContainer
                            LauncherLogLevel.INFO -> palette.onPrimaryContainer
                            LauncherLogLevel.DEBUG -> palette.textMuted
                        }
                        val rowBorder = when (entry.level) {
                            LauncherLogLevel.CRASH, LauncherLogLevel.ERROR -> palette.danger.copy(alpha = 0.45f)
                            LauncherLogLevel.WARN -> palette.warning.copy(alpha = 0.45f)
                            else -> palette.borderSubtle
                        }
                        val compactTime = remember(entry.timestamp) {
                            val parts = entry.timestamp.split(' ')
                            if (parts.size >= 2) "${parts[0].takeLast(5)} ${parts[1]}" else entry.timestamp
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, rowBorder, MaterialTheme.shapes.medium)
                                .clickable {
                                    if (hasDetails) {
                                        expandedIds[entry.id] = !isExpanded
                                    } else {
                                        copyTextToClipboard("Launcher Log", formatEntryForCopy(entry), "Copied log entry")
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .background(badgeBg)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = entry.level.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeFg
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = entry.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = compactTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textHint,
                                    maxLines = 1
                                )
                                IconButton(
                                    onClick = {
                                        copyTextToClipboard("Launcher Log", formatEntryForCopy(entry), "Copied log entry")
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_copy),
                                        contentDescription = "Copy entry",
                                        tint = palette.textMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary
                            )
                            if (hasDetails) {
                                Spacer(modifier = Modifier.height(4.dp))
                                if (isExpanded) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.small)
                                            .background(palette.cardSurfaceElevated)
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = entry.details,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = palette.textSecondary
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Tap to expand stack trace / details",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (filteredEntries.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                val combined = filteredEntries.joinToString("\n") { formatEntryForCopy(it) }
                                copyTextToClipboard(
                                    "Launcher Logs",
                                    combined,
                                    "Copied ${filteredEntries.size} log entr${if (filteredEntries.size == 1) "y" else "ies"}"
                                )
                            }
                        ) {
                            Text("Copy", color = palette.primary)
                        }
                    }
                    TextButton(
                        onClick = {
                            onDismiss()
                            onExportDebugLogs()
                        }
                    ) {
                        Text("Export", color = palette.textSecondary)
                    }
                }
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
