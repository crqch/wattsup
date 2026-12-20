package com.wattsup.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.Surface
import androidx.annotation.Keep
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.wattsup.app.data.CameraPerformanceProbe
import com.wattsup.app.domain.FaceFrameInfo
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * On-device camera analyzer. Feeds ML Kit a low-cost face detection request per analysed frame and
 * forwards only `(faceFound, faceScale, timestamp)` to [onSample]. Image frames are closed as soon
 * as the task completes and are never saved, uploaded or otherwise retained.
 */
class FaceAnalyzer(
    private val isActive: () -> Boolean,
    private val onSample: (faceFound: Boolean, faceScale: Float, timestampMs: Long) -> Unit,
    private val onFaceFrame: (FaceFrameInfo) -> Unit = {},
) : ImageAnalysis.Analyzer {

    private companion object {
        // Smaller minimum face size keeps a farther or angled face detectable during a push-up.
        const val MIN_FACE_SIZE = 0.07f
    }

    @Volatile
    private var closed = false

    @Volatile
    private var detector: FaceDetector? = null

    /** Ensures at most one ML Kit task is in flight; frames arriving meanwhile are closed unread. */
    private val processing = AtomicBoolean(false)

    @Synchronized
    private fun detector(): FaceDetector {
        if (closed) error("FaceAnalyzer is closed")
        val existing = detector
        if (existing != null) return existing
        val created = FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(MIN_FACE_SIZE)
                // Landmarks, contours and classification stay at their NONE defaults; tracking is
                // not enabled because rep counting only needs the bounding box and FAST mode
                // already keeps detection cheap.
                .build(),
        )
        detector = created
        return created
    }

    /**
     * Warm up detector class loading/model setup on the analysis executor before the first frame.
     * Runs through the same single-in-flight [processing] gate so the camera analyzer never races
     * the warm-up task, and recycles its tiny synthetic bitmap when the task completes.
     */
    fun warmUp() {
        if (closed || !processing.compareAndSet(false, true)) return
        var warmupBitmap: Bitmap? = null
        try {
            val bmp = Bitmap.createBitmap(160, 120, Bitmap.Config.ARGB_8888)
            warmupBitmap = bmp
            bmp.eraseColor(Color.rgb(210, 175, 150))
            val input = InputImage.fromBitmap(bmp, 0)
            detector().process(input).addOnCompleteListener {
                processing.set(false)
                runCatching { bmp.recycle() }
            }
        } catch (_: Throwable) {
            processing.set(false)
            runCatching { warmupBitmap?.recycle() }
        }
    }

    @Synchronized
    fun close() {
        closed = true
        val current = detector
        detector = null
        if (current != null) runCatching { current.close() }
    }

    @OptIn(markerClass = [ExperimentalGetImage::class])
    override fun analyze(imageProxy: ImageProxy) {
        if (closed || !isActive() || !processing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            processing.set(false)
            imageProxy.close()
            return
        }
        val startedAt = SystemClock.elapsedRealtime()

        try {
            val frameWidth = imageProxy.width.toFloat()
            val frameHeight = imageProxy.height.toFloat()
            val rotation = imageProxy.imageInfo.rotationDegrees
            val input = InputImage.fromMediaImage(mediaImage, rotation)
            detector().process(input)
                .addOnSuccessListener { faces ->
                    if (!closed) {
                        val completedAt = SystemClock.elapsedRealtime()
                        val detectLatencyMs = (completedAt - startedAt).coerceAtLeast(0L)
                        // Pick the largest face so a person in the background cannot replace the
                        // user's own face as the primary tracking target.
                        val face = faces.maxByOrNull { candidate ->
                            val candidateBox = candidate.boundingBox
                            candidateBox.width().coerceAtLeast(0).toLong() *
                                candidateBox.height().coerceAtLeast(0).toLong()
                        }
                        val box = face?.boundingBox
                        if (box == null || frameWidth <= 0f || frameHeight <= 0f) {
                            onFaceFrame(
                                FaceFrameInfo(
                                    timestampMs = startedAt,
                                    faceFound = false,
                                    faceScale = 0f,
                                    frameWidth = frameWidth.toInt(),
                                    frameHeight = frameHeight.toInt(),
                                    rotationDegrees = rotation,
                                    faceCount = faces.size,
                                    detectLatencyMs = detectLatencyMs,
                                ),
                            )
                            onSample(false, 0f, startedAt)
                        } else {
                            // sqrt(box area / frame area) is rotation-invariant: swapping width and
                            // height under a 90° rotation leaves the ratio unchanged.
                            val area = box.width().coerceAtLeast(0).toFloat() *
                                box.height().coerceAtLeast(0).toFloat()
                            val scale = sqrt(area / (frameWidth * frameHeight))
                            val safeScale = if (scale.isFinite()) scale else 0f
                            // ML Kit returns boxes in the upright (rotated) image coordinate space.
                            val swapped = rotation == 90 || rotation == 270
                            val uprightWidth = if (swapped) frameHeight else frameWidth
                            val uprightHeight = if (swapped) frameWidth else frameHeight
                            val boxLeft = (box.left / uprightWidth).coerceIn(0f, 1f)
                            val boxTop = (box.top / uprightHeight).coerceIn(0f, 1f)
                            val boxRight = (box.right / uprightWidth).coerceIn(0f, 1f)
                            val boxBottom = (box.bottom / uprightHeight).coerceIn(0f, 1f)
                            onFaceFrame(
                                FaceFrameInfo(
                                    timestampMs = startedAt,
                                    faceFound = true,
                                    faceScale = safeScale,
                                    frameWidth = frameWidth.toInt(),
                                    frameHeight = frameHeight.toInt(),
                                    rotationDegrees = rotation,
                                    faceCount = faces.size,
                                    boxLeft = boxLeft,
                                    boxTop = boxTop,
                                    boxRight = boxRight,
                                    boxBottom = boxBottom,
                                    detectLatencyMs = detectLatencyMs,
                                ),
                            )
                            onSample(true, safeScale, startedAt)
                        }
                    }
                }
                .addOnFailureListener {
                    if (!closed) {
                        val completedAt = SystemClock.elapsedRealtime()
                        onFaceFrame(
                            FaceFrameInfo(
                                timestampMs = startedAt,
                                faceFound = false,
                                faceScale = 0f,
                                frameWidth = frameWidth.toInt(),
                                frameHeight = frameHeight.toInt(),
                                rotationDegrees = rotation,
                                faceCount = 0,
                                detectLatencyMs = (completedAt - startedAt).coerceAtLeast(0L),
                            ),
                        )
                        onSample(false, 0f, startedAt)
                    }
                }
                .addOnCompleteListener {
                    processing.set(false)
                    imageProxy.close()
                }
        } catch (_: Throwable) {
            // UnsatisfiedLinkError is an Error, not an Exception. Treat a broken or mismatched
            // native library the same as a failed frame so counting falls back to manual +1.
            processing.set(false)
            imageProxy.close()
            if (!closed) {
                onFaceFrame(
                    FaceFrameInfo(
                        timestampMs = startedAt,
                        faceFound = false,
                        faceScale = 0f,
                        detectLatencyMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L),
                    ),
                )
                onSample(false, 0f, startedAt)
            }
        }
    }
}

