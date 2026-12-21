package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.SessionStorage
import com.example.localization.AcmsLanguage
import com.example.ui.registration.tr
import com.example.update.*

@Composable
internal fun UpdateGate(storage: SessionStorage): Boolean {
    val model: UpdateModel = viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    if (state.phase == Phase.OPEN) return true
    val prefs by storage.preferencesFlow.collectAsStateWithLifecycle(initialValue = null)
    val l = prefs?.language ?: AcmsLanguage.DARI
    val context = LocalContext.current
    var started by rememberSaveable { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    fun allowed() = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()
    fun install() {
        val file = state.file ?: return
        try {
            val uri =
                FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (_: Exception) {
            unavailable = true
        }
    }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (allowed()) install()
        }
    LaunchedEffect(state.phase) {
        if (state.phase == Phase.READY && !started) {
            started = true
            if (allowed()) install()
        }
    }
    val cyan = Color(0xFF63F5DB)
    val transition = rememberInfiniteTransition(label = "splash")
    val pulse by
        transition.animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(2400, easing = LinearEasing)),
            label = "rings",
        )
    CompositionLocalProvider(
        LocalLayoutDirection provides if (l.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF064DCF), Color(0xFF073387), Color(0xFF041C50))
                    )
                )
                .systemBarsPadding()
        ) {
            Canvas(Modifier.fillMaxSize()) {
                for (i in 0..5) drawCircle(
                    Color.White.copy(.06f),
                    size.width * (.48f + i * .105f),
                    Offset(0f, size.height),
                    style = Stroke(1.dp.toPx()),
                )
            }
            Column(
                Modifier.align(Alignment.Center)
                    .verticalScroll(rememberScrollState())
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.size(196.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        for (i in 0..1) {
                            val p = (pulse + i * .5f) % 1f
                            drawCircle(
                                cyan.copy((1f - p) * .6f),
                                size.width * (.33f + .16f * p),
                                style = Stroke(1.5.dp.toPx()),
                            )
                        }
                    }
                    Image(
                        painterResource(R.drawable.emblem_iea),
                        null,
                        Modifier.size(122.dp).background(Color.White, CircleShape).padding(10.dp),
                    )
                }
                Text(
                    "ACMS",
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 5.sp,
                    color = Color.White,
                )
                Text(
                    l.tr(
                        "خدمات کنسولی افغانستان",
                        "د افغانستان قونسلي خدمتونه",
                        "Afghanistan Consular Services",
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                val label =
                    when (state.phase) {
                        Phase.CHECK ->
                            l.tr("بررسی نسخهٔ برنامه…", "د نسخې کتنه…", "Checking for updates…")
                        Phase.DOWNLOAD ->
                            l.tr("دریافت نسخهٔ جدید", "نوې نسخه کښته کېږي", "Downloading update") +
                                "  ${state.percent}%"
                        Phase.FAILED ->
                            l.tr(
                                "بررسی یا دریافت نسخه ممکن نشد. اتصال را بررسی کنید.",
                                "نسخه ترلاسه نه شوه. اړیکه وګورئ.",
                                "Could not verify or download the update. Check your connection.",
                            )
                        Phase.READY ->
                            when {
                                unavailable ->
                                    l.tr(
                                        "نصاب باز نشد. دوباره تلاش کنید.",
                                        "نصب نه شو. بیا هڅه وکړئ.",
                                        "Installer unavailable. Try again.",
                                    )
                                allowed() ->
                                    l.tr(
                                        "برای ادامه، نصب نسخهٔ جدید را تأیید کنید.",
                                        "د دوام لپاره نوې نسخه نصب کړئ.",
                                        "Install the new version to continue.",
                                    )
                                else ->
                                    l.tr(
                                        "برای ادامه، اجازهٔ نصب از ACMS را در تنظیمات فعال کنید.",
                                        "په امستنو کې له ACMS څخه د نصب اجازه ورکړئ.",
                                        "Allow installation from ACMS in settings to continue.",
                                    )
                            }
                        Phase.OPEN -> ""
                    }
                Text(label, color = Color.White, textAlign = TextAlign.Center)
                when (state.phase) {
                    Phase.CHECK ->
                        LinearProgressIndicator(color = cyan, trackColor = Color.White.copy(.2f))
                    Phase.DOWNLOAD ->
                        LinearProgressIndicator(
                            progress = { state.percent / 100f },
                            color = cyan,
                            trackColor = Color.White.copy(.2f),
                        )
                    Phase.READY,
                    Phase.FAILED ->
                        Button(
                            {
                                unavailable = false
                                when {
                                    state.phase == Phase.FAILED || state.file?.isFile != true -> {
                                        started = false
                                        model.checkVersion()
                                    }
                                    allowed() -> install()
                                    else ->
                                        try {
                                            permission.launch(
                                                Intent(
                                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                    Uri.parse("package:" + context.packageName),
                                                )
                                            )
                                        } catch (_: Exception) {
                                            unavailable = true
                                        }
                                }
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = cyan,
                                    contentColor = Color(0xFF04296E),
                                ),
                        ) {
                            Text(
                                when {
                                    state.phase == Phase.FAILED ->
                                        l.tr("تلاش مجدد", "بیا هڅه", "Retry")
                                    allowed() -> l.tr("نصب به‌روزرسانی", "نصب", "Install update")
                                    else -> l.tr("باز کردن تنظیمات", "امستنې", "Open settings")
                                }
                            )
                        }
                    Phase.OPEN -> Unit
                }
                Text(
                    "v" + BuildConfig.VERSION_NAME,
                    color = Color.White.copy(.72f),
                    fontSize = 13.sp,
                )
            }
        }
    }
    return false
}
