package com.wattsup.app.ui.components

import android.annotation.SuppressLint
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.Executors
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
) : ImageAnalysis.Analyzer {

    @Volatile
    private var closed = false

    @Volatile
    private var detector: FaceDetector? = null

    /** Ensures at most one ML Kit task is in flight; frames arriving meanwhile are closed unread. */
    private val processing = AtomicBoolean(false)

    private fun detector(): FaceDetector {
        val existing = detector
        if (existing != null) return existing
        val created = FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(0.12f)
                .build(),
        )
        detector = created
        return created
    }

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
        val frameWidth = imageProxy.width.toFloat()
        val frameHeight = imageProxy.height.toFloat()
        val rotation = imageProxy.imageInfo.rotationDegrees
        val input = InputImage.fromMediaImage(mediaImage, rotation)

        try {
            detector().process(input)
                .addOnSuccessListener { faces ->
                    val timestamp = SystemClock.elapsedRealtime()
                    val face = faces.firstOrNull()
                    val box = face?.boundingBox
                    if (box == null || frameWidth <= 0f || frameHeight <= 0f) {
                        onSample(false, 0f, timestamp)
                    } else {
                        // sqrt(box area / frame area) is rotation-invariant: swapping width and
                        // height under a 90° rotation leaves the ratio unchanged.
                        val area = box.width().coerceAtLeast(0).toFloat() *
                            box.height().coerceAtLeast(0).toFloat()
                        val scale = sqrt(area / (frameWidth * frameHeight))
                        onSample(true, if (scale.isFinite()) scale else 0f, timestamp)
                    }
                }
                .addOnFailureListener {
                    onSample(false, 0f, SystemClock.elapsedRealtime())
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
            onSample(false, 0f, SystemClock.elapsedRealtime())
        }
    }
}

/**
 * Front-camera preview + analysis hosted in a [LifecycleCameraController]. Binding failures (no
 * front camera, camera busy, emulator) invoke [onCameraError] instead of crashing; the caller then
 * falls back to manual counting.
 */
@SuppressLint("MissingPermission")
@Composable
fun WorkoutCameraPreview(
    isAnalyzing: Boolean,
    onSample: (faceFound: Boolean, faceScale: Float, timestampMs: Long) -> Unit,
    onCameraError: () -> Unit,
    modifier: Modifier = Modifier,
    lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current,
) {
    val context = LocalContext.current
    val currentOnSample by rememberUpdatedState(onSample)
    val currentOnError by rememberUpdatedState(onCameraError)

    val cameraController = remember {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
            // Preview is always enabled; restrict the controller to preview + analysis only.
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }
    val analyzingFlag = remember { AtomicBoolean(isAnalyzing) }
    val analyzer = remember {
        FaceAnalyzer(
            isActive = { analyzingFlag.get() },
            onSample = { found, scale, timestamp ->
                currentOnSample(found, scale, timestamp)
            },
        )
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    SideEffect { analyzingFlag.set(isAnalyzing) }

    DisposableEffect(lifecycleOwner) {
        var bound = false
        try {
            cameraController.setImageAnalysisAnalyzer(analysisExecutor, analyzer)
            cameraController.bindToLifecycle(lifecycleOwner)
            bound = true
        } catch (_: Throwable) {
            currentOnError()
        }
        onDispose {
            if (bound) runCatching { cameraController.unbind() }
            runCatching { cameraController.clearImageAnalysisAnalyzer() }
            analysisExecutor.shutdown()
            analyzer.close()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            PreviewView(viewContext).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                controller = cameraController
            }
        },
    )
}
