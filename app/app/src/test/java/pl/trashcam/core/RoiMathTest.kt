package pl.trashcam.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoiMathTest {

    /** Pełny obrót bufora zgodnie z definicją ImageInfo.getRotationDegrees (obrót w prawo). */
    private fun rotateFull(src: IntArray, w: Int, h: Int, rotation: Int): Triple<IntArray, Int, Int> = when (rotation) {
        90 -> Triple(IntArray(w * h) { i -> val ux = i % h; val uy = i / h; src[(h - 1 - ux) * w + uy] }, h, w)
        180 -> Triple(IntArray(w * h) { i -> src[w * h - 1 - i] }, w, h)
        270 -> Triple(IntArray(w * h) { i -> val ux = i % h; val uy = i / h; src[ux * w + (w - 1 - uy)] }, h, w)
        else -> Triple(src.copyOf(), w, h)
    }

    private fun crop(src: IntArray, w: Int, r: IntBox) =
        IntArray(r.width * r.height) { i -> src[(r.top + i / r.width) * w + r.left + i % r.width] }

    @Test
    fun rotation90MovesTopLeftToTopRight() {
        // bufor 3x2: [a b c / d e f] -> po obrocie w prawo 2x3: [d a / e b / f c]
        val src = intArrayOf(1, 2, 3, 4, 5, 6)
        val dst = IntArray(6)
        RoiMath.rotateToUpright(src, 3, 2, 90, dst)
        assertArrayEquals(intArrayOf(4, 1, 5, 2, 6, 3), dst)
    }

    @Test
    fun cuttingFromBufferThenRotatingEqualsCuttingRotatedImage() {
        val bw = 17
        val bh = 11
        val buffer = IntArray(bw * bh) { it * 31 + 7 }
        val roi = IntBox(2, 3, 9, 10) // we współrzędnych pionowych
        for (rotation in intArrayOf(0, 90, 180, 270)) {
            val geo = FrameGeometry(bw, bh, rotation)
            val (full, uw, uh) = rotateFull(buffer, bw, bh, rotation)
            assertEquals(geo.uprightWidth, uw)
            assertEquals(geo.uprightHeight, uh)
            val r = if (roi.right <= uw && roi.bottom <= uh) roi else IntBox(1, 1, 6, 6)
            val expected = crop(full, uw, r)

            val b = geo.uprightToBuffer(r)
            val block = crop(buffer, bw, b)
            val actual = IntArray(block.size)
            RoiMath.rotateToUpright(block, b.width, b.height, geo.rotation, actual)
            assertArrayEquals("obrót $rotation", expected, actual)
            assertEquals("powrót $rotation", r, geo.bufferToUpright(b))
        }
    }

    @Test
    fun visibleRegionWithViewportCropIsTheRotatedCrop() {
        // klatka 640x480 obrócona o 90 -> 480x640; ViewPort przyciął ją do proporcji widoku 1080x1350 (0.8)
        val geo = FrameGeometry(640, 480, 90)
        val crop = IntBox(20, 0, 620, 480) // w buforze: 600x480 -> pionowo 480x600 = 0.8
        val vis = RoiMath.visibleRegion(geo, crop, 1080f / 1350f)
        assertEquals(Box(0f, 20f, 480f, 620f), vis)
    }

    @Test
    fun visibleRegionWithoutViewportReproducesFillCenter() {
        val geo = FrameGeometry(640, 480, 90) // pionowo 480x640 (0.75)
        val vis = RoiMath.visibleRegion(geo, IntBox(0, 0, 640, 480), 1f) // kwadratowy widok
        assertEquals(Box(0f, 80f, 480f, 560f), vis)
    }

    @Test
    fun scanSquareIsCenteredAndSameOnScreenAndInFrame() {
        // ekran 1080 x 1350 i widoczna część klatki 480 x 600 (te same proporcje 0.8)
        val onScreen = RoiMath.scanSquare(Box(0f, 0f, 1080f, 1350f))
        val inFrame = RoiMath.scanSquare(Box(0f, 20f, 480f, 620f))
        assertEquals(0.7f * 1080f, onScreen.width, 1e-3f)
        assertEquals(onScreen.width, onScreen.height, 1e-3f)
        assertEquals(540f, onScreen.centerX, 1e-3f)
        assertEquals(675f, onScreen.centerY, 1e-3f)
        // ten sam kwadrat w ułamkach widoku
        assertEquals(onScreen.left / 1080f, inFrame.left / 480f, 1e-6f)
        assertEquals(onScreen.top / 1350f, (inFrame.top - 20f) / 600f, 1e-6f)
        assertEquals(onScreen.width / 1080f, inFrame.width / 480f, 1e-6f)
    }

    @Test
    fun pixelSquareIsSquareAndInsideImage() {
        val px = RoiMath.toPixelSquare(Box(-10.4f, 590.2f, 101.3f, 702.1f), 480, 640)
        assertEquals(px.width, px.height)
        assertTrue(px.left >= 0 && px.top >= 0 && px.right <= 480 && px.bottom <= 640)
        val big = RoiMath.toPixelSquare(Box(-100f, -100f, 900f, 900f), 480, 640)
        assertEquals(IntBox(0, 0, 480, 480).width, big.width)
    }
}
