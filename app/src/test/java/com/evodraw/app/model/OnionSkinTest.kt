package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnionSkinTest {

    private fun layer(id: Long, visible: Boolean = true) = Layer(id = id, visible = visible)

    @Test
    fun ghostIsTheLayerDirectlyBelowActive() {
        val layers = listOf(layer(1), layer(2), layer(3))
        assertEquals(2L, onionGhostLayer(layers, activeLayerId = 3L)?.id)
        assertEquals(1L, onionGhostLayer(layers, activeLayerId = 2L)?.id)
    }

    @Test
    fun noGhostOnBottomLayerOrUnknownActive() {
        val layers = listOf(layer(1), layer(2))
        assertNull(onionGhostLayer(layers, activeLayerId = 1L))
        assertNull(onionGhostLayer(layers, activeLayerId = 99L))
        assertNull(onionGhostLayer(emptyList(), activeLayerId = 1L))
    }

    @Test
    fun hiddenLayerBelowIsNotUsedAsGhost() {
        val layers = listOf(layer(1, visible = false), layer(2))
        assertNull(onionGhostLayer(layers, activeLayerId = 2L))
    }
}
