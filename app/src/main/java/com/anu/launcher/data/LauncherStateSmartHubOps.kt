package com.anu.launcher.data

import com.anu.launcher.model.SmartFolders

import com.anu.launcher.model.DrawerPinnedItemKeys

import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.SmartHubCanvasConfig
import com.anu.launcher.model.SmartHubCanvasIconItem
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.model.SmartHubWidgetSlot
import java.util.UUID
import kotlin.math.roundToInt
import com.anu.launcher.model.SmartHubContainerSource
import com.anu.launcher.model.SmartHubItemContainer

private fun SmartHubWidget.withSyncedDynamicRows(): SmartHubWidget {
    if (!dynamicCanvasHeight) return this
    val syncedRows = ((occupiedSubRows + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
        .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
    return if (gridRows == syncedRows) this else copy(gridRows = syncedRows)
}

private fun findFirstFreeCanvasRect(
    occupied: List<GridRect>,
    subCols: Int,
    subRows: Int,
    colSpan: Int,
    rowSpan: Int,
    step: Int = SmartHubCanvasConfig.SUBGRID_SCALE
): GridRect? {
    if (colSpan > subCols || rowSpan > subRows) return null
    val safeStep = step.coerceAtLeast(1)
    var r = 0
    while (r <= subRows - rowSpan) {
        var c = 0
        while (c <= subCols - colSpan) {
            val cand = GridRect(c, r, colSpan, rowSpan)
            if (occupied.none { it.overlaps(cand) }) return cand
            c += safeStep
        }
        r += safeStep
    }
    if (safeStep > 1) {
        for (rf in 0..(subRows - rowSpan)) {
            for (cf in 0..(subCols - colSpan)) {
                val cand = GridRect(cf, rf, colSpan, rowSpan)
                if (occupied.none { it.overlaps(cand) }) return cand
            }
        }
    }
    return null
}

/**
 * Adds a manual item token (`app:...`, `shortcut:...`, `contact:...`, `folder:...`) to a specific
 * Smart Hub card. Prefers an enabled Manual container visible on that card, falls back to an
 * enabled Canvas visible on that card, or creates & attaches a new "Quick Items" Manual container.
 */
/**
 * Copies [token] (`app:...`, `shortcut:...`, `contact:...`, `folder:...`) directly into a
 * specific Smart Hub container (Manual picks, Pinned, or single-folder Folder Contents) without
 * removing it from its origin.
 */
fun LauncherStateHolder.addTokenToSmartHubContainer(
    containerId: String,
    token: String
): Pair<Boolean, String> {
    if (token.isBlank()) return false to "Container"
    val currentState = state
    val container = currentState.smartHubContainers.firstOrNull { it.id == containerId }
        ?: return false to "Container"

    if (SmartHubContainerSource.MANUAL in container.sources) {
        if (token in container.manualItemTokens) {
            return false to container.title
        }
        update { cur ->
            cur.copy(
                smartHubContainers = cur.smartHubContainers.map { c ->
                    if (c.id == container.id) {
                        c.copy(manualItemTokens = (c.manualItemTokens + token).distinct())
                    } else {
                        c
                    }
                }
            )
        }
        return true to container.title
    }

    if (SmartHubContainerSource.PINNED in container.sources) {
        val pinToken: String? = when {
            token.startsWith("app:") -> DrawerPinnedItemKeys.forApp(token.removePrefix("app:"))
            token.startsWith("shortcut:") -> {
                val sid = token.removePrefix("shortcut:")
                if (sid in currentState.pinnedShortcuts) DrawerPinnedItemKeys.forShortcut(sid) else null
            }
            token.startsWith("contact:") -> {
                val lk = token.removePrefix("contact:")
                if (lk in currentState.cachedContacts) DrawerPinnedItemKeys.forContact(lk) else null
            }
            else -> null
        }
        if (pinToken == null) return false to container.title
        if (pinToken in currentState.pinnedDrawerItemOrder) {
            return false to container.title
        }
        update { cur ->
            val nextOrder = if (pinToken in cur.pinnedDrawerItemOrder) {
                cur.pinnedDrawerItemOrder
            } else {
                cur.pinnedDrawerItemOrder + pinToken
            }
            cur.copy(pinnedDrawerItemOrder = nextOrder)
        }
        return true to container.title
    }

    if (SmartHubContainerSource.FOLDER_CONTENTS in container.sources && container.sourceFolderIds.size == 1) {
        val targetFolderId = container.sourceFolderIds.first()
        if (!SmartFolders.isSmartFolder(targetFolderId) && targetFolderId in currentState.folders) {
            val targetFolder = currentState.folders[targetFolderId]!!
            val targetName = targetFolder.name
            return when {
                token.startsWith("app:") -> {
                    val ak = token.removePrefix("app:")
                    if (ak in targetFolder.appKeys) false to targetName
                    else {
                        addAppToFolder(targetFolderId, ak)
                        true to targetName
                    }
                }
                token.startsWith("shortcut:") -> {
                    val sid = token.removePrefix("shortcut:")
                    val sc = currentState.pinnedShortcuts[sid] ?: return false to targetName
                    if (sid in targetFolder.shortcutIds) false to targetName
                    else {
                        addPinnedShortcutToFolder(sc, targetFolderId)
                        true to targetName
                    }
                }
                token.startsWith("contact:") -> {
                    val lk = token.removePrefix("contact:")
                    val c = currentState.cachedContacts[lk] ?: return false to targetName
                    if (lk in targetFolder.contactLookupKeys) false to targetName
                    else {
                        addContactToFolder(c, targetFolderId)
                        true to targetName
                    }
                }
                token.startsWith("folder:") -> {
                    val fid = token.removePrefix("folder:")
                    if (fid == targetFolderId || SmartFolders.isSmartFolder(fid) || fid in targetFolder.childFolderIds) {
                        false to targetName
                    } else {
                        val added = addExistingFolderToFolder(
                            parentFolderId = targetFolderId,
                            childFolderId = fid,
                            sourceParentFolderId = null,
                            removeFromDrawer = false
                        )
                        added to targetName
                    }
                }
                else -> false to targetName
            }
        }
    }

    return false to container.title
}

fun LauncherStateHolder.addTokenToSmartHubCard(
    cardId: String,
    token: String
): Pair<Boolean, String> {
    if (token.isBlank()) return false to "Smart Hub"
    val currentState = state
    val card = currentState.pages
        .asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.SmartHub>()
        .firstOrNull { it.id == cardId }
        ?: return false to "Smart Hub"

    val visibleContainers = (if (card.enabledContainerIdsOverride != null) {
        val allowed = card.enabledContainerIdsOverride.toSet()
        currentState.smartHubContainers.filter { it.id in allowed }
    } else {
        currentState.smartHubContainers.filter { it.enabled }
    }).filterNot { SmartHubSectionKeys.forContainer(it.id) in card.disabledSectionTokens }

    val manualContainer = visibleContainers.firstOrNull { SmartHubContainerSource.MANUAL in it.sources }
    if (manualContainer != null) {
        if (token in manualContainer.manualItemTokens) {
            return false to manualContainer.title
        }
        update { cur ->
            cur.copy(
                smartHubContainers = cur.smartHubContainers.map { c ->
                    if (c.id == manualContainer.id) {
                        c.copy(manualItemTokens = (c.manualItemTokens + token).distinct())
                    } else {
                        c
                    }
                }
            )
        }
        return true to manualContainer.title
    }

    val pinnedContainer = visibleContainers.firstOrNull { SmartHubContainerSource.PINNED in it.sources }
    if (pinnedContainer != null && !token.startsWith("folder:")) {
        return addTokenToSmartHubContainer(pinnedContainer.id, token)
    }

    val visibleCanvases = (if (card.enabledHubWidgetIdsOverride != null) {
        val allowed = card.enabledHubWidgetIdsOverride.toSet()
        currentState.smartHubWidgets.filter { it.id in allowed }
    } else {
        currentState.smartHubWidgets.filter { it.enabled }
    }).filterNot { SmartHubSectionKeys.forWidget(it.id) in card.disabledSectionTokens }
    val targetCanvas = visibleCanvases.firstOrNull()
    if (targetCanvas != null) {
        val appKeys = if (token.startsWith("app:")) listOf(token.removePrefix("app:")) else emptyList()
        val shortcutIds = if (token.startsWith("shortcut:")) listOf(token.removePrefix("shortcut:")) else emptyList()
        val contactKeys = if (token.startsWith("contact:")) listOf(token.removePrefix("contact:")) else emptyList()
        val folderIds = if (token.startsWith("folder:")) listOf(token.removePrefix("folder:")) else emptyList()
        val added = addIconsToSmartHubCanvas(
            containerId = targetCanvas.id,
            appKeys = appKeys,
            shortcutIds = shortcutIds,
            contactLookupKeys = contactKeys,
            folderIds = folderIds
        )
        return (added > 0) to targetCanvas.title
    }

    val newContainer = SmartHubItemContainer(
        id = UUID.randomUUID().toString(),
        title = "Quick Items",
        enabled = true,
        sources = listOf(SmartHubContainerSource.MANUAL),
        manualItemTokens = listOf(token)
    )
    val sectionTok = SmartHubSectionKeys.forContainer(newContainer.id)
    update { cur ->
        val nextGlobalOrder = if (cur.settings.smartHubSectionOrder.isNotEmpty() && sectionTok !in cur.settings.smartHubSectionOrder) {
            cur.settings.smartHubSectionOrder + sectionTok
        } else {
            cur.settings.smartHubSectionOrder
        }
        val nextPages = cur.pages.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.SmartHub && item.id == cardId) {
                        val nextEnabledIds = item.enabledContainerIdsOverride?.let { ids ->
                            if (newContainer.id in ids) ids else ids + newContainer.id
                        }
                        val nextOrderOv = item.sectionOrderOverride?.let { ord ->
                            if (sectionTok in ord) ord else ord + sectionTok
                        }
                        item.copy(
                            enabledContainerIdsOverride = nextEnabledIds,
                            sectionOrderOverride = nextOrderOv
                        )
                    } else {
                        item
                    }
                }
            )
        }
        cur.copy(
            pages = nextPages,
            smartHubContainers = cur.smartHubContainers + newContainer,
            settings = cur.settings.copy(smartHubSectionOrder = nextGlobalOrder)
        )
    }
    return true to newContainer.title
}

