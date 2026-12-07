package com.example.minimallauncher.data

import android.content.Context
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.HomePage
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherSettings
import com.example.minimallauncher.model.LauncherState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class LauncherStorage(context: Context) {

    private val stateFile = File(context.filesDir, "launcher_state.json")

    fun load(): LauncherState {
        if (!stateFile.exists()) return LauncherState()
        return runCatching {
            val root = JSONObject(stateFile.readText(Charsets.UTF_8))

            val settingsObj = root.optJSONObject("settings")
            val settings = LauncherSettings(
                showClockAndDate = settingsObj?.optBoolean("showClockAndDate", true) ?: true,
                hideAppsInDrawerFolders = settingsObj?.optBoolean("hideAppsInDrawerFolders", true) ?: true
            )

            val foldersMap = linkedMapOf<String, LauncherFolder>()
            val foldersArray = root.optJSONArray("folders") ?: JSONArray()
            for (i in 0 until foldersArray.length()) {
                val obj = foldersArray.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val name = obj.optString("name")
                if (id.isBlank()) continue
                val appKeys = buildList {
                    val arr = obj.optJSONArray("appKeys") ?: JSONArray()
                    for (j in 0 until arr.length()) {
                        val key = arr.optString(j)
                        if (key.isNotBlank()) add(key)
                    }
                }
                foldersMap[id] = LauncherFolder(
                    id = id,
                    name = name.ifBlank { "Folder" },
                    appKeys = appKeys
                )
            }

            val drawerFolderIds = buildList {
                val arr = root.optJSONArray("drawerFolderIds") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id in foldersMap) add(id)
                }
            }

            val pagesArray = root.optJSONArray("pages")
            val pages = if (pagesArray != null && pagesArray.length() > 0) {
                buildList {
                    for (p in 0 until pagesArray.length()) {
                        val pageObj = pagesArray.optJSONObject(p) ?: continue
                        val pageId = pageObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                        val itemsArr = pageObj.optJSONArray("items") ?: JSONArray()
                        add(HomePage(id = pageId, items = parseHomeItems(itemsArr, foldersMap)))
                    }
                }
            } else {
                // Migrate legacy single-page homeItems if present
                val legacyArr = root.optJSONArray("homeItems") ?: JSONArray()
                listOf(HomePage(id = "page_default", items = parseHomeItems(legacyArr, foldersMap)))
            }.ifEmpty {
                listOf(HomePage(id = "page_default"))
            }

            LauncherState(
                folders = foldersMap,
                drawerFolderIds = drawerFolderIds,
                pages = pages,
                settings = settings
            )
        }.getOrDefault(LauncherState())
    }

    private fun parseHomeItems(
        arr: JSONArray,
        foldersMap: Map<String, LauncherFolder>
    ): List<HomeItem> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            when (obj.optString("type")) {
                "app" -> {
                    val appKey = obj.optString("appKey")
                    if (appKey.isNotBlank()) {
                        add(HomeItem.AppShortcut(id = id, appKey = appKey))
                    }
                }
                "folder" -> {
                    val folderId = obj.optString("folderId")
                    if (folderId in foldersMap) {
                        add(HomeItem.FolderRef(id = id, folderId = folderId))
                    }
                }
                "widget" -> {
                    val appWidgetId = obj.optInt("appWidgetId", -1)
                    val heightDp = obj.optInt("heightDp", 180).coerceIn(80, 600)
                    if (appWidgetId != -1) {
                        add(HomeItem.Widget(id = id, appWidgetId = appWidgetId, heightDp = heightDp))
                    }
                }
            }
        }
    }

    fun save(state: LauncherState) {
        runCatching {
            val root = JSONObject()

            val settingsObj = JSONObject().apply {
                put("showClockAndDate", state.settings.showClockAndDate)
                put("hideAppsInDrawerFolders", state.settings.hideAppsInDrawerFolders)
            }
            root.put("settings", settingsObj)

            val foldersArray = JSONArray()
            state.folders.values.forEach { folder ->
                val obj = JSONObject()
                obj.put("id", folder.id)
                obj.put("name", folder.name)
                obj.put("appKeys", JSONArray(folder.appKeys))
                foldersArray.put(obj)
            }
            root.put("folders", foldersArray)
            root.put("drawerFolderIds", JSONArray(state.drawerFolderIds))

            val pagesArray = JSONArray()
            state.pages.forEach { page ->
                val pageObj = JSONObject()
                pageObj.put("id", page.id)
                val itemsArray = JSONArray()
                page.items.forEach { item ->
                    val obj = JSONObject()
                    obj.put("id", item.id)
                    when (item) {
                        is HomeItem.AppShortcut -> {
                            obj.put("type", "app")
                            obj.put("appKey", item.appKey)
                        }
                        is HomeItem.FolderRef -> {
                            obj.put("type", "folder")
                            obj.put("folderId", item.folderId)
                        }
                        is HomeItem.Widget -> {
                            obj.put("type", "widget")
                            obj.put("appWidgetId", item.appWidgetId)
                            obj.put("heightDp", item.heightDp)
                        }
                    }
                    itemsArray.put(obj)
                }
                pageObj.put("items", itemsArray)
                pagesArray.put(pageObj)
            }
            root.put("pages", pagesArray)

            stateFile.writeText(root.toString(), Charsets.UTF_8)
        }
    }
}
