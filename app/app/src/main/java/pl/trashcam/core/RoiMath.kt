package pl.trashcam.core

import kotlin.math.min
import kotlin.math.roundToInt

/** Prostokąt (piksele obrazu albo współrzędne znormalizowane 0..1). */
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    companion object {
        fun ofCenter(cx: Float, cy: Float, width: Float, height: Float) =
            Box(cx - width / 2f, cy - height / 2f, cx + width / 2f, cy + height / 2f)
    }
}

/** Prostokąt w pełnych pikselach, prawa i dolna krawędź wyłączne (jak android.graphics.Rect). */
data class IntBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    fun toBox() = Box(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

    fun clampTo(width: Int, height: Int) = IntBox(
        left.coerceIn(0, width), top.coerceIn(0, height),
        right.coerceIn(0, width), bottom.coerceIn(0, height),
    )
}

/**
 * Geometria klatki z ImageAnalysis. Bufor ma wymiary [bufferWidth] x [bufferHeight]
 * w orientacji sensora, a [rotation] (0/90/180/270) to obrót zgodny z ruchem wskazówek
 * zegara, po którym obraz stoi "pionowo", tak jak na ekranie (ImageInfo.getRotationDegrees).
 * Współrzędne "pionowe" (upright) to współrzędne obrazu po tym obrocie.
 */
class FrameGeometry(val bufferWidth: Int, val bufferHeight: Int, rotationDegrees: Int) {
    val rotation: Int = ((rotationDegrees % 360) + 360) % 360

    init {
        require(rotation % 90 == 0) { "Nieobsługiwany obrót: $rotationDegrees" }
    }

    private val swapped = rotation == 90 || rotation == 270
    val uprightWidth: Int = if (swapped) bufferHeight else bufferWidth
    val uprightHeight: Int = if (swapped) bufferWidth else bufferHeight

    /** Prostokąt z bufora (np. cropRect klatki) we współrzędnych pionowych. */
    fun bufferToUpright(r: IntBox): IntBox {
        val w = bufferWidth
        val h = bufferHeight
        return when (rotation) {
            90 -> IntBox(h - r.bottom, r.left, h - r.top, r.right)
            180 -> IntBox(w - r.right, h - r.bottom, w - r.left, h - r.top)
            270 -> IntBox(r.top, w - r.right, r.bottom, w - r.left)
            else -> r
        }
    }

    /** Prostokąt we współrzędnych pionowych z powrotem we współrzędnych bufora. */
    fun uprightToBuffer(r: IntBox): IntBox {
        val w = bufferWidth
        val h = bufferHeight
        return when (rotation) {
            90 -> IntBox(r.top, h - r.right, r.bottom, h - r.left)
            180 -> IntBox(w - r.right, h - r.bottom, w - r.left, h - r.top)
            270 -> IntBox(w - r.bottom, r.left, w - r.top, r.right)
            else -> r
        }
    }
}

object RoiMath {

    /** Bok kwadratu skanowania jako ułamek krótszego boku podglądu. */
    const val SQUARE_SIDE_FRACTION = 0.8f

    /** Największy wyśrodkowany prostokąt o proporcjach [aspect] (szer./wys.) wewnątrz [r]: to, co pokazuje FILL_CENTER. */
    fun fitAspectCentered(r: Box, aspect: Float): Box {
        if (aspect <= 0f || r.width <= 0f || r.height <= 0f) return r
        return if (r.width / r.height > aspect) {
            val w = r.height * aspect
            Box(r.centerX - w / 2f, r.top, r.centerX + w / 2f, r.bottom)
        } else {
            val h = r.width / aspect
            Box(r.left, r.centerY - h / 2f, r.right, r.centerY + h / 2f)
        }
    }

    /**
     * Część klatki widoczna na podglądzie, we współrzędnych pionowych.
     * Gdy kamera jest związana z ViewPort podglądu, cropRect klatki już ma proporcje widoku
     * i wynik to po prostu obrócony cropRect. Bez ViewPort (cropRect = cała klatka)
     * odtwarzamy kadrowanie FILL_CENTER na podstawie proporcji widoku.
     */
    fun visibleRegion(geo: FrameGeometry, cropRect: IntBox, viewAspect: Float): Box {
        var crop = cropRect.clampTo(geo.bufferWidth, geo.bufferHeight)
        if (crop.width <= 0 || crop.height <= 0) crop = IntBox(0, 0, geo.bufferWidth, geo.bufferHeight)
        return fitAspectCentered(geo.bufferToUpright(crop).toBox(), viewAspect)
    }

    /**
     * Kwadrat skanowania: stały, na środku [bounds], bok = [SQUARE_SIDE_FRACTION] krótszego boku.
     * Ta sama funkcja wyznacza kwadrat na ekranie (nakładka) i w klatce (analiza), więc oba się pokrywają.
     */
    fun scanSquare(bounds: Box): Box {
        val side = SQUARE_SIDE_FRACTION * min(bounds.width, bounds.height)
        return Box.ofCenter(bounds.centerX, bounds.centerY, side, side)
    }

    /** Zaokrąglenie kwadratu do pełnych pikseli: zawsze kwadrat, zawsze w granicach obrazu. */
    fun toPixelSquare(b: Box, imageWidth: Int, imageHeight: Int): IntBox {
        val maxSide = min(imageWidth, imageHeight)
        val side = ((b.width + b.height) / 2f).roundToInt().coerceIn(1, maxSide)
        val left = (b.centerX - side / 2f).roundToInt().coerceIn(0, imageWidth - side)
        val top = (b.centerY - side / 2f).roundToInt().coerceIn(0, imageHeight - side)
        return IntBox(left, top, left + side, top + side)
    }

    /**
     * Obrót bloku pikseli wyciętego z bufora (wymiary [w] x [h], orientacja sensora)
     * do orientacji pionowej. Dla 90 i 270 stopni wynik ma wymiary h x w.
     */
    fun rotateToUpright(src: IntArray, w: Int, h: Int, rotation: Int, dst: IntArray) {
        require(dst.size >= w * h) { "Bufor docelowy jest za mały" }
        when (rotation) {
            90 -> { // U(ux, uy) = B(uy, h - 1 - ux), szerokość wyniku = h
                for (uy in 0 until w) for (ux in 0 until h) dst[uy * h + ux] = src[(h - 1 - ux) * w + uy]
            }
            180 -> {
                for (uy in 0 until h) for (ux in 0 until w) dst[uy * w + ux] = src[(h - 1 - uy) * w + (w - 1 - ux)]
            }
            270 -> { // U(ux, uy) = B(w - 1 - uy, ux), szerokość wyniku = h
                for (uy in 0 until w) for (ux in 0 until h) dst[uy * h + ux] = src[ux * w + (w - 1 - uy)]
            }
            else -> System.arraycopy(src, 0, dst, 0, w * h)
        }
    }
}