fun LauncherStateHolder.createSmartHubCanvas(
    title: String = "Canvas",
    gridColumns: Int = SmartHubCanvasConfig.DEFAULT_COLUMNS,
    gridRows: Int = SmartHubCanvasConfig.DEFAULT_ROWS,
    dynamicCanvasHeight: Boolean = true,
    enabled: Boolean = true
): SmartHubWidget {
    val cleanTitle = title.trim().ifEmpty { "Canvas" }
    val hw = SmartHubWidget(
        id = UUID.randomUUID().toString(),
        title = cleanTitle,
        enabled = enabled,
        slots = emptyList(),
        dynamicCanvasHeight = dynamicCanvasHeight,
        gridColumns = gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS),
        gridRows = gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS),
        canvasIcons = emptyList()
    )
    update { current ->
        val nextWidgets = current.smartHubWidgets + hw
        val nextOrder = if (current.settings.smartHubSectionOrder.isNotEmpty()) {
            SmartHubSectionKeys.sanitizeOrder(
                rawOrder = current.settings.smartHubSectionOrder,
                containerIds = current.smartHubContainers.map { it.id },
                widgetIds = nextWidgets.map { it.id },
                builtinIds = current.smartHubBuiltins.map { it.id }
            )
        } else {
            current.settings.smartHubSectionOrder
        }
        current.copy(
            smartHubWidgets = nextWidgets,
            settings = current.settings.copy(smartHubSectionOrder = nextOrder)
        )
    }
    return hw
}

