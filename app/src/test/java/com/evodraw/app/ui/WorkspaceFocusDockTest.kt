package com.evodraw.app.ui
import com.evodraw.app.ui.theme.EvoTheme
import com.evodraw.app.model.SymmetryMode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w561dp-h1000dp-xhdpi")
class WorkspaceFocusDockTest {
    @get:Rule val composeRule = createComposeRule()
    @Test fun focusDockKeepsUndoRedoAndRestoreAvailable() {
        var undoCount = 0; var redoCount = 0; var restoreCount = 0
        composeRule.setContent { EvoTheme { WorkspaceFocusDock(true, false, { undoCount++ }, { redoCount++ }, { restoreCount++ }) } }
        composeRule.onNodeWithContentDescription("Undo").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Redo").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Show interface").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(1, undoCount); assertEquals(0, redoCount); assertEquals(1, restoreCount) }
    }
    @Test
    fun symmetryButtonTogglesOnAndOff() {
        assertEquals(SymmetryMode.MIRROR_H, toggleWorkspaceSymmetry(SymmetryMode.NONE))
        assertEquals(SymmetryMode.NONE, toggleWorkspaceSymmetry(SymmetryMode.MIRROR_H))
        assertEquals(SymmetryMode.NONE, toggleWorkspaceSymmetry(SymmetryMode.RADIAL))
    }
}
