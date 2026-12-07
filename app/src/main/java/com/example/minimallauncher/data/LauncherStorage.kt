package com.example.minimallauncher.data

import android.content.Context
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class LauncherStorage(context: Context) {

    private val stateFile = File(context.filesDir, "launcher_state.json")

    fun load(): LauncherState {
        if (!stateFile.exists()) return LauncherState()
        return runCatching {
            val root = JSONObject(stateFile.readText(Charsets.UTF_8))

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

            val homeItems = buildList {
                val arr = root.optJSONArray("homeItems") ?: JSONArray()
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

            LauncherState(
                folders = foldersMap,
                drawerFolderIds = drawerFolderIds,
                homeItems = homeItems
            )
        }.getOrDefault(LauncherState())
    }

    fun save(state: LauncherState) {
        runCatching {
            val root = JSONObject()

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

            val homeArray = JSONArray()
            state.homeItems.forEach { item ->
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
                homeArray.put(obj)
            }
            root.put("homeItems", homeArray)

            stateFile.writeText(root.toString(), Charsets.UTF_8)
        }
    }
}