fun LauncherStateHolder.addWidgetSlotToSmartHubContainer(
    containerId: String,
    label: String,
    appWidgetId: Int,
    heightDp: Int,
    providerComponent: String?
): Boolean {
    if (state.smartHubWidgets.none { it.id == containerId }) return false
    val cleanLabel = label.trim().ifEmpty { "Widget" }
    val clampedHeight = heightDp.coerceIn(70, 600)
    update { current ->
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { hw ->
                if (hw.id != containerId) {
                    hw
                } else {
                    val subCols = hw.subColumns
                    val occupied = hw.slots.map { it.gridRect() } + hw.canvasIcons.map { it.gridRect() }
                    val desiredColSpan = minOf(subCols, SmartHubCanvasConfig.SUBGRID_SCALE * 2)
                    val desiredRowSpan = ((clampedHeight.toFloat() / SmartHubCanvasConfig.DEFAULT_CELL_HEIGHT_DP) * SmartHubCanvasConfig.SUBGRID_SCALE)
                        .roundToInt()
                        .coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, minOf(SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE, SmartHubCanvasConfig.SUBGRID_SCALE * 3))
                    var nextGridRows = hw.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                    var placedRect = findFirstFreeCanvasRect(
                        occupied = occupied,
                        subCols = subCols,
                        subRows = nextGridRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                        colSpan = desiredColSpan,
                        rowSpan = desiredRowSpan
                    )
                    while (placedRect == null && nextGridRows < SmartHubCanvasConfig.MAX_ROWS) {
                        nextGridRows++
                        placedRect = findFirstFreeCanvasRect(
                            occupied = occupied,
                            subCols = subCols,
                            subRows = nextGridRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                            colSpan = desiredColSpan,
                            rowSpan = desiredRowSpan
                        )
                    }
                    if (placedRect == null) {
                        placedRect = findFirstFreeCanvasRect(
                            occupied = occupied,
                            subCols = subCols,
                            subRows = nextGridRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                            colSpan = SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN,
                            rowSpan = SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN
                        ) ?: GridRect(0, 0, SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN)
                    }
                    val added = SmartHubWidgetSlot(
                        id = UUID.randomUUID().toString(),
                        label = cleanLabel,
                        appWidgetId = appWidgetId,
                        providerComponent = providerComponent,
                        col = placedRect.col,
                        row = placedRect.row,
                        colSpan = placedRect.colSpan,
                        rowSpan = placedRect.rowSpan
                    )
                    hw.copy(
                        gridRows = nextGridRows,
                        slots = hw.slots + added
                    )
                }
            }
        )
    }
    return true
}

