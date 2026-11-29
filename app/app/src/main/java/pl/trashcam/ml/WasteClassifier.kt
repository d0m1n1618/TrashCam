package pl.trashcam.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Model `waste_classifier.onnx` uruchamiany przez ONNX Runtime na CPU telefonu.
 * Wejście: float32 `[1, 224, 224, 3]` (RGB, 0-255), wyjście: prawdopodobieństwa klas (softmax jest w modelu).
 * Używana tylko z wątku analizy klatek.
 */
class WasteClassifier private constructor(
    private val env: OrtEnvironment,
    private val options: OrtSession.SessionOptions,
    private val session: OrtSession,
) : AutoCloseable {

    private val inputName = session.inputNames.first()
    private val inputShape = longArrayOf(1, INPUT_SIZE.toLong(), INPUT_SIZE.toLong(), 3)

    /** Tu analizator wpisuje przygotowany obraz (bufor bezpośredni, ONNX Runtime go nie kopiuje). */
    val inputBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(4 * 3 * INPUT_SIZE * INPUT_SIZE)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    /** Uruchamia model na zawartości [inputBuffer] i zwraca prawdopodobieństwa w kolejności z `labels.txt`. */
    fun run(): FloatArray {
        inputBuffer.rewind()
        OnnxTensor.createTensor(env, inputBuffer, inputShape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                val data = (result.get(0) as OnnxTensor).floatBuffer
                return FloatArray(data.remaining()).also { data.get(it) }
            }
        }
    }

    override fun close() {
        session.close()
        options.close()
    }

    companion object {
        const val MODEL_FILE = "waste_classifier.onnx"
        const val INPUT_SIZE = 224

        fun create(context: Context): WasteClassifier {
            val bytes = context.assets.open(MODEL_FILE).use { it.readBytes() }
            val env = OrtEnvironment.getEnvironment()
            val options = OrtSession.SessionOptions()
            options.setIntraOpNumThreads(4)
            return WasteClassifier(env, options, env.createSession(bytes, options))
        }
    }
}
