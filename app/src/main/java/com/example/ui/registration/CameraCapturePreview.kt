package com.example.ui.registration

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraFront
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.localization.AcmsRegistrationStrings
import com.example.registration.CameraTelemetrySample
import kotlin.math.abs

/**
 * Android SDK Camera2 front-camera preview + live Y-plane luminance/sharpness sampler.
 * Requests `CAMERA` permission via Compose ActivityResultContracts only when live verification starts.
 */
@Composable
fun FrontCameraTelemetryBox(
    strings: AcmsRegistrationStrings,
    onCameraLabelResolved: (String) -> Unit,
    onTelemetrySample: (CameraTelemetrySample) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionDeniedExplicitly by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionDeniedExplicitly = !granted
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(230.dp)
            .testTag("registration_camera_surface"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        if (hasCameraPermission) {
            Camera2TexturePreview(
                context = context,
                onCameraLabelResolved = onCameraLabelResolved,
                onTelemetrySample = onTelemetrySample,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CameraFront,
                    contentDescription = strings.cameraPermissionTitle,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (permissionDeniedExplicitly) {
                        strings.cameraPermissionDenied
                    } else {
                        strings.cameraPermissionBody
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("grant_camera_permission_button"),
                ) {
                    Text(strings.grantCameraPermissionButton)
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun Camera2TexturePreview(
    context: Context,
    onCameraLabelResolved: (String) -> Unit,
    onTelemetrySample: (CameraTelemetrySample) -> Unit,
) {
    val controller = remember { Camera2PreviewController(context, onCameraLabelResolved, onTelemetrySample) }

    DisposableEffect(controller) {
        onDispose { controller.release() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                            controller.start(surface)
                        }

                        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            controller.release()
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private class Camera2PreviewController(
    private val context: Context,
    private val onCameraLabelResolved: (String) -> Unit,
    private val onTelemetrySample: (CameraTelemetrySample) -> Unit,
) {
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var lastSampledAtMs: Long = 0L

    @SuppressLint("MissingPermission")
    fun start(surfaceTexture: SurfaceTexture) {
        if (cameraDevice != null) return
        val thread = HandlerThread("AcmsCameraPreview").also { it.start() }
        backgroundThread = thread
        val handler = Handler(thread.looper)
        backgroundHandler = handler

        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val selectedId = selectFrontCameraId(cameraManager) ?: return
        onCameraLabelResolved("Android Front Camera ($selectedId)")

        val reader = ImageReader.newInstance(640, 480, ImageFormat.YUV_420_888, 2)
        reader.setOnImageAvailableListener({ r ->
            val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                val now = System.currentTimeMillis()
                if (now - lastSampledAtMs >= 160L) {
                    lastSampledAtMs = now
                    val plane = image.planes.firstOrNull()
                    if (plane != null) {
                        val buffer = plane.buffer
                        val step = 16
                        var sum = 0L
                        var diffSum = 0L
                        var count = 0
                        var prev = -1
                        while (buffer.remaining() > 0) {
                            val pos = buffer.position()
                            val lum = buffer.get(pos).toInt() and 0xFF
                            sum += lum
                            if (prev >= 0) diffSum += abs(lum - prev)
                            prev = lum
                            count++
                            val nextPos = pos + step
                            if (nextPos >= buffer.limit()) break
                            buffer.position(nextPos)
                        }
                        if (count > 0) {
                            onTelemetrySample(
                                CameraTelemetrySample(
                                    timestampMs = now,
                                    width = image.width,
                                    height = image.height,
                                    meanLuminance = sum.toDouble() / count.toDouble(),
                                    edgeSharpness = diffSum.toDouble() / count.toDouble(),
                                ),
                            )
                        }
                    }
                }
            } finally {
                image.close()
            }
        }, handler)
        imageReader = reader

        surfaceTexture.setDefaultBufferSize(640, 480)
        val previewSurface = Surface(surfaceTexture)

        runCatching {
            cameraManager.openCamera(
                selectedId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(device: CameraDevice) {
                        cameraDevice = device
                        runCatching {
                            val requestBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                addTarget(previewSurface)
                                addTarget(reader.surface)
                            }
                            @Suppress("DEPRECATION")
                            device.createCaptureSession(
                                listOf(previewSurface, reader.surface),
                                object : CameraCaptureSession.StateCallback() {
                                    override fun onConfigured(session: CameraCaptureSession) {
                                        captureSession = session
                                        runCatching {
                                            session.setRepeatingRequest(requestBuilder.build(), null, handler)
                                        }
                                    }

                                    override fun onConfigureFailed(session: CameraCaptureSession) = Unit
                                },
                                handler,
                            )
                        }
                    }

                    override fun onDisconnected(device: CameraDevice) {
                        device.close()
                        cameraDevice = null
                    }

                    override fun onError(device: CameraDevice, error: Int) {
                        device.close()
                        cameraDevice = null
                    }
                },
                handler,
            )
        }
    }

    private fun selectFrontCameraId(manager: CameraManager): String? {
        val ids = runCatching { manager.cameraIdList }.getOrNull() ?: return null
        val front = ids.firstOrNull { id ->
            val facing = runCatching {
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
            }.getOrNull()
            facing == CameraCharacteristics.LENS_FACING_FRONT
        }
        return front ?: ids.firstOrNull()
    }

    fun release() {
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { backgroundThread?.quitSafely() }
        backgroundThread = null
        backgroundHandler = null
    }
}