fun LauncherStateHolder.addDirectWidgetToSmartHub(
    label: String,
    appWidgetId: Int,
    heightDp: Int,
    providerComponent: String?,
    targetHubId: String? = null
): SmartHubWidget? {
    if (targetHubId != null) {
        val hubExists = state.pages.any { page ->
            page.items.any { it is HomeItem.SmartHub && it.id == targetHubId }
        }
        if (!hubExists) return null
    }
    val cleanLabel = label.trim().ifEmpty { "Widget" }
    val clampedHeight = heightDp.coerceIn(70, 600)
    val gridCols = SmartHubCanvasConfig.DEFAULT_COLUMNS
    val subCols = gridCols * SmartHubCanvasConfig.SUBGRID_SCALE
    val maxSubRows = SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE
    val desiredRowSpan = ((clampedHeight.toFloat() / SmartHubCanvasConfig.DEFAULT_CELL_HEIGHT_DP) * SmartHubCanvasConfig.SUBGRID_SCALE)
        .roundToInt()
        .coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, maxSubRows)
    val gridRows = ((desiredRowSpan + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
        .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)

    val slot = SmartHubWidgetSlot(
        id = UUID.randomUUID().toString(),
        label = cleanLabel,
        appWidgetId = appWidgetId,
        providerComponent = providerComponent,
        col = 0,
        row = 0,
        colSpan = subCols,
        rowSpan = desiredRowSpan
    )
    val hw = SmartHubWidget(
        id = UUID.randomUUID().toString(),
        title = cleanLabel,
        slots = listOf(slot),
        removePadding = true,
        enabled = targetHubId == null,
        showHeader = true,
        dynamicCanvasHeight = true,
        gridColumns = gridCols,
        gridRows = gridRows,
        canvasIcons = emptyList()
    )
    var committed = false
    update { current ->
        if (targetHubId != null) {
            val targetExists = current.pages.any { page ->
                page.items.any { it is HomeItem.SmartHub && it.id == targetHubId }
            }
            if (!targetExists) return@update current
        }
        committed = true
        val nextWidgets = current.smartHubWidgets + hw
        val nextGlobalOrder = if (current.settings.smartHubSectionOrder.isNotEmpty()) {
            SmartHubSectionKeys.sanitizeOrder(
                rawOrder = current.settings.smartHubSectionOrder,
                containerIds = current.smartHubContainers.map { it.id },
                widgetIds = nextWidgets.map { it.id },
                builtinIds = current.smartHubBuiltins.map { it.id }
            )
        } else {
            current.settings.smartHubSectionOrder
        }
        val nextPages = if (targetHubId != null) {
            val baseGlobalEnabledIds = current.smartHubWidgets.filter { it.enabled }.map { it.id }
            current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.SmartHub && item.id == targetHubId) {
                            val baseIds = item.enabledHubWidgetIdsOverride ?: baseGlobalEnabledIds
                            val nextIds = (baseIds + hw.id).distinct()
                            val nextCardOrder = item.sectionOrderOverride?.let { ord ->
                                (ord + SmartHubSectionKeys.forWidget(hw.id)).distinct()
                            }
                            item.copy(
                                enabledHubWidgetIdsOverride = nextIds,
                                sectionOrderOverride = nextCardOrder
                            )
                        } else {
                            item
                        }
                    }
                )
            }
        } else {
            current.pages
        }
        current.copy(
            pages = nextPages,
            smartHubWidgets = nextWidgets,
            settings = current.settings.copy(smartHubSectionOrder = nextGlobalOrder)
        )
    }
    return if (committed) hw else null
}

