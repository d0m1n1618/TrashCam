package pl.trashcam.camera

import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import java.nio.ByteBuffer
import pl.trashcam.core.FpsMeter
import pl.trashcam.core.FrameGeometry
import pl.trashcam.core.IntBox
import pl.trashcam.core.PilBilinearResizer
import pl.trashcam.core.ProbabilitySmoother
import pl.trashcam.core.RoiMath
import pl.trashcam.ml.WasteClassifier

/** Wynik jednej klatki dla interfejsu. */
class FrameResult(
    /** Prawdopodobieństwa klas w kolejności z labels.txt, uśrednione w czasie. */
    val probabilities: FloatArray,
    /** Czas samego modelu, ms. */
    val inferenceMs: Float,
    val fps: Float,
)

/**
 * Analiza klatek z CameraX (wątek w tle), jak w czytniku kodów QR:
 *  1. wycięcie stałego kwadratu ze środka widocznego kadru (ten sam, który rysuje nakładka),
 *  2. obrót do pionu i skalowanie do 224 x 224 tak jak PIL BILINEAR w notebooku,
 *  3. model ONNX i uśrednienie wyniku w czasie.
 */
class FrameAnalyzer(
    private val classifier: WasteClassifier,
    private val onResult: (FrameResult) -> Unit,
) : ImageAnalysis.Analyzer, AutoCloseable {

    /** Proporcje podglądu (szerokość / wysokość); ustawia wątek UI. */
    @Volatile var viewAspect: Float = 3f / 4f

    private val size = WasteClassifier.INPUT_SIZE
    private val resizer = PilBilinearResizer(size, size)
    private val smoother = ProbabilitySmoother(PROB_TIME_CONSTANT_SEC)
    private val fpsMeter = FpsMeter()

    private var bitmap: Bitmap? = null
    private var packed: ByteBuffer? = null
    private var rowBytes = ByteArray(0)
    private var roiPixels = IntArray(0)
    private var uprightPixels = IntArray(0)
    private var closed = false

    override fun analyze(image: ImageProxy) {
        try {
            if (!closed) process(image)
        } catch (t: Throwable) {
            Log.e(TAG, "Błąd analizy klatki", t)
        } finally {
            image.close()
        }
    }

    private fun process(image: ImageProxy) {
        val geo = FrameGeometry(image.width, image.height, image.imageInfo.rotationDegrees)
        val frame = copyToBitmap(image)
        val crop = image.cropRect
        // część klatki widoczna na ekranie (ViewPort podglądu), we współrzędnych pionowych
        val visible = RoiMath.visibleRegion(geo, IntBox(crop.left, crop.top, crop.right, crop.bottom), viewAspect)

        // 1) stały kwadrat na środku kadru, w pikselach klatki
        val px = RoiMath.toPixelSquare(RoiMath.scanSquare(visible), geo.uprightWidth, geo.uprightHeight)

        // 2) wycięcie z bufora, obrót do pionu, 224 x 224
        val inBuffer = geo.uprightToBuffer(px)
        val n = inBuffer.width * inBuffer.height
        if (roiPixels.size < n) {
            roiPixels = IntArray(n)
            uprightPixels = IntArray(n)
        }
        frame.getPixels(roiPixels, 0, inBuffer.width, inBuffer.left, inBuffer.top, inBuffer.width, inBuffer.height)
        RoiMath.rotateToUpright(roiPixels, inBuffer.width, inBuffer.height, geo.rotation, uprightPixels)
        val rgb = resizer.resize(uprightPixels, px.width, px.height)
        PilBilinearResizer.writeModelInput(rgb, size, size, classifier.inputBuffer)

        // 3) model
        val t0 = System.nanoTime()
        val probabilities = classifier.run()
        val now = System.nanoTime()
        onResult(
            FrameResult(
                probabilities = smoother.update(probabilities, now),
                inferenceMs = (now - t0) / 1_000_000f,
                fps = fpsMeter.tick(now),
            ),
        )
    }

    /** Klatka RGBA_8888 z CameraX do bitmapy ARGB_8888 (ten sam układ bajtów), bez nowej alokacji na klatkę. */
    private fun copyToBitmap(image: ImageProxy): Bitmap {
        val w = image.width
        val h = image.height
        var bmp = bitmap
        if (bmp == null || bmp.width != w || bmp.height != h) {
            bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bitmap = bmp
        }
        val plane = image.planes[0]
        val src = plane.buffer
        src.rewind()
        val rowStride = plane.rowStride
        if (rowStride == w * 4) {
            bmp.copyPixelsFromBuffer(src)
        } else {
            // wiersze z dopełnieniem: przepisujemy je bez dopełnienia
            val bytes = w * h * 4
            var dst = packed
            if (dst == null || dst.capacity() < bytes) {
                dst = ByteBuffer.allocateDirect(bytes)
                packed = dst
            }
            if (rowBytes.size != w * 4) rowBytes = ByteArray(w * 4)
            dst.clear()
            for (y in 0 until h) {
                src.position(y * rowStride)
                src.get(rowBytes, 0, w * 4)
                dst.put(rowBytes)
            }
            dst.flip()
            bmp.copyPixelsFromBuffer(dst)
        }
        return bmp
    }

    /** Zwalnia model. Wołać na wątku analizy, po odpięciu analizatora od kamery. */
    override fun close() {
        closed = true
        classifier.close()
    }

    companion object {
        private const val TAG = "TrashCam"

        /**
         * Stała czasowa uśredniania wyniku w sekundach: po zmianie obrazu wynik dochodzi
         * do nowej wartości w ok. 3 x tyle. Większa = stabilniej, ale wolniej.
         */
        const val PROB_TIME_CONSTANT_SEC = 0.6f
    }
}
