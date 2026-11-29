package pl.trashcam.core

import java.nio.FloatBuffer
import kotlin.math.ceil

/**
 * Zmiana rozmiaru obrazu RGB identyczna (bit w bit) z `PIL.Image.resize(size, Image.BILINEAR)`.
 *
 * Tak skaluje zdjęcia notebook (`resize_image(..., "stretch")`), więc aplikacja używa tego samego
 * algorytmu zamiast np. Bitmap.createScaledBitmap.
 *
 * Port funkcji z Pillow `src/libImaging/Resample.c`: filtr trójkątny z podporą skalowaną
 * przy zmniejszaniu (antyaliasing), dwa przebiegi (najpierw poziomy, potem pionowy),
 * współczynniki w arytmetyce stałoprzecinkowej (PRECISION_BITS = 22), wynik pośredni
 * zaokrąglany do 8 bitów tak jak w Pillow.
 *
 * Wejście: piksele ARGB (`0xAARRGGBB`, kanał alfa jest ignorowany).
 * Wyjście: piksele RGB (`0x00RRGGBB`), `outWidth * outHeight` elementów, wiersz po wierszu.
 *
 * Klasa trzyma bufory i współczynniki między wywołaniami (jedna klatka = brak alokacji),
 * dlatego nie jest bezpieczna wielowątkowo: jedna instancja na wątek analizy.
 */
class PilBilinearResizer(val outWidth: Int, val outHeight: Int) {

    init {
        require(outWidth > 0 && outHeight > 0) { "Rozmiar wyjścia musi być dodatni" }
    }

    private class Coeffs(val inSize: Int, val ksize: Int, val bounds: IntArray, val kernel: IntArray)

    private var horizontal: Coeffs? = null
    private var vertical: Coeffs? = null
    private var temp = IntArray(0)

    /** Wynik ostatniego wywołania [resize] (RGB, `outWidth * outHeight`). */
    val output = IntArray(outWidth * outHeight)

    fun resize(src: IntArray, srcWidth: Int, srcHeight: Int): IntArray {
        require(srcWidth > 0 && srcHeight > 0) { "Pusty obraz wejściowy" }
        require(src.size >= srcWidth * srcHeight) { "Za mało pikseli wejściowych" }

        // Pillow: need_horizontal = xsize != imIn->xsize || box[0] || box[2] != xsize (box = cały obraz)
        val needHorizontal = outWidth != srcWidth
        val needVertical = outHeight != srcHeight

        if (!needHorizontal && !needVertical) {
            for (i in 0 until srcWidth * srcHeight) output[i] = src[i] and 0xFFFFFF
            return output
        }

        val h = coeffs(horizontal, srcWidth, outWidth).also { horizontal = it }
        val v = coeffs(vertical, srcHeight, outHeight).also { vertical = it }

        // Pierwszy i ostatni wiersz źródła potrzebny w przebiegu pionowym.
        val yFirst = v.bounds[0]
        val yLast = v.bounds[outHeight * 2 - 2] + v.bounds[outHeight * 2 - 1]

        if (needHorizontal) {
            val rows = yLast - yFirst
            if (temp.size < outWidth * rows) temp = IntArray(outWidth * rows)
            horizontalPass(src, srcWidth, yFirst, rows, h, temp)
            if (needVertical) {
                verticalPass(temp, outWidth, rowOffset = yFirst, v, output)
            } else {
                System.arraycopy(temp, 0, output, 0, outWidth * outHeight)
            }
        } else {
            // tylko przebieg pionowy, bezpośrednio na źródle (szerokość bez zmian)
            verticalPass(src, srcWidth, rowOffset = 0, v, output)
        }
        return output
    }

    private fun horizontalPass(src: IntArray, srcWidth: Int, firstRow: Int, rows: Int, c: Coeffs, dst: IntArray) {
        val k = c.kernel
        val ksize = c.ksize
        for (yy in 0 until rows) {
            val rowStart = (yy + firstRow) * srcWidth
            val outRow = yy * outWidth
            for (xx in 0 until outWidth) {
                val xmin = c.bounds[xx * 2]
                val xmax = c.bounds[xx * 2 + 1]
                val kOff = xx * ksize
                var ss0 = HALF
                var ss1 = HALF
                var ss2 = HALF
                for (x in 0 until xmax) {
                    val p = src[rowStart + x + xmin]
                    val w = k[kOff + x]
                    ss0 += ((p ushr 16) and 0xFF) * w
                    ss1 += ((p ushr 8) and 0xFF) * w
                    ss2 += (p and 0xFF) * w
                }
                dst[outRow + xx] = (clip8(ss0) shl 16) or (clip8(ss1) shl 8) or clip8(ss2)
            }
        }
    }