fun LauncherStateHolder.addIconsToSmartHubCanvas(
    containerId: String,
    appKeys: Collection<String>,
    shortcutIds: Collection<String>,
    contactLookupKeys: Collection<String>,
    folderIds: Collection<String>
): Int {
    val tokens = buildList {
        appKeys.forEach { if (it.isNotBlank()) add("app:$it") }
        shortcutIds.forEach { if (it.isNotBlank()) add("shortcut:$it") }
        contactLookupKeys.forEach { if (it.isNotBlank()) add("contact:$it") }
        folderIds.forEach { if (it.isNotBlank()) add("folder:$it") }
    }.distinct()
    if (tokens.isEmpty()) return 0
    var addedCount = 0
    update { current ->
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { hw ->
                if (hw.id != containerId) {
                    hw
                } else {
                    val existingTokens = hw.canvasIcons.mapTo(HashSet()) { it.token }
                    val occupied = (hw.slots.map { it.gridRect() } + hw.canvasIcons.map { it.gridRect() }).toMutableList()
                    val subCols = hw.subColumns
                    var nextGridRows = hw.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                    val iconSpan = SmartHubCanvasConfig.SUBGRID_SCALE
                    val addedIcons = mutableListOf<SmartHubCanvasIconItem>()
                    tokens.forEach { tok ->
                        if (tok in existingTokens) return@forEach
                        var rect = findFirstFreeCanvasRect(
                            occupied = occupied,
                            subCols = subCols,
                            subRows = nextGridRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                            colSpan = iconSpan,
                            rowSpan = iconSpan
                        )
                        while (rect == null && nextGridRows < SmartHubCanvasConfig.MAX_ROWS) {
                            nextGridRows++
                            rect = findFirstFreeCanvasRect(
                                occupied = occupied,
                                subCols = subCols,
                                subRows = nextGridRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                                colSpan = iconSpan,
                                rowSpan = iconSpan
                            )
                        }
                        if (rect != null) {
                            occupied.add(rect)
                            existingTokens.add(tok)
                            addedIcons.add(
                                SmartHubCanvasIconItem(
                                    id = UUID.randomUUID().toString(),
                                    token = tok,
                                    col = rect.col,
                                    row = rect.row,
                                    colSpan = rect.colSpan,
                                    rowSpan = rect.rowSpan
                                )
                            )
                            addedCount++
                        }
                    }
                    if (addedIcons.isEmpty()) hw else hw.copy(
                        gridRows = nextGridRows,
                        canvasIcons = hw.canvasIcons + addedIcons
                    )
                }
            }
        )
    }
    return addedCount
}

fun LauncherStateHolder.setSmartHubCanvasDynamicHeight(containerId: String, dynamicHeight: Boolean) {
    update { current ->
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { hw ->
                if (hw.id != containerId) {
                    hw
                } else {
                    val minOccupiedRows = ((hw.occupiedSubRows + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                        .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                    hw.copy(
                        dynamicCanvasHeight = dynamicHeight,
                        gridRows = if (dynamicHeight) minOccupiedRows else maxOf(hw.gridRows, minOccupiedRows)
                    )
                }
            }
        )
    }
}

fun LauncherStateHolder.moveOrResizeSmartHubCanvasWidget(
    containerId: String,
    slotId: String,
    newRect: GridRect
): Boolean {
    val hw = state.smartHubWidgets.firstOrNull { it.id == containerId } ?: return false
    val target = hw.slots.firstOrNull { it.id == slotId } ?: return false
    val maxAllowedSubRows = if (hw.dynamicCanvasHeight) {
        SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE
    } else {
        hw.subRows
    }
    if (newRect.colSpan < SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN ||
        newRect.rowSpan < SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN ||
        !newRect.isWithinGrid(hw.subColumns, maxAllowedSubRows)
    ) {
        return false
    }
    val otherRects = hw.slots.filter { it.id != slotId }.map { it.gridRect() } +
        hw.canvasIcons.map { it.gridRect() }
    if (otherRects.any { it.overlaps(newRect) }) return false
    if (target.gridRect() == newRect) return true

    update { current ->
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { cur ->
                if (cur.id != containerId) cur
                else {
                    val nextSlots = cur.slots.map { s ->
                        if (s.id == slotId) {
                            s.copy(
                                col = newRect.col,
                                row = newRect.row,
                                colSpan = newRect.colSpan,
                                rowSpan = newRect.rowSpan
                            )
                        } else s
                    }
                    cur.copy(slots = nextSlots).withSyncedDynamicRows()
                }
            }
        )
    }
    return true
}

