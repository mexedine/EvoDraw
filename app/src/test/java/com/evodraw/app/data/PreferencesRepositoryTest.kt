package com.evodraw.app.data

import android.app.Application
import android.content.Context
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.EvoFontOption
import com.evodraw.app.model.EvoThemePreset
import com.evodraw.app.model.UiCustomization
import com.evodraw.app.model.WorkspaceQuickAction
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PreferencesRepositoryTest {

    private lateinit var app: Application
    private lateinit var repo: PreferencesRepository

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        repo = PreferencesRepository(app)
    }

    private fun rawPrefs() =
        app.getSharedPreferences("evodraw_prefs", Context.MODE_PRIVATE)

    @Test
    fun uiCustomizationRoundTrip() {
        val custom = UiCustomization(
            themePreset = EvoThemePreset.EMBER,
            fontOption = EvoFontOption.MONO,
            useCustomAccent = true,
            customAccentArgb = 0xFF00E5FFL,
            canvasBackgroundArgb = 0xFF090812L,
            canvasPattern = CanvasPattern.DOT_GRID,
            compactFloatingBars = true,
            largeTouchTargets = true,
            textScale = 1.1f,
            guideSpacingPx = 24f,
            onionSkinEnabled = true,
            onionSkinOpacity = 0.6f
        )
        repo.saveUiCustomization(custom)
        assertEquals(custom, repo.loadUiCustomization())
    }

    @Test
    fun documentSizeRoundTripAndClamping() {
        repo.saveDocumentSize(2480, 3508)
        assertEquals(IntSize(2480, 3508), repo.loadDocumentSize())

        repo.saveDocumentSize(10, 99_999)
        assertEquals(IntSize(64, 8192), repo.loadDocumentSize())
    }

    @Test
    fun corruptedEnumFallsBackToDefault() {
        rawPrefs().edit().putString("theme_preset", "NOPE").commit()
        assertEquals(EvoThemePreset.STUDIO_LIGHT, repo.loadUiCustomization().themePreset)
    }

    @Test
    fun volumeIsClampedOnLoad() {
        rawPrefs().edit().putFloat("sound_volume", 7f).commit()
        assertEquals(1f, repo.loadSoundAndTouchSettings().soundVolume, 0.001f)
    }

    @Test
    fun recentColorsRoundTripAndGarbageFallback() {
        repo.saveRecentColors(listOf(0xFF000000L, 0xFFFFFFFFL))
        assertEquals(listOf(0xFF000000L, 0xFFFFFFFFL), repo.loadRecentColors())

        rawPrefs().edit().putString("recent_colors", "garbage").commit()
        assertEquals(PreferencesRepository.DEFAULT_SWATCHES, repo.loadRecentColors())
    }
    @Test
    fun favoriteColorsRoundTripDeduplicatesAndCapsAtTwentyFour() {
        val colors = (0L until 30L).toList()
        repo.saveFavoriteColors(colors + 4L)
        assertEquals((0L until 24L).toList(), repo.loadFavoriteColors())

        rawPrefs().edit().putString("favorite_colors", "12,garbage,12,,18").commit()
        assertEquals(listOf(12L, 18L), repo.loadFavoriteColors())
    }

    @Test
    fun favoriteBrushesRoundTripDeduplicatesAndIgnoresBlankEntries() {
        val ids = (0 until 30).map { "brush-$it" }
        repo.saveFavoriteBrushes(ids + "brush-4" + "")
        assertEquals(ids.take(24), repo.loadFavoriteBrushes())

        rawPrefs().edit().putString("favorite_brushes", "ink, ,ink,marker").commit()
        assertEquals(listOf("ink", "marker"), repo.loadFavoriteBrushes())
    }

    @Test
    fun quickAccessActionsRoundTripAndInvalidValuesFallBack() {
        val actions = listOf(WorkspaceQuickAction.COLOR, WorkspaceQuickAction.FIT_CANVAS, WorkspaceQuickAction.UNDO)
        repo.saveUiCustomization(UiCustomization(quickAccessActions = actions))
        assertEquals(actions, repo.loadUiCustomization().quickAccessActions)
        rawPrefs().edit().putString("quick_access_actions", "UNKNOWN,COLOR").commit()
        assertEquals(UiCustomization().quickAccessActions, repo.loadUiCustomization().quickAccessActions)
    }
}