/**
 * Front-camera preview + analysis bound with CameraX [ProcessCameraProvider]. Analysis runs on a
 * single background executor with [ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST] at the resolution
 * selected by [CameraPerformanceProbe] (320x240 on slower devices, 480x360 when the first-launch
 * benchmark measured at least 12 fps at that size). Binding failures (no front camera, camera busy,
 * permission missing, emulator) invoke [onCameraError] instead of crashing; the caller then falls
 * back to manual counting.
 */
@SuppressLint("MissingPermission")
@Composable
fun WorkoutCameraPreview(
    isAnalyzing: Boolean,
    onSample: (faceFound: Boolean, faceScale: Float, timestampMs: Long) -> Unit,
    onCameraError: () -> Unit,
    onFaceFrame: (FaceFrameInfo) -> Unit = {},
    modifier: Modifier = Modifier,
    lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current,
) {
    val context = LocalContext.current
    val latestOnSample = rememberUpdatedState(onSample)
    val latestOnError = rememberUpdatedState(onCameraError)
    val latestOnFaceFrame = rememberUpdatedState(onFaceFrame)
    val analyzingFlag = remember { AtomicBoolean(isAnalyzing) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val analyzer = remember {
        FaceAnalyzer(
            isActive = { analyzingFlag.get() },
            onSample = { found, scale, timestamp ->
                latestOnSample.value(found, scale, timestamp)
            },
            onFaceFrame = { frame ->
                latestOnFaceFrame.value(frame)
            },
        )
    }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    SideEffect { analyzingFlag.set(isAnalyzing) }

    DisposableEffect(lifecycleOwner, previewView) {
        var disposed = false
        var boundProvider: ProcessCameraProvider? = null
        var boundPreview: Preview? = null
        var boundAnalysis: ImageAnalysis? = null

        fun releaseBound() {
            val provider = boundProvider
            val preview = boundPreview
            val analysis = boundAnalysis
            boundProvider = null
            boundPreview = null
            boundAnalysis = null
            runCatching { analysis?.clearAnalyzer() }
            if (provider != null) {
                runCatching {
                    when {
                        preview != null && analysis != null -> provider.unbind(preview, analysis)
                        preview != null -> provider.unbind(preview)
                        analysis != null -> provider.unbind(analysis)
                    }
                }
            }
        }

        try {
            runCatching { analysisExecutor.execute { analyzer.warmUp() } }
            val providerFuture = ProcessCameraProvider.getInstance(context)
            providerFuture.addListener(
                {
                    if (disposed) return@addListener
                    var pendingAnalysis: ImageAnalysis? = null
                    try {
                        val cameraProvider = providerFuture.get()
                        val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                        if (!cameraProvider.hasCamera(cameraSelector)) {
                            latestOnError.value()
                            return@addListener
                        }
                        val rotation = previewView.display?.rotation ?: Surface.ROTATION_0
                        val targetResolution =
                            CameraPerformanceProbe.preferredAnalysisResolution(context)
                        val resolutionSelector = ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    targetResolution,
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                                ),
                            )
                            .build()
                        val preview = Preview.Builder()
                            .setTargetRotation(rotation)
                            .build()
                            .also { it.setSurfaceProvider(previewView.surfaceProvider) }
                        val analysis = ImageAnalysis.Builder()
                            .setResolutionSelector(resolutionSelector)
                            .setTargetRotation(rotation)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                            .build()
                        pendingAnalysis = analysis
                        analysis.setAnalyzer(analysisExecutor, analyzer)
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview,
                            analysis,
                        )
                        pendingAnalysis = null
                        boundProvider = cameraProvider
                        boundPreview = preview
                        boundAnalysis = analysis
                    } catch (_: Throwable) {
                        runCatching { pendingAnalysis?.clearAnalyzer() }
                        if (!disposed) latestOnError.value()
                    }
                },
                ContextCompat.getMainExecutor(context),
            )
        } catch (_: Throwable) {
            latestOnError.value()
        }

        onDispose {
            disposed = true
            releaseBound()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { analyzer.close() }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { previewView },
    )
}