fun LauncherStateHolder.moveSmartHubCanvasIcon(
    containerId: String,
    iconId: String,
    targetCol: Int,
    targetRow: Int
): Boolean {
    val hw = state.smartHubWidgets.firstOrNull { it.id == containerId } ?: return false
    val target = hw.canvasIcons.firstOrNull { it.id == iconId } ?: return false
    val maxAllowedSubRows = if (hw.dynamicCanvasHeight) {
        SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE
    } else {
        hw.subRows
    }
    val clampedCol = targetCol.coerceIn(0, (hw.subColumns - target.colSpan).coerceAtLeast(0))
    val clampedRow = targetRow.coerceIn(0, (maxAllowedSubRows - target.rowSpan).coerceAtLeast(0))
    val newRect = GridRect(clampedCol, clampedRow, target.colSpan, target.rowSpan)
    if (target.gridRect() == newRect) return true

    if (hw.slots.any { it.gridRect().overlaps(newRect) }) return false

    val overlappingIcons = hw.canvasIcons.filter { it.id != iconId && it.gridRect().overlaps(newRect) }
    if (overlappingIcons.size > 1) return false

    if (overlappingIcons.size == 1) {
        val swapWith = overlappingIcons.first()
        val nextTargetRect = GridRect(swapWith.col, swapWith.row, target.colSpan, target.rowSpan)
        val swapRect = GridRect(target.col, target.row, swapWith.colSpan, swapWith.rowSpan)
        if (
            !nextTargetRect.isWithinGrid(hw.subColumns, maxAllowedSubRows) ||
            !swapRect.isWithinGrid(hw.subColumns, maxAllowedSubRows) ||
            nextTargetRect.overlaps(swapRect)
        ) {
            return false
        }
        val otherRects = hw.slots.map { it.gridRect() } +
            hw.canvasIcons.filter { it.id != iconId && it.id != swapWith.id }.map { it.gridRect() }
        if (otherRects.any { it.overlaps(nextTargetRect) || it.overlaps(swapRect) }) return false

        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { cur ->
                    if (cur.id != containerId) cur
                    else {
                        val nextIcons = cur.canvasIcons.map { ic ->
                            when (ic.id) {
                                iconId -> ic.copy(col = nextTargetRect.col, row = nextTargetRect.row)
                                swapWith.id -> ic.copy(col = swapRect.col, row = swapRect.row)
                                else -> ic
                            }
                        }
                        cur.copy(canvasIcons = nextIcons).withSyncedDynamicRows()
                    }
                }
            )
        }
        return true
    }

    update { current ->
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { cur ->
                if (cur.id != containerId) cur
                else {
                    val nextIcons = cur.canvasIcons.map { ic ->
                        if (ic.id == iconId) ic.copy(col = newRect.col, row = newRect.row) else ic
                    }
                    cur.copy(canvasIcons = nextIcons).withSyncedDynamicRows()
                }
            }
        )
    }
    return true
}

fun LauncherStateHolder.deleteSmartHubCanvasIcon(containerId: String, iconId: String) {
    update { current ->
        val removedShortcutIds = current.smartHubWidgets
            .firstOrNull { it.id == containerId }
            ?.canvasIcons
            ?.firstOrNull { it.id == iconId }
            ?.token
            ?.takeIf { it.startsWith("shortcut:") }
            ?.removePrefix("shortcut:")
            ?.let(::listOf)
            .orEmpty()
        val updated = current.copy(
            smartHubWidgets = current.smartHubWidgets.map { hw ->
                if (hw.id == containerId) {
                    hw.copy(canvasIcons = hw.canvasIcons.filterNot { it.id == iconId }).withSyncedDynamicRows()
                } else {
                    hw
                }
            }
        )
        pruneOrphanShortcutStats(updated, removedShortcutIds)
    }
}

fun LauncherStateHolder.updateSmartHubCanvasGridSize(
    containerId: String,
    gridColumns: Int? = null,
    gridRows: Int? = null
): Boolean {
    val hw = state.smartHubWidgets.firstOrNull { it.id == containerId } ?: return false
    val nextCols = (gridColumns ?: hw.gridColumns).coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS)
    val nextRows = (gridRows ?: hw.gridRows).coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
    if (nextCols == hw.gridColumns && nextRows == hw.gridRows) {
        return true
    }
    val nextSubCols = nextCols * SmartHubCanvasConfig.SUBGRID_SCALE
    val nextSubRows = nextRows * SmartHubCanvasConfig.SUBGRID_SCALE
    val allRects = hw.slots.map { it.gridRect() } + hw.canvasIcons.map { it.gridRect() }
    if (allRects.any { !it.isWithinGrid(nextSubCols, nextSubRows) }) {
        return false
    }
    update { current ->
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { cur ->
                if (cur.id == containerId) {
                    cur.copy(
                        gridColumns = nextCols,
                        gridRows = nextRows
                    )
                } else {
                    cur
                }
            }
        )
    }
    return true
}

fun LauncherStateHolder.updateBoundSmartHubWidgetSlotId(
    hubWidgetId: String,
    slotId: String,
    newAppWidgetId: Int,
    providerComponent: String?
): Boolean {
    val existingSlot = state.smartHubWidgets
        .firstOrNull { it.id == hubWidgetId }
        ?.slots
        ?.firstOrNull { it.id == slotId }
        ?: return false
    val oldId = existingSlot.appWidgetId
    if (oldId != newAppWidgetId) {
        safeDeleteWidgetId(oldId)
    }
    var updated = false
    update { current ->
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { hw ->
                if (hw.id == hubWidgetId) {
                    hw.copy(
                        slots = hw.slots.map { slot ->
                            if (slot.id == slotId) {
                                updated = true
                                slot.copy(
                                    appWidgetId = newAppWidgetId,
                                    providerComponent = providerComponent ?: slot.providerComponent
                                )
                            } else {
                                slot
                            }
                        }
                    )
                } else {
                    hw
                }
            }
        )
    }
    return updated
}

