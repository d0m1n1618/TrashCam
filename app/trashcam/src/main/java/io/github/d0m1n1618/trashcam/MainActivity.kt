package io.github.d0m1n1618.trashcam

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.Size
import android.view.View
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import io.github.d0m1n1618.trashcam.databinding.ActivityMainBinding
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var cameraExecutor: ExecutorService
    private var classifier: WasteClassifier? = null

    // Wygładzanie wyniku między klatkami (tylko wyświetlanie, model się nie zmienia), żeby napis nie migał.
    private var smoothed: FloatArray? = null
    private var lastFrameNs = 0L
    private var fps = 0.0
    private var inferenceMsAvg = 0.0
    private var frameMsAvg = 0.0

    private val requestPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else showStatus(getString(R.string.no_camera_permission))
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // FIT_CENTER: na ekranie widać całą klatkę, więc ramka pokazuje dokładnie to, co trafia do modelu
        binding.previewView.scaleType = PreviewView.ScaleType.FIT_CENTER
        cameraExecutor = Executors.newSingleThreadExecutor()

        classifier = try {
            WasteClassifier(this)
        } catch (e: Exception) {
            Log.e(TAG, "Nie udało się wczytać modelu", e)
            showStatus(getString(R.string.model_missing, e.message ?: e.javaClass.simpleName))
            null
        }
        classifier?.let { binding.guideOverlay.mode = it.preprocessing }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            requestPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                val ratio43 = AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY

                val preview = Preview.Builder()
                    .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(ratio43).build())
                    .build()
                preview.setSurfaceProvider(binding.previewView.surfaceProvider)

                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setAspectRatioStrategy(ratio43)
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(640, 480),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                                )
                            )
                            .build()
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                analysis.setAnalyzer(cameraExecutor) { image -> analyze(image) }

                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (e: Exception) {
                Log.e(TAG, "Błąd aparatu", e)
                showStatus(getString(R.string.camera_error, e.message ?: e.javaClass.simpleName))
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyze(image: ImageProxy) {
        val clf = classifier
        if (clf == null) {
            image.close()
            return
        }
        try {
            val t0 = SystemClock.elapsedRealtimeNanos()
            val rotation = image.imageInfo.rotationDegrees
            val raw = image.toBitmap()

            // Ramka na ekranie: klatka w orientacji, w jakiej widzi ją użytkownik
            val uprightW = if (rotation % 180 == 0) raw.width else raw.height
            val uprightH = if (rotation % 180 == 0) raw.height else raw.width

            // Zdjęcia TrashNet są poziome (autorzy obracali zdjęcia pionowe o 90 stopni), więc klatkę też ustawiamy poziomo
            val frame = if (raw.height > raw.width) rotate(raw, 90f) else raw
            val prediction = clf.classify(frame)
            val frameMs = (SystemClock.elapsedRealtimeNanos() - t0) / 1e6

            val probs = prediction.probabilities
            val prev = smoothed
            smoothed = if (prev == null || prev.size != probs.size) {
                probs
            } else {
                FloatArray(probs.size) { i -> SMOOTHING * probs[i] + (1 - SMOOTHING) * prev[i] }
            }

            if (lastFrameNs != 0L) {
                val instFps = 1e9 / (t0 - lastFrameNs)
                fps = if (fps == 0.0) instFps else 0.9 * fps + 0.1 * instFps
            }
            lastFrameNs = t0
            inferenceMsAvg = if (inferenceMsAvg == 0.0) prediction.inferenceMs else 0.9 * inferenceMsAvg + 0.1 * prediction.inferenceMs
            frameMsAvg = if (frameMsAvg == 0.0) frameMs else 0.9 * frameMsAvg + 0.1 * frameMs

            val shown = smoothed!!.copyOf()
            val stats = getString(R.string.stats, inferenceMsAvg, frameMsAvg, fps)
            runOnUiThread {
                binding.guideOverlay.setFrameSize(uprightW, uprightH)
                render(clf, shown, stats)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Błąd analizy klatki", e)
        } finally {
            image.close()
        }
    }

    private fun render(clf: WasteClassifier, probs: FloatArray, stats: String) {
        val order = probs.indices.sortedByDescending { probs[it] }
        val best = order.first()
        val label = clf.labels[best]
        val confidence = probs[best]

        binding.classText.text = DISPLAY_NAMES[label] ?: label
        binding.confidenceText.text = getString(R.string.confidence, (confidence * 100).roundToInt())
        binding.othersText.text = getString(
            R.string.others,
            order.drop(1).take(2).joinToString(", ") { i ->
                "${DISPLAY_NAMES[clf.labels[i]] ?: clf.labels[i]} ${(probs[i] * 100).roundToInt()}%"
            },
        )
        binding.statsText.text = stats

        val bin = clf.bins[label]
        if (confidence < MIN_CONFIDENCE || bin == null) {
            binding.binText.text = getString(R.string.uncertain)
            binding.binText.setBackgroundColor(Color.parseColor("#757575"))
            binding.binText.setTextColor(Color.WHITE)
        } else {
            val note = bin.note?.let { "\n$it" } ?: ""
            binding.binText.text = "${bin.fraction}: ${bin.bin}$note"
            val (background, text) = binColors(bin.bin)
            binding.binText.setBackgroundColor(background)
            binding.binText.setTextColor(text)
        }
    }

    private fun showStatus(message: String) {
        binding.statusText.text = message
        binding.statusText.visibility = View.VISIBLE
    }

    private fun rotate(src: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    override fun onDestroy() {
        super.onDestroy()
        // zamykamy model na wątku analizy, żeby nie zamknąć go w trakcie predykcji
        val clf = classifier
        classifier = null
        cameraExecutor.execute { clf?.close() }
        cameraExecutor.shutdown()
    }

    companion object {
        private const val TAG = "TrashCam"
        private const val SMOOTHING = 0.4f        // waga bieżącej klatki w średniej
        private const val MIN_CONFIDENCE = 0.5f   // poniżej: "Niepewne"

        private val DISPLAY_NAMES = mapOf(
            "cardboard" to "Karton",
            "glass" to "Szkło",
            "metal" to "Metal",
            "paper" to "Papier",
            "plastic" to "Plastik",
            "trash" to "Odpady zmieszane",
        )

        /** Kolor tła i tekstu dla pojemnika z bin_mapping.json. */
        private fun binColors(bin: String): Pair<Int, Int> {
            val b = bin.lowercase()
            return when {
                "nie do kosza" in b -> Pair(Color.parseColor("#C62828"), Color.WHITE)
                "niebiesk" in b -> Pair(Color.parseColor("#1565C0"), Color.WHITE)
                "zielon" in b -> Pair(Color.parseColor("#2E7D32"), Color.WHITE)
                "żółt" in b -> Pair(Color.parseColor("#FBC02D"), Color.BLACK)
                "brązow" in b -> Pair(Color.parseColor("#6D4C41"), Color.WHITE)
                "czarn" in b -> Pair(Color.parseColor("#424242"), Color.WHITE)
                else -> Pair(Color.parseColor("#757575"), Color.WHITE)
            }
        }
    }
}
