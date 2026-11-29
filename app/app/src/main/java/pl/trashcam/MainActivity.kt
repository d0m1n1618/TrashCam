package pl.trashcam

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.util.Size
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.io.FileNotFoundException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import pl.trashcam.camera.FrameAnalyzer
import pl.trashcam.camera.FrameResult
import pl.trashcam.core.ConfidenceGate
import pl.trashcam.core.Predictions
import pl.trashcam.core.WasteLabels
import pl.trashcam.databinding.ActivityMainBinding
import pl.trashcam.ml.ModelLabels
import pl.trashcam.ml.WasteClassifier

/** Ekran z podglądem kamery, kwadratem do skanowania i wynikiem klasyfikacji. */
class MainActivity : ComponentActivity() {

    private lateinit var binding: ActivityMainBinding

    /** Jeden wątek: wczytanie modelu, a potem analiza klatek. */
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var cameraProvider: ProcessCameraProvider? = null
    private var providerRequested = false
    private var camera: Camera? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var analyzer: FrameAnalyzer? = null
    private var labels: ModelLabels? = null
    private var boundWidth = 0
    private var boundHeight = 0

    private var inferenceMs = 0f
    private val gate = ConfidenceGate(enter = CONFIDENCE_THRESHOLD, exit = CONFIDENCE_THRESHOLD - CONFIDENCE_HYSTERESIS)

