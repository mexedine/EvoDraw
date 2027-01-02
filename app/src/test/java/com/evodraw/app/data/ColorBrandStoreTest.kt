package com.evodraw.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ColorBrandStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun store() = ColorBrandStore.forDirectory(temp.root)

    @Test
    fun savedBrandsComeBackWithTheirColours() {
        val store = store()
        val saved = store.save(ColorBrand(id = "brand.mine", name = "My inks", colors = listOf(0xFF112233L, 0xFF445566L)))
        assertEquals("brand.mine", saved.id)

        val loaded = store.list()
        assertEquals(1, loaded.size)
        assertEquals("My inks", loaded[0].name)
        assertEquals(listOf(0xFF112233L, 0xFF445566L), loaded[0].colors)
    }

    @Test
    fun brandsAreListedAlphabetically() {
        val store = store()
        store.save(ColorBrand(id = "brand.b", name = "Zebra", colors = listOf(0xFF000000L)))
        store.save(ColorBrand(id = "brand.a", name = "Amber", colors = listOf(0xFFFFFFFFL)))
        assertEquals(listOf("Amber", "Zebra"), store.list().map { it.name })
    }

    @Test
    fun savingTwiceReplacesInsteadOfDuplicating() {
        val store = store()
        store.save(ColorBrand(id = "brand.x", name = "One", colors = listOf(0xFF000000L)))
        store.save(ColorBrand(id = "brand.x", name = "Two", colors = listOf(0xFFFFFFFFL)))
        val list = store.list()
        assertEquals(1, list.size)
        assertEquals("Two", list[0].name)
    }

    @Test
    fun deletingRemovesTheFile() {
        val store = store()
        store.save(ColorBrand(id = "brand.gone", name = "Temp", colors = listOf(0xFF000000L)))
        assertTrue(store.delete("brand.gone"))
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun sanitizingDropsDuplicatesCapsSizeAndFixesNames() {
        val brand = ColorBrand(
            id = "brand.raw",
            name = "   ",
            colors = List(40) { 0xFF00FF00L } + 0xFF000000L
        ).sanitized()
        assertEquals("Untitled brand", brand.name)
        assertEquals(2, brand.colors.size)
    }

    @Test
    fun corruptFilesAreSkippedInsteadOfCrashing() {
        val store = store()
        store.save(ColorBrand(id = "brand.ok", name = "Fine", colors = listOf(0xFF000000L)))
        val junk = store.fileFor("brand.junk")
        junk.writeText("{not json at all")
        val list = store.list()
        assertEquals(listOf("Fine"), list.map { it.name })
    }

    @Test
    fun jsonRoundTripsAndRejectsGarbage() {
        val brand = ColorBrand(id = "brand.json", name = "Round", colors = listOf(0xFF010203L, 0xFF040506L), createdMs = 42L)
        val back = ColorBrand.fromJson(brand.toJson().toString())
        assertEquals(brand, back)
        assertNull(ColorBrand.fromJson("<<<"))
    }

    @Test
    fun defaultBrandsHaveDistinctIdsAndColours() {
        val defaults = ColorBrandStore.defaultBrands()
        assertEquals(defaults.size, defaults.map { it.id }.toSet().size)
        assertTrue(defaults.all { it.colors.isNotEmpty() })
    }
}
