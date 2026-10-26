package io.github.d0m1n1618.trashcam

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.SystemClock
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Jak wyrzucić odpad danej klasy (z pliku bin_mapping.json). */
data class BinInfo(val fraction: String, val bin: String, val note: String?)

/** Wynik jednej predykcji. */
data class Prediction(val probabilities: FloatArray, val inferenceMs: Double)

/**
 * Model TFLite z folderu model/ repozytorium (pliki trafiają do assets aplikacji).
 *
 * Umowa z notebookiem (model/README.md):
 *  - wejście: float32 [1, N, N, 3], kolejność RGB, wartości 0-255 (normalizacja jest wewnątrz modelu),
 *  - przetwarzanie wstępne takie jak w treningu: pole "preprocessing" w model_info.json (stretch / pad / crop),
 *  - wyjście: prawdopodobieństwa klas w kolejności z labels.txt.
 */
class WasteClassifier(context: Context, numThreads: Int = 4) : Closeable {

    val labels: List<String>
    val bins: Map<String, BinInfo>
    val preprocessing: String
    val inputSize: Int

    private val interpreter: Interpreter
    private val inputBuffer: ByteBuffer
    private val output: Array<FloatArray>
    private val pixels: IntArray
    private val modelInput: Bitmap
    private val canvas: Canvas
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    init {
        val assets = context.assets
        labels = assets.open(LABELS_FILE).bufferedReader().use { it.readLines() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val info = JSONObject(assets.open(MODEL_INFO_FILE).bufferedReader().use { it.readText() })
        preprocessing = info.optString("preprocessing", "stretch")
        inputSize = info.getJSONArray("input_shape").getInt(1)

        val binJson = JSONObject(assets.open(BIN_MAPPING_FILE).bufferedReader().use { it.readText() })
        bins = binJson.keys().asSequence().associateWith { key ->
            val o = binJson.getJSONObject(key)
            BinInfo(
                fraction = o.optString("frakcja", key),
                bin = o.optString("pojemnik", "?"),
                note = if (o.has("uwaga")) o.getString("uwaga") else null,
            )
        }

        val modelBytes = assets.open(MODEL_FILE).use { it.readBytes() }
        val modelBuffer = ByteBuffer.allocateDirect(modelBytes.size).order(ByteOrder.nativeOrder())
        modelBuffer.put(modelBytes)
        modelBuffer.rewind()
        interpreter = Interpreter(modelBuffer, Interpreter.Options().setNumThreads(numThreads))

        val inShape = interpreter.getInputTensor(0).shape()
        val outShape = interpreter.getOutputTensor(0).shape()
        require(inShape.size == 4 && inShape[1] == inputSize && inShape[2] == inputSize && inShape[3] == 3) {
            "model oczekuje wejścia ${inShape.contentToString()}, a model_info.json podaje rozmiar $inputSize"
        }
        require(outShape.last() == labels.size) {
            "model ma ${outShape.last()} wyjść, a labels.txt ${labels.size} klas"
        }

        inputBuffer = ByteBuffer.allocateDirect(4 * inputSize * inputSize * 3).order(ByteOrder.nativeOrder())
        output = Array(1) { FloatArray(labels.size) }
        pixels = IntArray(inputSize * inputSize)
        modelInput = Bitmap.createBitmap(inputSize, inputSize, Bitmap.Config.ARGB_8888)
        canvas = Canvas(modelInput)
    }

    /** Klatka musi być już ustawiona poziomo (jak zdjęcia TrashNet). */
    fun classify(frame: Bitmap): Prediction {
        preprocess(frame)
        modelInput.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize)
        inputBuffer.rewind()
        for (p in pixels) {
            inputBuffer.putFloat(((p shr 16) and 0xFF).toFloat())   // R
            inputBuffer.putFloat(((p shr 8) and 0xFF).toFloat())    // G
            inputBuffer.putFloat((p and 0xFF).toFloat())            // B
        }
        inputBuffer.rewind()

        val t0 = SystemClock.elapsedRealtimeNanos()
        interpreter.run(inputBuffer, output)
        val inferenceMs = (SystemClock.elapsedRealtimeNanos() - t0) / 1e6
        return Prediction(output[0].copyOf(), inferenceMs)
    }

    /** To samo przetwarzanie wstępne co w notebooku (sekcja 6): stretch, pad albo crop do kwadratu N x N. */
    private fun preprocess(src: Bitmap) {
        val w = src.width
        val h = src.height
        val dst = Rect(0, 0, inputSize, inputSize)
        when (preprocessing) {
            "crop" -> {
                val s = min(w, h)
                val left = (w - s) / 2
                val top = (h - s) / 2
                canvas.drawBitmap(src, Rect(left, top, left + s, top + s), dst, paint)
            }
            "pad" -> {
                canvas.drawColor(Color.BLACK)
                val scale = inputSize / max(w, h).toFloat()
                val dw = (w * scale).roundToInt()
                val dh = (h * scale).roundToInt()
                val left = (inputSize - dw) / 2
                val top = (inputSize - dh) / 2
                canvas.drawBitmap(src, Rect(0, 0, w, h), Rect(left, top, left + dw, top + dh), paint)
            }
            else -> canvas.drawBitmap(src, Rect(0, 0, w, h), dst, paint)   // "stretch"
        }
    }

    override fun close() {
        interpreter.close()
    }

    companion object {
        const val MODEL_FILE = "waste_classifier.tflite"
        const val LABELS_FILE = "labels.txt"
        const val BIN_MAPPING_FILE = "bin_mapping.json"
        const val MODEL_INFO_FILE = "model_info.json"
    }
}
