package com.anu.launcher

import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.PinDestination
import com.anu.launcher.ui.components.LauncherSettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherUiStateModalTest {

    @Test
    fun stackedModalsCoexistAndClearAllResetsEverything() {
        val ui = LauncherUiState()
        assertFalse(ui.hasAnyGlassBackdropOverlayOpen())
        assertFalse(ui.hasAnyModalOverlayOpen())

        ui.openSettings(LauncherSettingsSection.SMART_HUB)
        ui.isWeatherConfigOpen = true
        ui.shortcutPickerDestination = PinDestination.DrawerTarget
        ui.creatingFolderLocation = FolderLocation.HOME

        assertTrue(ui.isSettingsOpen)
        assertEquals(LauncherSettingsSection.SMART_HUB, ui.initialSettingsSection)
        assertTrue(ui.isWeatherConfigOpen)
        assertEquals(4, ui.modalState.activeModals.size)
        assertTrue(ui.hasAnyGlassBackdropOverlayOpen())
        assertTrue(ui.hasAnyModalOverlayOpen())

        ui.isWeatherConfigOpen = false
        assertTrue(ui.isSettingsOpen)
        assertEquals(3, ui.modalState.activeModals.size)

        ui.dismissAllModalOverlays()
        assertFalse(ui.hasAnyGlassBackdropOverlayOpen())
        assertFalse(ui.hasAnyModalOverlayOpen())
        assertTrue(ui.modalState.activeModals.isEmpty())
        assertNull(ui.initialSettingsSection)
        assertNull(ui.shortcutPickerDestination)
    }

    @Test
    fun immediateContextMenusAreMutuallyExclusiveAndPreserveSmartHubContainerToken() {
        val ui = LauncherUiState()
        ui.folderOptionsTarget = FolderContextTarget(folderId = "f1", location = FolderLocation.DRAWER)
        assertTrue(ui.activeContextMenu is ImmediateContextMenu.Folder)

        ui.widgetMenuSmartHubContainerToken = "container:c1"
        ui.widgetMenuTargetId = "hub_1"
        assertNull(ui.folderOptionsTarget)
        assertEquals("hub_1", ui.widgetMenuTargetId)
        assertEquals("container:c1", ui.widgetMenuSmartHubContainerToken)

        ui.dismissImmediateOverlays()
        assertNull(ui.activeContextMenu)
        assertNull(ui.widgetMenuTargetId)
        assertNull(ui.widgetMenuSmartHubContainerToken)
    }
}
