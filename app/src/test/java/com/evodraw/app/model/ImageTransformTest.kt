package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageTransformTest {

    @Test
    fun identityIsRecognised() {
        assertTrue(ImageTransform.IDENTITY.isIdentity)
        assertFalse(ImageTransform.IDENTITY.translated(10f, 0f).isIdentity)
    }

    @Test
    fun translationAccumulatesAndIsClamped() {
        val moved = ImageTransform().translated(120f, -40f).translated(-20f, 10f)
        assertEquals(100f, moved.offsetX, 0.001f)
        assertEquals(-30f, moved.offsetY, 0.001f)

        val extreme = ImageTransform().translated(1e9f, -1e9f)
        assertEquals(ImageTransform.MAX_OFFSET, extreme.offsetX, 0.001f)
        assertEquals(-ImageTransform.MAX_OFFSET, extreme.offsetY, 0.001f)
    }

    @Test
    fun scaleIsClampedToTheSupportedRange() {
        assertEquals(ImageTransform.MIN_SCALE, ImageTransform().scaledBy(0.0001f).scale, 0.001f)
        assertEquals(ImageTransform.MAX_SCALE, ImageTransform().scaledBy(1000f).scale, 0.001f)
    }

    @Test
    fun rotationWrapsIntoASignedAngle() {
        assertEquals(-90f, ImageTransform().rotatedBy(270f).rotationDeg, 0.001f)
        assertEquals(45f, ImageTransform().rotatedBy(-315f).rotationDeg, 0.001f)
    }
}