fun LauncherStateHolder.updateSmartHubWidget(widget: SmartHubWidget) {
    val safeCols = widget.gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS)
    val safeRows = widget.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
    val sanitizedSlots = widget.slots.map { slot ->
        slot.copy(label = slot.label.trim().ifEmpty { "Widget" })
    }
    update { current ->
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { hw ->
                if (hw.id == widget.id) {
                    val subCols = safeCols * SmartHubCanvasConfig.SUBGRID_SCALE
                    val maxItemSubRow = (sanitizedSlots.map { it.row + it.rowSpan } +
                        widget.canvasIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
                    val minNeededRows = ((maxItemSubRow + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                        .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                    var fittedRows = if (widget.dynamicCanvasHeight) {
                        minNeededRows
                    } else {
                        maxOf(safeRows, minNeededRows)
                    }
                    val placedRects = mutableListOf<GridRect>()

                    fun placeNonOverlapping(desiredCol: Int, desiredRow: Int, cs: Int, rs: Int): GridRect {
                        val maxSubRows = SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE
                        val safeRs = rs.coerceAtMost(maxSubRows)
                        val effSubRowsNow = (fittedRows * SmartHubCanvasConfig.SUBGRID_SCALE).coerceAtLeast(safeRs)
                        val c = desiredCol.coerceIn(0, (subCols - cs).coerceAtLeast(0))
                        val r = desiredRow.coerceIn(0, (effSubRowsNow - safeRs).coerceAtLeast(0))
                        val direct = GridRect(c, r, cs, safeRs)
                        if (placedRects.none { it.overlaps(direct) }) {
                            placedRects.add(direct)
                            return direct
                        }
                        var free = findFirstFreeCanvasRect(placedRects, subCols, effSubRowsNow, cs, safeRs)
                        while (free == null && fittedRows < SmartHubCanvasConfig.MAX_ROWS) {
                            fittedRows++
                            free = findFirstFreeCanvasRect(
                                placedRects,
                                subCols,
                                fittedRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                                cs,
                                safeRs
                            )
                        }
                        val resolved = free ?: direct
                        placedRects.add(resolved)
                        return resolved
                    }

                    val clampedSlots = sanitizedSlots.map { s ->
                        val cs = s.colSpan.coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, subCols)
                        val rs = s.rowSpan.coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE)
                        val rect = placeNonOverlapping(s.col, s.row, cs, rs)
                        s.copy(
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan
                        )
                    }
                    val clampedIcons = widget.canvasIcons.map { ic ->
                        val cs = ic.colSpan.coerceIn(SmartHubCanvasConfig.SUBGRID_SCALE, subCols)
                        val rs = ic.rowSpan.coerceIn(SmartHubCanvasConfig.SUBGRID_SCALE, SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE)
                        val rect = placeNonOverlapping(ic.col, ic.row, cs, rs)
                        ic.copy(
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan
                        )
                    }
                    val finalMaxSubRow = (clampedSlots.map { it.row + it.rowSpan } +
                        clampedIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
                    val finalRows = if (widget.dynamicCanvasHeight) {
                        ((finalMaxSubRow + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                            .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                    } else {
                        fittedRows
                    }
                    widget.copy(
                        title = widget.title.trim().ifEmpty { hw.title },
                        slots = clampedSlots,
                        gridColumns = safeCols,
                        gridRows = finalRows,
                        canvasIcons = clampedIcons
                    )
                } else {
                    hw
                }
            }
        )
    }
}

fun LauncherStateHolder.toggleSmartHubWidgetEnabled(hubWidgetId: String, enabled: Boolean) {
    update { current ->
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { hw ->
                if (hw.id == hubWidgetId) hw.copy(enabled = enabled) else hw
            }
        )
    }
}

fun LauncherStateHolder.toggleSmartHubWidgetSlotPadding(hubWidgetId: String, slotId: String) {
    update { current ->
        val defaultZero = current.settings.widgetPaddingDp == 0
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { hw ->
                if (hw.id == hubWidgetId) {
                    hw.copy(
                        slots = hw.slots.map { slot ->
                            if (slot.id == slotId) {
                                val currentlyRemoved = slot.removePadding ?: hw.removePadding ?: defaultZero
                                val nextRemove = !currentlyRemoved
                                slot.copy(removePadding = if (nextRemove == defaultZero) null else nextRemove)
                            } else {
                                slot
                            }
                        }
                    )
                } else {
                    hw
                }
            }
        )
    }
}