    /** Do UI trafia zawsze najnowszy wynik z wątku analizy, bez kolejki. */
    private val pendingResult = AtomicReference<FrameResult?>(null)

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else showPermissionMessage()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // panel wyniku nad paskiem nawigacji (obraz z kamery sięga pod pasek stanu)
        val panel = binding.resultPanel
        val basePadding = panel.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            panel.setPadding(panel.paddingLeft, panel.paddingTop, panel.paddingRight, basePadding + bars.bottom)
            insets
        }

        // po zmianie rozmiaru podglądu kamera jest wiązana ponownie (inny ViewPort)
        binding.focusSquare.addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
            val w = right - left
            val h = bottom - top
            if (w > 0 && h > 0) {
                analyzer?.viewAspect = w.toFloat() / h
                if (camera != null && (w != boundWidth || h != boundHeight)) binding.previewView.post { bindUseCases() }
            }
        }

        setSwatch(WasteLabels.NEUTRAL)
        loadModel()
        if (hasCameraPermission()) startCamera() else permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    override fun onResume() {
        super.onResume()
        // powrót z ustawień systemu po nadaniu uprawnienia
        if (camera == null && hasCameraPermission()) startCamera()
    }

    override fun onDestroy() {
        super.onDestroy()
        imageAnalysis?.clearAnalyzer()
        val a = analyzer
        analyzer = null
        analysisExecutor.execute { a?.close() }
        analysisExecutor.shutdown()
    }

    // model

    private fun loadModel() {
        val context = applicationContext
        analysisExecutor.execute {
            val loaded = try {
                Result.success(ModelLabels.load(context) to FrameAnalyzer(WasteClassifier.create(context), ::onFrameResult))
            } catch (t: Throwable) {
                Log.e(TAG, "Wczytywanie modelu", t)
                Result.failure(t)
            }
            runOnUiThread {
                loaded.onSuccess { (modelLabels, frameAnalyzer) ->
                    if (isDestroyed) {
                        frameAnalyzer.close()
                        return@runOnUiThread
                    }
                    labels = modelLabels
                    analyzer = frameAnalyzer
                    val pv = binding.previewView
                    if (pv.width > 0 && pv.height > 0) frameAnalyzer.viewAspect = pv.width.toFloat() / pv.height
                    if (hasCameraPermission()) startCamera()
                }.onFailure { t ->
                    if (isDestroyed) return@runOnUiThread
                    binding.classText.text = ""
                    val text = if (t is FileNotFoundException) {
                        getString(R.string.error_no_model)
                    } else {
                        getString(R.string.error_model, t.message ?: t.javaClass.simpleName)
                    }
                    showMessage(text, null, null)
                }
            }
        }
    }

    // kamera

    private fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun startCamera() {
        if (cameraProvider != null) {
            bindUseCases()
            return
        }
        if (providerRequested) return
        providerRequested = true
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                cameraProvider = future.get()
                bindUseCases()
            } catch (e: Exception) {
                providerRequested = false
                Log.e(TAG, "CameraX", e)
                showMessage(getString(R.string.error_camera, e.message ?: e.javaClass.simpleName), null, null)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindUseCases() {
        val provider = cameraProvider ?: return
        val frameAnalyzer = analyzer ?: return // model jeszcze się wczytuje: loadModel() zawoła startCamera()
        if (!hasCameraPermission() || isDestroyed) return
        val pv = binding.previewView
        if (pv.width == 0 || pv.height == 0) {
            pv.post { if (pv.width > 0) bindUseCases() }
            return
        }

        // proporcje 4:3 jak zdjęcia TrashNet; do analizy wystarczy ok. 640 x 480
        val ratio43 = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .build()
        val preview = Preview.Builder().setResolutionSelector(ratio43).build()
        preview.setSurfaceProvider(pv.surfaceProvider)
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    )
                    .build(),
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
        analysis.setAnalyzer(analysisExecutor, frameAnalyzer)
        frameAnalyzer.viewAspect = pv.width.toFloat() / pv.height

        // ViewPort: analiza dostaje ten sam wycinek kadru, który widać na ekranie
        val group = UseCaseGroup.Builder().addUseCase(preview).addUseCase(analysis)
        pv.viewPort?.let { group.setViewPort(it) }

        try {
            imageAnalysis?.clearAnalyzer()
            provider.unbindAll()
            camera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, group.build())
            imageAnalysis = analysis
            boundWidth = pv.width
            boundHeight = pv.height
            hideMessage()
        } catch (e: Exception) {
            Log.e(TAG, "bindToLifecycle", e)
            showMessage(getString(R.string.error_camera, e.message ?: e.javaClass.simpleName), null, null)
        }
    }

    // wynik

    private fun onFrameResult(result: FrameResult) {
        if (pendingResult.getAndSet(result) == null) {
            binding.root.post { pendingResult.getAndSet(null)?.let { render(it) } }
        }
    }

    private fun render(r: FrameResult) {
        val modelLabels = labels ?: return
        if (isDestroyed) return
        val top = Predictions.argmax(r.probabilities)
        val label = modelLabels.labels.getOrElse(top) { "klasa $top" }
        val bin = modelLabels.bin(label)
        val confidence = r.probabilities[top]
        val known = gate.update(confidence)
        val binColor = if (known) WasteLabels.binColor(bin?.container ?: "") else WasteLabels.NEUTRAL

        binding.focusSquare.setColor(WasteLabels.squareColor(binColor))

        binding.classText.text = if (known) WasteLabels.displayName(label) else getString(R.string.result_unknown)
        binding.binText.text = when {
            !known -> getString(R.string.result_unknown_hint, (CONFIDENCE_THRESHOLD * 100).toInt())
            bin != null -> getString(R.string.result_bin, bin.container, bin.fraction)
            else -> ""
        }
        binding.confText.text = "${(confidence * 100).toInt()}%"
        setSwatch(binColor)

        inferenceMs = if (inferenceMs == 0f) r.inferenceMs else inferenceMs + 0.1f * (r.inferenceMs - inferenceMs)
        binding.statsText.text = getString(R.string.stats_line, inferenceMs, r.fps)
    }

    private fun setSwatch(color: Int) {
        val density = resources.displayMetrics.density
        binding.binSwatch.background = GradientDrawable().apply {
            cornerRadius = 12f * density
            setColor(color)
            setStroke((1.5f * density).toInt(), Color.argb(70, 255, 255, 255))
        }
    }

    // komunikaty

    private fun showPermissionMessage() {
        val askAgain = shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        val button = getString(if (askAgain) R.string.permission_grant else R.string.permission_settings)
        showMessage(getString(R.string.permission_needed), button) {
            if (askAgain) {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            } else {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            }
        }
    }

    private fun showMessage(text: String, button: String?, action: (() -> Unit)?) {
        binding.messagePanel.visibility = View.VISIBLE
        binding.messageText.text = text
        if (button != null && action != null) {
            binding.messageButton.visibility = View.VISIBLE
            binding.messageButton.text = button
            binding.messageButton.setOnClickListener { action() }
        } else {
            binding.messageButton.visibility = View.GONE
        }
    }

    private fun hideMessage() {
        binding.messagePanel.visibility = View.GONE
    }

    companion object {
        private const val TAG = "TrashCam"

        /** Od tej pewności aplikacja pokazuje klasę; poniżej "Nie rozpoznano". */
        private const val CONFIDENCE_THRESHOLD = 0.7f

        /** Rozpoznany przedmiot wraca do "Nie rozpoznano" dopiero poniżej progu minus tyle (70% -> 65%). */
        private const val CONFIDENCE_HYSTERESIS = 0.05f
    }
}
