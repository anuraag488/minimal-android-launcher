package com.anu.launcher.feature.drawer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.core.ui.R
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.rememberSurfaceCornerRadiusDp
import kotlin.math.roundToInt

private val QWERTY_ROW_1 = listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
private val QWERTY_ROW_2 = listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
private val QWERTY_ROW_3 = listOf("Z", "X", "C", "V", "B", "N", "M")

private val NUM_ROW_1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val NUM_ROW_2 = listOf("-", "/", ":", ";", "(", ")", "&", "@", ".")
private val NUM_ROW_3 = listOf("_", "+", "*", "#", "!", "?", ",")

private data class T9KeySpec(
    val digit: String,
    val letters: String
)

private val T9_ROWS = listOf(
    listOf(T9KeySpec("1", "1"), T9KeySpec("2", "ABC"), T9KeySpec("3", "DEF")),
    listOf(T9KeySpec("4", "GHI"), T9KeySpec("5", "JKL"), T9KeySpec("6", "MNO")),
    listOf(T9KeySpec("7", "PQRS"), T9KeySpec("8", "TUV"), T9KeySpec("9", "WXYZ"))
)

@Composable
internal fun DrawerBuiltInKeyboard(
    mode: DrawerKeyboardMode,
    hasQuery: Boolean,
    topResultLabel: String?,
    compact: Boolean = false,
    onAppend: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    onSwitchMode: (DrawerKeyboardMode) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    var symbolsMode by remember(mode) { mutableStateOf(false) }

    val cornerRadiusDp = rememberSurfaceCornerRadiusDp(LauncherSurfaceTarget.APP_DRAWER)
    val panelShape = remember(cornerRadiusDp) {
        RoundedCornerShape((cornerRadiusDp * 0.85f).roundToInt().coerceIn(0, 22).dp)
    }
    val charKeyShape = remember(cornerRadiusDp) {
        RoundedCornerShape((cornerRadiusDp * 0.45f).roundToInt().coerceIn(0, 9).dp)
    }
    val utilKeyShape = remember(cornerRadiusDp) {
        RoundedCornerShape((cornerRadiusDp * 0.5f).roundToInt().coerceIn(0, 10).dp)
    }
    val keyHeight = if (compact) 36.dp else 44.dp
    val t9KeyHeight = if (compact) 40.dp else 48.dp
    val rowGap = if (compact) 4.dp else 6.dp
    val keyGap = if (compact) 3.dp else 5.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(panelShape)
            .background(
                if (palette.isTransparentTheme) {
                    palette.cardSurfaceSubtle.copy(alpha = (palette.cardSurfaceSubtle.alpha + 0.14f).coerceAtMost(0.82f))
                } else {
                    palette.cardSurfaceSubtle
                }
            )
            .border(0.75.dp, palette.borderSubtle, panelShape)
            .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 5.dp else 7.dp),
        verticalArrangement = Arrangement.spacedBy(rowGap)
    ) {
        if (mode == DrawerKeyboardMode.T9) {
            T9_ROWS.forEachIndexed { rowIdx, rowKeys ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(keyGap)
                ) {
                    rowKeys.forEach { spec ->
                        T9DigitKey(
                            digit = spec.digit,
                            letters = spec.letters,
                            height = t9KeyHeight,
                            compact = compact,
                            shape = utilKeyShape,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAppend(spec.digit)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    when (rowIdx) {
                        0 -> KeyboardUtilityKey(
                            label = "⌫",
                            height = t9KeyHeight,
                            highlighted = false,
                            shape = utilKeyShape,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBackspace()
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onClear()
                            },
                            modifier = Modifier.weight(0.92f)
                        )
                        1 -> KeyboardUtilityKey(
                            label = "ABC",
                            height = t9KeyHeight,
                            highlighted = false,
                            shape = utilKeyShape,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwitchMode(DrawerKeyboardMode.QWERTY)
                            },
                            modifier = Modifier.weight(0.92f)
                        )
                        else -> KeyboardUtilityKey(
                            label = "Sys",
                            height = t9KeyHeight,
                            highlighted = false,
                            shape = utilKeyShape,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwitchMode(DrawerKeyboardMode.SYSTEM)
                            },
                            modifier = Modifier.weight(0.92f)
                        )
                    }
                }
            }

            // Bottom T9 row: Hide | 0 ␣ | Clear | Go
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(keyGap)
            ) {
                KeyboardIconKey(
                    iconRes = R.drawable.ic_arrow_down,
                    contentDescription = "Hide keyboard",
                    height = t9KeyHeight,
                    shape = utilKeyShape,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onHide()
                    },
                    modifier = Modifier.weight(1f)
                )
                T9DigitKey(
                    digit = "0",
                    letters = "␣",
                    height = t9KeyHeight,
                    compact = compact,
                    shape = utilKeyShape,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAppend("0")
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAppend(" ")
                    },
                    modifier = Modifier.weight(1f)
                )
                KeyboardUtilityKey(
                    label = if (hasQuery) "Clear" else "␣",
                    height = t9KeyHeight,
                    highlighted = false,
                    shape = utilKeyShape,
                    textColor = if (hasQuery) palette.danger else palette.textMuted,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (hasQuery) onClear() else onAppend(" ")
                    },
                    modifier = Modifier.weight(1f)
                )
                KeyboardUtilityKey(
                    label = if (hasQuery && topResultLabel != null) "Go" else "↵",
                    height = t9KeyHeight,
                    highlighted = hasQuery && topResultLabel != null,
                    shape = utilKeyShape,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (hasQuery) onSubmit() else onHide()
                    },
                    modifier = Modifier.weight(0.92f)
                )
            }
        } else {
            // QWERTY / 123 Layout
            val row1 = if (symbolsMode) NUM_ROW_1 else QWERTY_ROW_1
            val row2 = if (symbolsMode) NUM_ROW_2 else QWERTY_ROW_2
            val row3 = if (symbolsMode) NUM_ROW_3 else QWERTY_ROW_3

            // Row 1 (10 keys)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(keyGap)
            ) {
                row1.forEach { key ->
                    QwertyCharKey(
                        label = key,
                        height = keyHeight,
                        compact = compact,
                        shape = charKeyShape,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAppend(key.lowercase())
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Row 2 (9 keys, gently inset)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 10.dp else 14.dp),
                horizontalArrangement = Arrangement.spacedBy(keyGap)
            ) {
                row2.forEach { key ->
                    QwertyCharKey(
                        label = key,
                        height = keyHeight,
                        compact = compact,
                        shape = charKeyShape,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAppend(key.lowercase())
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Row 3: [T9] + 7 keys + [⌫]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(keyGap)
            ) {
                KeyboardUtilityKey(
                    label = "T9",
                    height = keyHeight,
                    highlighted = false,
                    shape = utilKeyShape,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSwitchMode(DrawerKeyboardMode.T9)
                    },
                    modifier = Modifier.weight(1.4f)
                )
                row3.forEach { key ->
                    QwertyCharKey(
                        label = key,
                        height = keyHeight,
                        compact = compact,
                        shape = charKeyShape,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAppend(key.lowercase())
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                KeyboardUtilityKey(
                    label = "⌫",
                    height = keyHeight,
                    highlighted = false,
                    shape = utilKeyShape,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBackspace()
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClear()
                    },
                    modifier = Modifier.weight(1.4f)
                )
            }

            // Row 4: [123/ABC] [Sys] [Space] [⌄] [Go]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(keyGap)
            ) {
                KeyboardUtilityKey(
                    label = if (symbolsMode) "ABC" else "123",
                    height = keyHeight,
                    highlighted = symbolsMode,
                    shape = utilKeyShape,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        symbolsMode = !symbolsMode
                    },
                    modifier = Modifier.weight(1.35f)
                )
                KeyboardUtilityKey(
                    label = "Sys",
                    height = keyHeight,
                    highlighted = false,
                    shape = utilKeyShape,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSwitchMode(DrawerKeyboardMode.SYSTEM)
                    },
                    modifier = Modifier.weight(1.2f)
                )
                QwertyCharKey(
                    label = "space",
                    height = keyHeight,
                    compact = true,
                    shape = charKeyShape,
                    mutedText = true,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAppend(" ")
                    },
                    modifier = Modifier.weight(3.1f)
                )
                KeyboardIconKey(
                    iconRes = R.drawable.ic_arrow_down,
                    contentDescription = "Hide keyboard",
                    height = keyHeight,
                    shape = utilKeyShape,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onHide()
                    },
                    modifier = Modifier.weight(1.05f)
                )
                KeyboardUtilityKey(
                    label = if (hasQuery && topResultLabel != null) "Go" else "↵",
                    height = keyHeight,
                    highlighted = hasQuery && topResultLabel != null,
                    shape = utilKeyShape,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (hasQuery) onSubmit() else onHide()
                    },
                    modifier = Modifier.weight(1.5f)
                )
            }
        }
    }
}