fun LauncherStateHolder.deleteSmartHubWidgetSlot(hubWidgetId: String, slotId: String) {
    val container = state.smartHubWidgets.firstOrNull { it.id == hubWidgetId } ?: return
    val targetSlot = container.slots.firstOrNull { it.id == slotId } ?: return

    safeDeleteWidgetId(targetSlot.appWidgetId)
    update { current ->
        current.copy(
            smartHubWidgets = current.smartHubWidgets.map { hw ->
                if (hw.id == hubWidgetId) {
                    hw.copy(slots = hw.slots.filterNot { it.id == slotId }).withSyncedDynamicRows()
                } else {
                    hw
                }
            }
        )
    }
}

fun LauncherStateHolder.removeSmartHubContainerForHub(
    hubId: String?,
    containerId: String
): Boolean {
    if (hubId == null) {
        deleteSmartHubContainer(containerId)
        return false
    }
    val allHubs = state.pages
        .asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.SmartHub>()
        .toList()
    val hub = allHubs.firstOrNull { it.id == hubId }
    if (hub == null || (hub.enabledContainerIdsOverride == null && allHubs.size <= 1)) {
        deleteSmartHubContainer(containerId)
        return false
    }
    val liveGlobal = state.smartHubContainers.firstOrNull { it.id == containerId }
    val usedByOtherHub = allHubs.any { other ->
        other.id != hub.id && (
            other.enabledContainerIdsOverride?.contains(containerId)
                ?: (liveGlobal?.enabled == true)
            )
    }
    val baseIds = hub.enabledContainerIdsOverride
        ?: state.smartHubContainers.filter { it.enabled }.map { it.id }
    updateSmartHub(hub.id) { card ->
        card.copy(enabledContainerIdsOverride = baseIds.filterNot { it == containerId })
    }
    if (!usedByOtherHub) {
        deleteSmartHubContainer(containerId)
    }
    return true
}

fun LauncherStateHolder.removeSmartHubWidgetForHub(
    hubId: String?,
    widgetId: String
): Boolean {
    if (hubId == null) {
        deleteSmartHubWidget(widgetId)
        return false
    }
    val allHubs = state.pages
        .asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.SmartHub>()
        .toList()
    val hub = allHubs.firstOrNull { it.id == hubId }
    if (hub == null || (hub.enabledHubWidgetIdsOverride == null && allHubs.size <= 1)) {
        deleteSmartHubWidget(widgetId)
        return false
    }
    val liveGlobal = state.smartHubWidgets.firstOrNull { it.id == widgetId }
    val usedByOtherHub = allHubs.any { other ->
        other.id != hub.id && (
            other.enabledHubWidgetIdsOverride?.contains(widgetId)
                ?: (liveGlobal?.enabled == true)
            )
    }
    val baseIds = hub.enabledHubWidgetIdsOverride
        ?: state.smartHubWidgets.filter { it.enabled }.map { it.id }
    updateSmartHub(hub.id) { card ->
        card.copy(enabledHubWidgetIdsOverride = baseIds.filterNot { it == widgetId })
    }
    if (!usedByOtherHub) {
        deleteSmartHubWidget(widgetId)
    }
    return true
}

fun LauncherStateHolder.deleteSmartHubWidget(hubWidgetId: String) {
    val target = state.smartHubWidgets.firstOrNull { it.id == hubWidgetId } ?: return
    target.slots.forEach { slot -> safeDeleteWidgetId(slot.appWidgetId) }
    update { current ->
        val nextWidgets = current.smartHubWidgets.filterNot { it.id == hubWidgetId }
        val token = SmartHubSectionKeys.forWidget(hubWidgetId)
        val nextOrder = current.settings.smartHubSectionOrder.filterNot { it == token }
        val nextPages = current.pages.map { page ->
            val needsCleanup = page.items.any {
                it is HomeItem.SmartHub && (
                    it.enabledHubWidgetIdsOverride?.contains(hubWidgetId) == true ||
                        it.sectionOrderOverride?.contains(token) == true
                    )
            }
            if (!needsCleanup) {
                page
            } else {
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.SmartHub) {
                            item.copy(
                                enabledHubWidgetIdsOverride = item.enabledHubWidgetIdsOverride?.filterNot { it == hubWidgetId },
                                sectionOrderOverride = item.sectionOrderOverride?.filterNot { it == token }
                            )
                        } else {
                            item
                        }
                    }
                )
            }
        }
        val removedShortcutIds = current.smartHubWidgets
            .firstOrNull { it.id == hubWidgetId }
            ?.canvasIcons
            ?.mapNotNull { ic -> ic.token.takeIf { it.startsWith("shortcut:") }?.removePrefix("shortcut:") }
            .orEmpty()
        val updated = current.copy(
            pages = nextPages,
            smartHubWidgets = nextWidgets,
            settings = current.settings.copy(smartHubSectionOrder = nextOrder)
        )
        pruneOrphanShortcutStats(updated, removedShortcutIds)
    }
}
