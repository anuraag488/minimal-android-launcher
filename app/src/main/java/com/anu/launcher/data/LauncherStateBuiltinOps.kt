package com.anu.launcher.data

import com.anu.launcher.model.BuiltinWidgetConfig
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.SmartHubBuiltinDefaults
import com.anu.launcher.model.SmartHubBuiltinWidget
import com.anu.launcher.model.SmartHubSectionKeys
import java.util.UUID

/**
 * Entity lifecycle operations for deletable, multi-instance Smart Hub built-in widgets.
 */
fun LauncherStateHolder.createSmartHubBuiltin(
    type: BuiltinWidgetType,
    title: String = type.defaultTitle,
    config: BuiltinWidgetConfig = SmartHubBuiltinDefaults.defaultConfigFor(type),
    targetHubId: String? = null
): SmartHubBuiltinWidget {
    val cleanTitle = title.trim().ifEmpty { type.defaultTitle }
    val allHubs = state.pages
        .asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.SmartHub>()
        .toList()
    val scopedHub = targetHubId
        ?.let { id -> allHubs.firstOrNull { it.id == id } }
        ?.takeIf { it.hasCustomOverrides || allHubs.size > 1 }

    val created = SmartHubBuiltinWidget(
        id = UUID.randomUUID().toString(),
        type = type,
        title = cleanTitle,
        enabled = scopedHub == null,
        showHeader = type != BuiltinWidgetType.WEATHER_CALENDAR,
        pinnedAtTop = false,
        autoCollapse = false,
        config = config
    )
    val sectionTok = SmartHubSectionKeys.forBuiltin(created.id)
    update { current ->
        val nextBuiltins = current.smartHubBuiltins + created
        val nextGlobalOrder = if (current.settings.smartHubSectionOrder.isNotEmpty()) {
            SmartHubSectionKeys.sanitizeOrder(
                rawOrder = current.settings.smartHubSectionOrder,
                containerIds = current.smartHubContainers.map { it.id },
                widgetIds = current.smartHubWidgets.map { it.id },
                builtinIds = nextBuiltins.map { it.id },
                includeLegacyBuiltins = false
            )
        } else {
            current.settings.smartHubSectionOrder
        }
        val nextPages = if (scopedHub != null) {
            val baseGlobalEnabled = current.smartHubBuiltins.filter { it.enabled }.map { it.id }
            current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.SmartHub && item.id == scopedHub.id) {
                            val baseIds = item.enabledBuiltinIdsOverride ?: baseGlobalEnabled
                            val nextOrder = item.sectionOrderOverride?.let { ord ->
                                (ord + sectionTok).distinct()
                            }
                            item.copy(
                                enabledBuiltinIdsOverride = (baseIds + created.id).distinct(),
                                sectionOrderOverride = nextOrder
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
            smartHubBuiltins = nextBuiltins,
            settings = current.settings.copy(smartHubSectionOrder = nextGlobalOrder)
        )
    }
    return created
}

fun LauncherStateHolder.updateSmartHubBuiltin(updated: SmartHubBuiltinWidget) {
    val cleanTitle = updated.title.trim().ifEmpty { updated.type.defaultTitle }
    update { current ->
        val exists = current.smartHubBuiltins.any { it.id == updated.id }
        if (!exists) return@update current
        current.copy(
            smartHubBuiltins = current.smartHubBuiltins.map { bw ->
                if (bw.id == updated.id) updated.copy(title = cleanTitle) else bw
            }
        )
    }
}

fun LauncherStateHolder.toggleSmartHubBuiltinEnabled(builtinId: String, enabled: Boolean) {
    update { current ->
        current.copy(
            smartHubBuiltins = current.smartHubBuiltins.map { bw ->
                if (bw.id == builtinId) bw.copy(enabled = enabled) else bw
            }
        )
    }
}

fun LauncherStateHolder.attachSmartHubBuiltinToHub(hubId: String, builtinId: String) {
    if (state.smartHubBuiltins.none { it.id == builtinId }) return
    val tok = SmartHubSectionKeys.forBuiltin(builtinId)
    val baseGlobalEnabled = state.smartHubBuiltins.filter { it.enabled }.map { it.id }
    updateSmartHub(hubId) { card ->
        val baseIds = card.enabledBuiltinIdsOverride ?: baseGlobalEnabled
        val nextOrder = card.sectionOrderOverride?.let { ord -> (ord + tok).distinct() }
        card.copy(
            enabledBuiltinIdsOverride = (baseIds + builtinId).distinct(),
            sectionOrderOverride = nextOrder
        )
    }
}

fun LauncherStateHolder.deleteSmartHubBuiltin(builtinId: String) {
    update { current ->
        val nextBuiltins = current.smartHubBuiltins.filterNot { it.id == builtinId }
        val token = SmartHubSectionKeys.forBuiltin(builtinId)
        val nextGlobalOrder = current.settings.smartHubSectionOrder.filterNot { it == token }
        val nextPages = current.pages.map { page ->
            val needsCleanup = page.items.any {
                it is HomeItem.SmartHub && (
                    it.enabledBuiltinIdsOverride?.contains(builtinId) == true ||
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
                                enabledBuiltinIdsOverride = item.enabledBuiltinIdsOverride?.filterNot { it == builtinId },
                                sectionOrderOverride = item.sectionOrderOverride?.filterNot { it == token }
                            )
                        } else {
                            item
                        }
                    }
                )
            }
        }
        current.copy(
            pages = nextPages,
            smartHubBuiltins = nextBuiltins,
            settings = current.settings.copy(smartHubSectionOrder = nextGlobalOrder)
        )
    }
}

/**
 * Detaches [builtinId] from [hubId] when scoped to a multi-hub layout, and permanently deletes
 * the entity if no other Smart Hub references it (mirrors [removeSmartHubContainerForHub]).
 * Returns true if detached in per-hub scope, false if deleted globally.
 */
fun LauncherStateHolder.removeSmartHubBuiltinForHub(
    hubId: String?,
    builtinId: String
): Boolean {
    if (hubId == null) {
        deleteSmartHubBuiltin(builtinId)
        return false
    }
    val allHubs = state.pages
        .asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.SmartHub>()
        .toList()
    val hub = allHubs.firstOrNull { it.id == hubId }
    if (hub == null || (hub.enabledBuiltinIdsOverride == null && allHubs.size <= 1)) {
        deleteSmartHubBuiltin(builtinId)
        return false
    }
    val liveGlobal = state.smartHubBuiltins.firstOrNull { it.id == builtinId }
    val usedByOtherHub = allHubs.any { other ->
        other.id != hub.id && (
            other.enabledBuiltinIdsOverride?.contains(builtinId)
                ?: (liveGlobal?.enabled == true)
            )
    }
    val baseIds = hub.enabledBuiltinIdsOverride
        ?: state.smartHubBuiltins.filter { it.enabled }.map { it.id }
    val token = SmartHubSectionKeys.forBuiltin(builtinId)
    updateSmartHub(hub.id) { card ->
        card.copy(
            enabledBuiltinIdsOverride = baseIds.filterNot { it == builtinId },
            sectionOrderOverride = card.sectionOrderOverride?.filterNot { it == token }
        )
    }
    if (!usedByOtherHub) {
        deleteSmartHubBuiltin(builtinId)
    }
    return true
}
