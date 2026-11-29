package pl.trashcam.core

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Sprawdza, że skalowanie w aplikacji daje dokładnie te same piksele co
 * `PIL.Image.resize(size, Image.BILINEAR)` użyte w notebooku do treningu.
 *
 * Wartości oczekiwane (CRC32 bajtów RGB wyniku) policzone w Pythonie (Pillow 12.3)
 * dla tych samych deterministycznych obrazów (generator LCG / gradient), np.:
 *   out = img.resize((224, 224), Image.BILINEAR); zlib.crc32(out.tobytes())
 */
class PilBilinearResizerTest {

    private class Case(
        val kind: String,
        val w: Int, val h: Int,
        val outW: Int, val outH: Int,
        val seed: Int,
        val crc: Long,
        val firstBytes: IntArray,
    )

    private val cases = listOf(
        Case("noise", 37, 29, 11, 13, 1, 0x9CDB595CL, intArrayOf(132, 116, 148, 137, 103, 138)),
        Case("noise", 13, 7, 30, 20, 2, 0x2200800FL, intArrayOf(140, 33, 255, 136, 64, 249)),
        Case("noise", 640, 480, 224, 224, 3, 0xDB6FD41CL, intArrayOf(120, 134, 119, 108, 97, 141)),
        Case("gradient", 480, 480, 224, 224, 0, 0xEF57D0E4L, intArrayOf(0, 0, 12, 1, 0, 25)),
        Case("noise", 224, 300, 224, 224, 4, 0xB17D55BCL, intArrayOf(34, 120, 199, 97, 65, 125)),
        Case("noise", 300, 224, 224, 224, 5, 0x5758E349L, intArrayOf(196, 70, 116, 159, 162, 84)),
        Case("noise", 224, 224, 224, 224, 6, 0x41F4380DL, intArrayOf(166, 171, 246, 140, 114, 73)),
        Case("noise", 512, 384, 224, 224, 7, 0x91DCFA33L, intArrayOf(125, 77, 83, 115, 119, 94)),
        Case("noise", 1000, 997, 224, 224, 8, 0x0B03CC37L, intArrayOf(112, 132, 119, 125, 126, 110)),
        Case("noise", 5, 3, 224, 224, 9, 0x9F91994AL, intArrayOf(248, 147, 111, 248, 147, 111)),
        Case("noise", 361, 361, 224, 224, 10, 0xA02CD4BEL, intArrayOf(182, 96, 177, 150, 142, 124)),
    )

    @Test
    fun matchesPillowBilinearBitForBit() {
        for (c in cases) {
            val src = if (c.kind == "noise") lcgImage(c.w, c.h, c.seed) else gradientImage(c.w, c.h)
            val out = PilBilinearResizer(c.outW, c.outH).resize(src, c.w, c.h)
            val bytes = rgbBytes(out, c.outW * c.outH)
            val label = "${c.kind} ${c.w}x${c.h} -> ${c.outW}x${c.outH}"
            assertArrayEquals(label, c.firstBytes, IntArray(6) { bytes[it].toInt() and 0xFF })
            val crc = CRC32().apply { update(bytes) }.value
            assertEquals(label, c.crc, crc)
        }
    }

    @Test
    fun reusedResizerHandlesChangingInputSize() {
        val resizer = PilBilinearResizer(224, 224)
        for (c in cases.filter { it.outW == 224 && it.outH == 224 }) {
            val src = if (c.kind == "noise") lcgImage(c.w, c.h, c.seed) else gradientImage(c.w, c.h)
            val crc = CRC32().apply { update(rgbBytes(resizer.resize(src, c.w, c.h), 224 * 224)) }.value
            assertEquals("${c.w}x${c.h}", c.crc, crc)
        }
    }

    @Test
    fun alphaChannelIsIgnored() {
        val src = lcgImage(40, 30, 3)
        val opaque = PilBilinearResizer(16, 16).resize(src, 40, 30).copyOf()
        val withAlpha = IntArray(src.size) { src[it] and 0x00FFFFFF }
        val out = PilBilinearResizer(16, 16).resize(withAlpha, 40, 30)
        assertArrayEquals(opaque, out)
    }

    @Test
    fun modelInputIsNhwcRgb0to255() {
        val rgb = intArrayOf(0x0A141E, 0xFF8001)
        val buf = ByteBuffer.allocateDirect(4 * 6).order(ByteOrder.nativeOrder()).asFloatBuffer()
        PilBilinearResizer.writeModelInput(rgb, 2, 1, buf)
        assertEquals(0, buf.position())
        assertArrayEquals(floatArrayOf(10f, 20f, 30f, 255f, 128f, 1f), FloatArray(6) { buf.get(it) }, 0f)
    }

    companion object {
        /** Ten sam generator co w skrypcie Pythona: kolejne bajty R, G, B wiersz po wierszu. */
        fun lcgImage(w: Int, h: Int, seed: Int): IntArray {
            var s = seed.toLong() and 0x7fffffffL
            fun next(): Int {
                s = (s * 1103515245L + 12345L) and 0x7fffffffL
                return ((s shr 16) and 0xFF).toInt()
            }
            return IntArray(w * h) {
                val r = next()
                val g = next()
                val b = next()
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        fun gradientImage(w: Int, h: Int): IntArray = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            val r = x * 255 / maxOf(1, w - 1)
            val g = y * 255 / maxOf(1, h - 1)
            val b = (x + y) * 7 % 256
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        fun rgbBytes(rgb: IntArray, n: Int): ByteArray {
            val out = ByteArray(n * 3)
            for (i in 0 until n) {
                out[3 * i] = ((rgb[i] ushr 16) and 0xFF).toByte()
                out[3 * i + 1] = ((rgb[i] ushr 8) and 0xFF).toByte()
                out[3 * i + 2] = (rgb[i] and 0xFF).toByte()
            }
            return out
        }
    }
}