/**
 * Full-edition implementation of the first-launch camera throughput benchmark. `main` loads this
 * class reflectively so the lite edition stays free of ML Kit; [Keep] on the class, factory and
 * [measure] keeps the names stable in minified release builds. Uses the same fast detector options,
 * image sizes and warm-up approach as the production analyzer and only touches generated bitmaps.
 */
@Keep
object MlKitFaceBenchmark : CameraPerformanceProbe.FaceThroughputBenchmark {

    private const val WARMUP_ITERATIONS = 2
    private const val BENCHMARK_ITERATIONS = 6
    private const val TIMEOUT_SECONDS = 5L

    @Keep
    @JvmStatic
    fun create(): MlKitFaceBenchmark = this

    @Keep
    override fun measure(): CameraPerformanceProbe.BenchmarkResult {
        val detector = FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(0.07f)
                .build(),
        )
        var smallBitmap: Bitmap? = null
        var largeBitmap: Bitmap? = null
        try {
            val small = createFaceBitmap(
                CameraPerformanceProbe.SMALL_WIDTH,
                CameraPerformanceProbe.SMALL_HEIGHT,
            ).also { smallBitmap = it }
            val large = createFaceBitmap(
                CameraPerformanceProbe.LARGE_WIDTH,
                CameraPerformanceProbe.LARGE_HEIGHT,
            ).also { largeBitmap = it }
            val smallImage = InputImage.fromBitmap(small, 0)
            val largeImage = InputImage.fromBitmap(large, 0)

            // First invocation loads the native library/model; keep it out of the timing.
            repeat(WARMUP_ITERATIONS) { await(detector, smallImage) }
            await(detector, largeImage)

            val smallFps = measureFps { await(detector, smallImage) }
            val largeFps = measureFps { await(detector, largeImage) }
            return CameraPerformanceProbe.BenchmarkResult(smallFps, largeFps)
        } finally {
            runCatching { detector.close() }
            runCatching { smallBitmap?.recycle() }
            runCatching { largeBitmap?.recycle() }
        }
    }

    private fun await(detector: FaceDetector, image: InputImage) {
        Tasks.await(detector.process(image), TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    private fun measureFps(block: () -> Unit): Float {
        val startNs = System.nanoTime()
        repeat(BENCHMARK_ITERATIONS) { block() }
        val elapsedNs = System.nanoTime() - startNs
        if (elapsedNs <= 0L) return 0f
        val fps = BENCHMARK_ITERATIONS * 1_000_000_000.0 / elapsedNs.toDouble()
        return if (fps.isFinite() && fps > 0.0) fps.toFloat() else 0f
    }

    private fun createFaceBitmap(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(72, 86, 102))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Shoulders/torso.
        paint.color = Color.rgb(46, 58, 78)
        canvas.drawOval(
            RectF(width * 0.10f, height * 0.76f, width * 0.90f, height * 1.34f),
            paint,
        )
        // Hair / head silhouette.
        paint.color = Color.rgb(48, 36, 30)
        canvas.drawOval(
            RectF(width * 0.27f, height * 0.06f, width * 0.73f, height * 0.68f),
            paint,
        )
        // Face.
        paint.color = Color.rgb(224, 174, 142)
        canvas.drawOval(
            RectF(width * 0.32f, height * 0.18f, width * 0.68f, height * 0.76f),
            paint,
        )
        // Eyes.
        paint.color = Color.rgb(44, 34, 32)
        canvas.drawOval(
            RectF(width * 0.39f, height * 0.37f, width * 0.46f, height * 0.43f),
            paint,
        )
        canvas.drawOval(
            RectF(width * 0.54f, height * 0.37f, width * 0.61f, height * 0.43f),
            paint,
        )
        // Brows.
        paint.strokeWidth = (width * 0.018f).coerceAtLeast(1f)
        paint.style = Paint.Style.STROKE
        canvas.drawLine(width * 0.38f, height * 0.34f, width * 0.47f, height * 0.335f, paint)
        canvas.drawLine(width * 0.53f, height * 0.335f, width * 0.62f, height * 0.34f, paint)
        // Nose.
        canvas.drawLine(width * 0.50f, height * 0.42f, width * 0.485f, height * 0.53f, paint)
        // Mouth.
        paint.color = Color.rgb(148, 66, 70)
        canvas.drawArc(
            RectF(width * 0.42f, height * 0.54f, width * 0.58f, height * 0.65f),
            15f,
            150f,
            false,
            paint,
        )
        return bitmap
    }
}