    /**
     * Przebieg pionowy. `rowOffset` to numer pierwszego wiersza źródła zapisanego w `src`
     * (w Pillow: przesunięcie `bounds_vert[i*2] -= ybox_first` po przebiegu poziomym).
     */
    private fun verticalPass(
        src: IntArray,
        width: Int,
        rowOffset: Int,
        c: Coeffs,
        dst: IntArray,
    ) {
        val k = c.kernel
        val ksize = c.ksize
        for (yy in 0 until outHeight) {
            val ymin = c.bounds[yy * 2] - rowOffset
            val ymax = c.bounds[yy * 2 + 1]
            val kOff = yy * ksize
            val outRow = yy * width
            for (xx in 0 until width) {
                var ss0 = HALF
                var ss1 = HALF
                var ss2 = HALF
                for (y in 0 until ymax) {
                    val p = src[(y + ymin) * width + xx] // bajt alfa (ARGB) jest pomijany przy wyciąganiu kanałów
                    val w = k[kOff + y]
                    ss0 += ((p ushr 16) and 0xFF) * w
                    ss1 += ((p ushr 8) and 0xFF) * w
                    ss2 += (p and 0xFF) * w
                }
                dst[outRow + xx] = (clip8(ss0) shl 16) or (clip8(ss1) shl 8) or clip8(ss2)
            }
        }
    }

    private fun coeffs(cached: Coeffs?, inSize: Int, outSize: Int): Coeffs =
        if (cached != null && cached.inSize == inSize) cached else precompute(inSize, outSize)

    companion object {
        private const val PRECISION_BITS = 32 - 8 - 2
        private const val HALF = 1 shl (PRECISION_BITS - 1)
        private const val SUPPORT = 1.0 // filtr BILINEAR w Pillow

        private fun bilinear(x0: Double): Double {
            val x = if (x0 < 0.0) -x0 else x0
            return if (x < 1.0) 1.0 - x else 0.0
        }

        private fun clip8(v: Int): Int {
            val s = v shr PRECISION_BITS
            return if (s < 0) 0 else if (s > 255) 255 else s
        }

        /** `precompute_coeffs` + `normalize_coeffs_8bpc` z Pillow, dla box = (0, inSize). */
        private fun precompute(inSize: Int, outSize: Int): Coeffs {
            val scale = inSize.toDouble() / outSize
            val filterScale = if (scale < 1.0) 1.0 else scale
            val support = SUPPORT * filterScale
            val ksize = ceil(support).toInt() * 2 + 1
            val bounds = IntArray(outSize * 2)
            val pre = DoubleArray(outSize * ksize)
            val ss = 1.0 / filterScale
            for (xx in 0 until outSize) {
                val center = 0.0 + (xx + 0.5) * scale
                var xmin = (center - support + 0.5).toInt()
                if (xmin < 0) xmin = 0
                var xmax = (center + support + 0.5).toInt()
                if (xmax > inSize) xmax = inSize
                xmax -= xmin
                val off = xx * ksize
                var ww = 0.0
                for (x in 0 until xmax) {
                    val w = bilinear(((x + xmin) - center + 0.5) * ss)
                    pre[off + x] = w
                    ww += w
                }
                for (x in 0 until xmax) {
                    if (ww != 0.0) pre[off + x] = pre[off + x] / ww
                }
                bounds[xx * 2] = xmin
                bounds[xx * 2 + 1] = xmax
            }
            val one = (1 shl PRECISION_BITS).toDouble()
            val kernel = IntArray(pre.size) { i ->
                val w = pre[i]
                if (w < 0) (-0.5 + w * one).toInt() else (0.5 + w * one).toInt()
            }
            return Coeffs(inSize, ksize, bounds, kernel)
        }

        /**
         * Zapis pikseli RGB jako wejście modelu: float32 `[1, H, W, 3]` (NHWC), wartości 0-255
         * bez dzielenia, bo normalizacja ImageNet jest wewnątrz modelu.
         * Zapis absolutny (`put(index, v)`), więc pozycja bufora zostaje na 0.
         */
        fun writeModelInput(rgb: IntArray, width: Int, height: Int, dst: FloatBuffer) {
            val n = width * height
            require(dst.capacity() >= n * 3) { "Bufor wejścia modelu jest za mały" }
            var j = 0
            for (i in 0 until n) {
                val p = rgb[i]
                dst.put(j, ((p ushr 16) and 0xFF).toFloat())
                dst.put(j + 1, ((p ushr 8) and 0xFF).toFloat())
                dst.put(j + 2, (p and 0xFF).toFloat())
                j += 3
            }
        }
    }
}