@Composable
private fun QwertyCharKey(
    label: String,
    height: Dp,
    compact: Boolean,
    shape: RoundedCornerShape,
    mutedText: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(palette.cardSurfaceElevated)
            .border(0.65.dp, palette.borderSubtle, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = if (mutedText) 11.sp else if (compact) 14.sp else 16.sp,
                fontWeight = if (mutedText) FontWeight.Normal else FontWeight.Medium
            ),
            color = if (mutedText) palette.textMuted else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun T9DigitKey(
    digit: String,
    letters: String,
    height: Dp,
    compact: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(palette.cardSurfaceElevated)
            .border(0.65.dp, palette.borderSubtle, shape)
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = digit,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = if (compact) 15.sp else 17.sp,
                    lineHeight = if (compact) 16.sp else 18.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (letters.isNotEmpty() && letters != digit) {
                Text(
                    text = letters,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (compact) 9.sp else 10.sp,
                        lineHeight = if (compact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp
                    ),
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeyboardUtilityKey(
    label: String,
    height: Dp,
    highlighted: Boolean,
    shape: RoundedCornerShape,
    textColor: Color? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val bg = if (highlighted) palette.primaryContainer else palette.cardSurfaceElevated.copy(alpha = 0.72f)
    val border = if (highlighted) palette.primary else palette.borderSubtle
    val fg = textColor ?: if (highlighted) palette.onPrimaryContainer else palette.textPrimary
    Box(
        modifier = modifier
            .heightIn(min = height)
            .clip(shape)
            .background(bg)
            .border(if (highlighted) 1.dp else 0.65.dp, border, shape)
            .then(
                if (label == "⌫") {
                    Modifier.semantics { contentDescription = "Backspace" }
                } else {
                    Modifier
                }
            )
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KeyboardIconKey(
    iconRes: Int,
    contentDescription: String,
    height: Dp,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(palette.cardSurfaceElevated.copy(alpha = 0.72f))
            .border(0.65.dp, palette.borderSubtle, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}
