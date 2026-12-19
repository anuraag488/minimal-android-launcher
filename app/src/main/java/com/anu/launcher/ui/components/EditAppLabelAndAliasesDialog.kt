package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.theme.LocalLauncherPalette

@Composable
fun EditAppLabelAndAliasesDialog(
    app: AppInfo,
    iconShape: IconShapeOption,
    onDismiss: () -> Unit,
    onSave: (customLabel: String?, searchAliases: String?) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var labelText by remember(app.key) {
        mutableStateOf(if (app.hasCustomLabel) app.label else "")
    }
    var aliasesText by remember(app.key) {
        mutableStateOf(app.searchAliases)
    }
    val parsedAliases = remember(aliasesText) {
        AppSearchMatcher.parseAliases(aliasesText)
    }
    val hasAnyCustomization = labelText.isNotBlank() ||
        aliasesText.isNotBlank() ||
        app.hasCustomLabel ||
        app.hasCustomAliases

    fun saveAndClose() {
        onSave(
            labelText.trim().takeIf { it.isNotEmpty() },
            aliasesText.trim().takeIf { it.isNotEmpty() }
        )
    }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconImage(
                    app = app,
                    size = 44.dp,
                    iconShape = iconShape
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rename & Search Aliases",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${app.originalLabel} • ${app.packageName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = labelText,
                onValueChange = { labelText = it.take(48) },
                label = { Text("Display name") },
                placeholder = { Text(app.originalLabel) },
                supportingText = {
                    Text(
                        text = "Leave blank to use default name (${app.originalLabel})",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                trailingIcon = if (labelText.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { labelText = "" },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Clear custom name",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = aliasesText,
                onValueChange = { aliasesText = it.take(160) },
                label = { Text("Search aliases / keywords") },
                placeholder = { Text("e.g. bank, upi, pay") },
                supportingText = {
                    Text(
                        text = "Comma-separated keywords matched in App Drawer, pickers & T9 search",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                trailingIcon = if (aliasesText.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { aliasesText = "" },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Clear search aliases",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { saveAndClose() }),
                modifier = Modifier.fillMaxWidth()
            )

            if (parsedAliases.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    parsedAliases.forEach { alias ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.primaryContainer)
                                .border(0.75.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = alias,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = palette.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasAnyCustomization) {
                    TextButton(onClick = { onSave(null, null) }) {
                        Text(
                            text = "Reset",
                            color = palette.danger,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Cancel",
                            color = palette.textSecondary
                        )
                    }
                    TextButton(onClick = { saveAndClose() }) {
                        Text(
                            text = "Save",
                            color = palette.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
