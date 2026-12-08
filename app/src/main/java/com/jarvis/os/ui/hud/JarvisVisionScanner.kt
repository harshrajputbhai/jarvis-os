package com.jarvis.os.ui.hud

import android.annotation.SuppressLint
import android.content.Context
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.Executors
import kotlin.math.abs

data class BiometricTelemetry(
    val faceDetected: Boolean = false,
    val leftEyeOpenPct: Int = 100,
    val rightEyeOpenPct: Int = 100,
    val smilePct: Int = 0,
    val drowsinessScore: Int = 0,
    val stressScore: Int = 12,
    val headTiltDeg: Int = 0,
    val statusLabel: String = "STANDBY • CAMERA OFF"
)

@Composable
fun SelfieBiometricCameraView(
    modifier: Modifier = Modifier,
    onTelemetryUpdate: (BiometricTelemetry) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    AndroidView(
        modifier = modifier,
        factory = { ctx: Context ->
            val previewView = PreviewView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            val executor = Executors.newSingleThreadExecutor()
            val options = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .enableTracking()
                .build()
            val detector = FaceDetection.getClient(options)

            var closedFrames = 0
            var blinkCount = 0
            var wasClosed = false
            var windowStart = System.currentTimeMillis()

            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(executor) { imageProxy: ImageProxy ->
                    @SuppressLint("UnsafeOptInUsageError")
                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                        detector.process(image)
                            .addOnSuccessListener { faces ->
                                val now = System.currentTimeMillis()
                                if (now - windowStart > 15000L) {
                                    windowStart = now
                                    blinkCount = 0
                                }
                                if (faces.isEmpty()) {
                                    onTelemetryUpdate(
                                        BiometricTelemetry(
                                            faceDetected = false,
                                            statusLabel = "SCANNING • NO FACE IN RETICLE"
                                        )
                                    )
                                } else {
                                    val face = faces[0]
                                    val lEye = ((face.leftEyeOpenProbability ?: 0.85f) * 100).toInt().coerceIn(0, 100)
                                    val rEye = ((face.rightEyeOpenProbability ?: 0.85f) * 100).toInt().coerceIn(0, 100)
                                    val avgEye = (lEye + rEye) / 2
                                    val smile = ((face.smilingProbability ?: 0.15f) * 100).toInt().coerceIn(0, 100)
                                    val tilt = abs(face.headEulerAngleZ.toInt()) + abs(face.headEulerAngleX.toInt())

                                    if (avgEye < 38) {
                                        closedFrames++
                                        if (!wasClosed) {
                                            blinkCount++
                                            wasClosed = true
                                        }
                                    } else {
                                        closedFrames = (closedFrames - 2).coerceAtLeast(0)
                                        wasClosed = false
                                    }

                                    val drowsiness = ((100 - avgEye) * 0.65f + (closedFrames * 3.5f)).toInt().coerceIn(0, 100)
                                    val tensionFromSmile = (65 - smile).coerceIn(0, 65)
                                    val stress = (tensionFromSmile + (blinkCount * 3) + (tilt / 2)).coerceIn(8, 100)

                                    val label = when {
                                        drowsiness >= 68 -> "ALERT: HIGH DROWSINESS / NEEND DETECTED"
                                        stress >= 72 -> "WARNING: ELEVATED BEHAVIORAL STRESS"
                                        else -> "BIOMETRIC LOCK • NOMINAL"
                                    }
                                    onTelemetryUpdate(
                                        BiometricTelemetry(
                                            faceDetected = true,
                                            leftEyeOpenPct = lEye,
                                            rightEyeOpenPct = rEye,
                                            smilePct = smile,
                                            drowsinessScore = drowsiness,
                                            stressScore = stress,
                                            headTiltDeg = tilt,
                                            statusLabel = label
                                        )
                                    )
                                }
                            }
                            .addOnCompleteListener { imageProxy.close() }
                    } else {
                        imageProxy.close()
                    }
                }

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_FRONT_CAMERA,
                        preview,
                        analysis
                    )
                } catch (_: Exception) { }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        }
    )
}
