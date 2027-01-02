package com.evodraw.app.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.evodraw.app.data.AutoSaveRepository
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.DrawMode
import com.evodraw.app.ui.theme.EvoTheme
import com.evodraw.app.viewmodel.DrawingViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Headless UI tests for the workspace tool rail.
 *
 * Window size matches a 1122x2000 px phone (xhdpi), where the rail used to be stretched over the
 * whole canvas by the separator inside it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w561dp-h1000dp-xhdpi")
class ToolRailLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var viewModel: DrawingViewModel

    @Before
    fun setUp() {
        val app: Application = ApplicationProvider.getApplicationContext()
        AutoSaveRepository(app).clear()
        viewModel = DrawingViewModel(app)
        viewModel.updateCanvasSize(IntSize(1080, 1920))
        viewModel.hideHome()
        viewModel.dismissOnboarding()
    }

    private fun setScreen() {
        composeRule.setContent {
            EvoTheme { DrawingScreen(viewModel = viewModel) }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun theRailStaysANarrowStripOnTheLeft() {
        setScreen()

        val brush = composeRule.onNodeWithContentDescription("Brush").getUnclippedBoundsInRoot()
        val symmetry = composeRule
            .onNodeWithContentDescription("Symmetry", substring = true)
            .getUnclippedBoundsInRoot()

        // A Material3 HorizontalDivider adds fillMaxWidth() internally. Inside this content-sized
        // column that stretched the rail across the whole screen (shipped in v2.0.0-alpha.2), so it
        // covered the canvas and the tools appeared centred.
        assertTrue("the rail must hug the left edge, but starts at ${brush.left}", brush.left < 40.dp)
        assertTrue("the rail must stay one icon wide, but ends at ${brush.right}", brush.right < 96.dp)
        assertTrue(
            "every tool sits in the same narrow column (symmetry starts at ${symmetry.left})",
            symmetry.left - brush.left < 1.dp
        )
    }

    @Test
    fun theRailShowsEveryToolAndLeavesTheCanvasVisible() {
        setScreen()

        listOf("Brush", "Eraser", "Fill", "Eyedropper", "Text").forEach { tool ->
            composeRule.onNodeWithContentDescription(tool).assertIsDisplayed()
        }
        composeRule.onNodeWithContentDescription("Lasso", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Shapes").assertIsDisplayed()

        // The canvas sits behind the chrome; the rail may only cover the leftmost sliver of it.
        val canvas = composeRule
            .onNodeWithContentDescription("Draw mode", substring = true)
            .getUnclippedBoundsInRoot()
        val brush = composeRule.onNodeWithContentDescription("Brush").getUnclippedBoundsInRoot()
        assertTrue("the rail overlaps the canvas centre", brush.right < (canvas.left + canvas.right) / 2)
    }

    @Test
    fun tappingAToolSwitchesTheDrawModeAndTappingItAgainReturnsToDraw() {
        setScreen()

        composeRule.onNodeWithContentDescription("Fill").performClick()
        composeRule.waitForIdle()
        assertEquals(DrawMode.FILL, viewModel.uiState.value.drawMode)

        composeRule.onNodeWithContentDescription("Fill").performClick()
        composeRule.waitForIdle()
        assertEquals(DrawMode.DRAW, viewModel.uiState.value.drawMode)
    }

    @Test
    fun tappingTheEraserSelectsTheEraserBrushAndTheBrushRestoresThePreviousOne() {
        setScreen()

        composeRule.onNodeWithContentDescription("Eraser").performClick()
        composeRule.waitForIdle()
        assertEquals(BrushType.ERASER, viewModel.uiState.value.selectedBrush)

        composeRule.onNodeWithContentDescription("Brush").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.uiState.value.selectedBrush != BrushType.ERASER)
    }
    @Test
    fun theDocumentBoundaryOverlayIsPresentWithTheDrawingWorkspace() {
        setScreen()

        composeRule.onNodeWithTag("document-boundary", useUnmergedTree = true).assertIsDisplayed()
    }

}
