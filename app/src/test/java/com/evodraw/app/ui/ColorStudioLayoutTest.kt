package com.evodraw.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.evodraw.app.ui.theme.EvoTheme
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
class ColorStudioLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun groupedPaletteAndTargetTabsRemainUsable() {
        var selectedCanvasColor = 0L

        composeRule.setContent {
            EvoTheme {
                ColorStudioSheet(
                    selectedBrushColorArgb = 0xFF111827L,
                    recentColors = listOf(0xFFF59E0BL, 0xFF8B5CF6L),
                    canvasBackgroundArgb = 0xFFFFFFFFL,
                    uiAccentArgb = 0xFF5B5CE2L,
                    onSelectBrushColor = {},
                    onSelectCanvasColor = { selectedCanvasColor = it },
                    onSelectAccentColor = {},
                    onDismiss = {},
                    onHapticTap = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Color Studio").assertIsDisplayed()
        composeRule.onNodeWithText("Current color").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Saturation and brightness").assertIsDisplayed()

        composeRule.onNodeWithText("Canvas Paper").performClick()
        composeRule.onNodeWithText("Bright").performClick()
        composeRule.onNodeWithContentDescription("Color swatch #22C55E").performClick()
        composeRule.runOnIdle {
            assertEquals(0xFF22C55EL, selectedCanvasColor)
        }
    }
}
