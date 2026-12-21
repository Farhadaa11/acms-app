package com.example.ui.registration

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.guideTarget
import com.example.localization.AcmsRegistrationStrings
import com.example.registration.*
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun SignupCamera(
    engine: NativeFace,
    state: RegistrationUiState,
    s: AcmsRegistrationStrings,
    submit: (FaceExtractionResult.Ready) -> Unit,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val stage = state.activeFaceStage ?: return
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var denied by remember { mutableStateOf(false) }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            granted = it
            denied = !it
        }
    if (!granted) {
        Text(if (denied) s.cameraPermissionDenied else s.cameraPermissionBody)
        Button(
            { permission.launch(Manifest.permission.CAMERA) },
            Modifier.guideTarget("identity"),
        ) {
            Text(s.grantCameraPermissionButton)
        }
        return
    }
    val view = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var hint by remember(stage) { mutableStateOf("center") }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val l = state.language
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            when (hint) {
                "TURN_LEFT" -> s.promptLookLeft
                "TURN_RIGHT" -> s.promptLookRight
                "LOOK_UP" -> s.promptNodUp
                "LOOK_DOWN" -> s.promptNodDown
                "single" ->
                    l.tr(
                        "فقط یک چهره در قاب باشد",
                        "یوازې یو مخ په چوکاټ کې وساتئ",
                        "Keep one face in the frame",
                    )
                "light" -> s.softRetryHint
                "closer" -> l.tr("نزدیک‌تر شوید", "نږدې شئ", "Move closer")
                "away" -> l.tr("کمی عقب بروید", "لږ شاته لاړ شئ", "Move back a little")
                "slow" ->
                    l.tr(
                        "روبه‌رو نگاه کنید و آرام حرکت کنید",
                        "مخامخ وګورئ او ورو حرکت وکړئ",
                        "Face forward and move slowly",
                    )
                else ->
                    l.tr(
                        "مستقیم به دوربین نگاه کنید",
                        "کامرې ته مخامخ وګورئ",
                        "Look straight at the camera",
                    )
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.guideTarget("identity"),
        )
        AndroidView({ view }, Modifier.size(264.dp).clip(CircleShape))
        if (failed) {
            Text(
                l.tr(
                    "دوربین یا پردازش تصویر در دسترس نیست",
                    "کامرې یا انځور ته لاسرسی نشته",
                    "Camera or image processing unavailable",
                )
            )
            OutlinedButton({
                failed = false
                retry++
            }) {
                Text(s.restartChallengeButton)
            }
        }
    }
    DisposableEffect(owner, view, stage, state.challengeId, retry) {
        val future = ProcessCameraProvider.getInstance(context)
        val main = ContextCompat.getMainExecutor(context)
        val worker = Executors.newSingleThreadExecutor()
        val active = AtomicBoolean(true)
        val done = AtomicBoolean(false)
        val capture = LiveCapture(engine, stage, state.currentStagePrompts)
        val preview = Preview.Builder().build().apply { setSurfaceProvider(view.surfaceProvider) }
        val analyzer =
            ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
        var provider: ProcessCameraProvider? = null
        var last = -100L
        analyzer.setAnalyzer(worker) { frame ->
            try {
                val time = frame.imageInfo.timestamp / 1_000_000L
                if (active.get() && !done.get() && time - last >= 65) {
                    last = time
                    val raw = frame.toBitmap()
                    val image = raw.rotate(frame.imageInfo.rotationDegrees)
                    val result = capture.sample(image, time)
                    if (image !== raw) image.recycle()
                    raw.recycle()
                    val message = capture.hint
                    if (result != null) done.set(true)
                    main.execute {
                        if (active.get()) {
                            hint = message
                            if (result != null) submit(result)
                        }
                    }
                }
            } catch (_: Exception) {
                done.set(true)
                main.execute { if (active.get()) failed = true }
            } finally {
                frame.close()
            }
        }
        future.addListener(
            {
                if (active.get())
                    try {
                        provider = future.get()
                        provider?.bindToLifecycle(
                            owner,
                            CameraSelector.DEFAULT_FRONT_CAMERA,
                            preview,
                            analyzer,
                        )
                    } catch (_: Exception) {
                        failed = true
                    }
            },
            main,
        )
        onDispose {
            active.set(false)
            analyzer.clearAnalyzer()
            provider?.unbind(preview, analyzer)
            worker.shutdown()
        }
    }
}
