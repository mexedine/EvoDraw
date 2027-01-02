package com.evodraw.app.ui

import com.evodraw.app.model.brush.BrushCategory
import com.evodraw.app.model.brush.BrushSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushStudioLibraryTest {
    private val brushes = listOf(
        BrushSpec(
            id = "ink-velvet",
            name = "Velvet Ink",
            category = BrushCategory.INK,
            tags = listOf("smooth", "line")
        ),
        BrushSpec(
            id = "charcoal-grain",
            name = "Dry Charcoal",
            category = BrushCategory.CHARCOAL,
            tags = listOf("grainy", "rough")
        )
    )

    @Test
    fun searchMatchesBrushNamesAndTagsWithoutCaseSensitivity() {
        assertEquals(listOf("ink-velvet"), filterBrushLibrary(brushes, "VELVET", null).map { it.id })
        assertEquals(listOf("charcoal-grain"), filterBrushLibrary(brushes, "grainy", null).map { it.id })
    }

    @Test
    fun categoryFilterCombinesWithSearch() {
        assertEquals(
            listOf("charcoal-grain"),
            filterBrushLibrary(brushes, "dry", BrushCategory.CHARCOAL).map { it.id }
        )
        assertTrue(filterBrushLibrary(brushes, "dry", BrushCategory.INK).isEmpty())
    }

    @Test
    fun emptySearchReturnsEveryBrushInTheSelectedCategory() {
        assertEquals(
            listOf("charcoal-grain"),
            filterBrushLibrary(brushes, "", BrushCategory.CHARCOAL).map { it.id }
        )
    }
}
