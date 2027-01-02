package com.evodraw.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.UiCustomization
import com.evodraw.app.model.SoundAndTouchSettings
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onNodeWithTag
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
                    favoriteColors = emptyList(),
                    canvasBackgroundArgb = 0xFFFFFFFFL,
                    uiAccentArgb = 0xFF5B5CE2L,
                    onSelectBrushColor = {},
                    onToggleFavoriteColor = {},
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

    @Test
    fun brushStudioUsesTheSharedStudioHeader() {
        composeRule.setContent {
            EvoTheme {
                BrushStudioSheet(
                    selectedBrush = BrushType.PEN,
                    selectedBrushId = null,
                    libraryBrushes = emptyList(),
                    onSelectLibraryBrush = {},
                    onEditBrush = {},
                    onCreateBrush = {},
                    selectedShapeTool = ShapeTool.FREEHAND,
                    brushSize = 6f,
                    brushAlpha = 1f,
                    selectedColorArgb = 0xFF111827L,
                    gradientColorArgb = 0xFF5B5CE2L,
                    recentColors = emptyList(),
                    recentBrushIds = emptyList(),
                    favoriteBrushIds = emptyList(),
                    onAddRecentBrush = {},
                    onToggleFavoriteBrush = {},
                    canvasBgColor = Color.White,
                    canvasPattern = CanvasPattern.SOLID,
                    onSelectBrush = {},
                    onSelectGradientColor = {},
                    onSelectShape = {},
                    onSizeChange = {},
                    onAlphaChange = {},
                    onDismiss = {},
                    onHapticTap = {}
                )
            }
        }
        composeRule.onNodeWithText("Dial in a stroke before it reaches the canvas.").assertIsDisplayed()
    }

    @Test
    fun customizeSheetUsesTheSharedStudioHeader() {
        composeRule.setContent {
            EvoTheme {
                CustomizeUiSheet(
                    uiCustomization = UiCustomization(),
                    soundSettings = SoundAndTouchSettings(),
                    documentSize = IntSize(1080, 1920),
                    onSelectTheme = {},
                    onSelectFont = {},
                    onToggleCustomAccent = {},
                    onSelectAccentColor = {},
                    onSelectCanvasBg = {},
                    onSelectCanvasPattern = {},
                    onSelectDocumentSize = {},
                    onToggleCompactBars = {},
                    onToggleSnap = {},
                    onSelectSymmetry = {},
                    onUpdateUiCustomization = {},
                    onUpdateSoundSettings = {},
                    onOpenColorMixer = {},
                    onTestSound = {},
                    onShowOnboarding = {},
                    appVersion = "test",
                    onCheckForUpdates = {},
                    onHapticTap = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Tune the workspace to match your flow.").assertIsDisplayed()
    }

    @Test
    fun layersSheetUsesTheSharedStudioHeader() {
        composeRule.setContent {
            EvoTheme {
                LayersSheet(
                    layers = emptyList(),
                    activeLayerId = 0L,
                    documentSize = IntSize(512, 512),
                    onSelectLayer = {},
                    onToggleVisible = { _, _ -> },
                    onSetOpacity = { _, _ -> },
                    onSetBlendMode = { _, _ -> },
                    onMoveLayer = { _, _ -> },
                    onDuplicateLayer = {},
                    onRemoveLayer = {},
                    onAddLayer = {},
                    onHapticTap = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Keep artwork organized and in control.").assertIsDisplayed()
    }

    @Test
    fun exportSheetUsesTheSharedStudioHeader() {
        composeRule.setContent {
            EvoTheme {
                ExportImportSheet(
                    hasBackgroundBitmap = false,
                    backgroundImageAlpha = 1f,
                    onSavePngGallery = {},
                    onSharePng = {},
                    onExportPngAs = {},
                    onExportJpegAs = {},
                    onExportSvg = {},
                    onExportPdf = {},
                    onExportPsd = {},
                    onExportGif = {},
                    onExportProjectJson = {},
                    onShareProject = {},
                    onImportProjectJson = {},
                    onImportBackgroundImage = {},
                    onBackgroundAlphaChange = {},
                    onRemoveBackgroundImage = {},
                    onHapticTap = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Save, share, or bring work into the canvas.").assertIsDisplayed()
    }

    @Test
    fun settingsTabsStayVisibleWhileTheSelectedSectionScrolls() {
        composeRule.setContent {
            EvoTheme {
                CustomizeUiSheet(
                    uiCustomization = UiCustomization(),
                    soundSettings = SoundAndTouchSettings(),
                    documentSize = IntSize(1080, 1920),
                    onSelectTheme = {},
                    onSelectFont = {},
                    onToggleCustomAccent = {},
                    onSelectAccentColor = {},
                    onSelectCanvasBg = {},
                    onSelectCanvasPattern = {},
                    onSelectDocumentSize = {},
                    onToggleCompactBars = {},
                    onToggleSnap = {},
                    onSelectSymmetry = {},
                    onUpdateUiCustomization = {},
                    onUpdateSoundSettings = {},
                    onOpenColorMixer = {},
                    onTestSound = {},
                    onShowOnboarding = {},
                    appVersion = "test",
                    onCheckForUpdates = {},
                    onHapticTap = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings-tabs").assertIsDisplayed()
        composeRule.onNodeWithTag("settings-content").performTouchInput { swipeUp() }
        composeRule.onNodeWithTag("settings-tabs").assertIsDisplayed()
        composeRule.onNodeWithText("Canvas").performClick()
        composeRule.onNodeWithTag("settings-tabs").assertIsDisplayed()
    }

}
