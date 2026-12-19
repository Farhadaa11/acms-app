@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example

import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.localization.AcmsLanguage
import org.json.JSONObject

private class GuideAnchor(val requester: BringIntoViewRequester) {
    var bounds by mutableStateOf(Rect.Zero)
}
private val LocalTargets = staticCompositionLocalOf<MutableMap<String, GuideAnchor>?> { null }

fun Modifier.guideTarget(id: String) = composed {
    val targets = LocalTargets.current ?: return@composed this
    val anchor = remember { GuideAnchor(BringIntoViewRequester()) }
    DisposableEffect(targets, id) {
        targets[id] = anchor
        onDispose { if (targets[id] === anchor) targets.remove(id) }
    }
    bringIntoViewRequester(anchor.requester).onGloballyPositioned {
        anchor.bounds = it.boundsInRoot()
    }
}

@Composable
fun VoiceGuide(route: String?, language: AcmsLanguage, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("voice-guide", 0) }
    val strings = remember {
        context.assets.open("guide/guide.json").bufferedReader().use { JSONObject(it.readText()) }
    }
    val locale = when (language) {
        AcmsLanguage.IRAN -> "ir"
        AcmsLanguage.DARI -> "fa"
        AcmsLanguage.PASHTO -> "ps"
        AcmsLanguage.ENGLISH -> "en"
    }
    fun label(key: String) = strings.getJSONObject("labels").getJSONObject(key).getString(locale)
    val targets = remember { mutableStateMapOf<String, GuideAnchor>() }
    val order = when (route) {
        AcmsRoutes.ROUTE_WELCOME -> listOf("language", "enter", "register", "services")
        AcmsRoutes.ROUTE_LOGIN -> listOf("language", "username", "password", "login", "register", "verify", "submit")
        AcmsRoutes.ROUTE_REGISTER -> listOf("trackType", "fullName", "father", "phone", "birth", "gender", "nationality", "country", "city", "address", "postal", "documentId", "username", "newPassword", "repeatPassword", "email", "photo", "documentPhoto", "consent", "photoFee", "identity", "verify", "submit")
        AcmsRoutes.ROUTE_PORTAL -> listOf("profile", "services", "account", "appointments", "messages", "identity", "devices", "refresh", "logout")
        AcmsRoutes.ROUTE_FORGOT_PASSWORD -> listOf("username", "verify", "newPassword", "repeatPassword", "submit")
        AcmsRoutes.ROUTE_ACCOUNT -> listOf("refresh", "fullName", "father", "phone", "birth", "password", "newPassword", "repeatPassword", "submit")
        AcmsRoutes.ROUTE_DEVICES -> listOf("refresh", "devices")
        AcmsRoutes.ROUTE_APPOINTMENTS -> listOf("refresh", "consulate", "serviceId", "days", "slots")
        AcmsRoutes.ROUTE_MESSAGES_TRANSFERS -> listOf("refresh", "form", "submit")
        AcmsRoutes.ROUTE_BIOMETRICS -> listOf("serviceId", "identity", "verify", "submit")
        AcmsRoutes.ROUTE_CASES -> listOf("refresh", "search", "form", "submit")
        AcmsRoutes.ROUTE_OFFICIAL_FORM -> listOf("refresh", "photo", "submit")
        AcmsRoutes.ROUTE_BILLING -> listOf("refresh", "form", "payments", "submit")
        else -> emptyList()
    }
    // Snapshot the controls of this screen when the tour starts. A recomposition
    // or a keyboard-induced layout change must never renumber active steps.
    var steps by remember(route) { mutableStateOf(emptyList<String>()) }
    var index by remember(route) { mutableIntStateOf(-1) }
    var muted by remember { mutableStateOf(prefs.getBoolean("muted", false)) }
    var hidden by remember { mutableStateOf(prefs.getBoolean("hidden", false)) }
    val id = steps.getOrNull(index)
    val anchor = targets[id]
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalTargets provides targets) { content() }
        if (order.isEmpty()) return@Box
        if (id == null) {
            FilledTonalButton(
                enabled = order.any { it in targets },
                onClick = {
                    steps = order.filter { it in targets }
                    index = 0
                },
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(10.dp)
            ) { Text(if (hidden) "?" else label("guide")) }
            return@Box
        }
        BackHandler { index = -1 }
        if (anchor == null) {
            // If navigation or a form transition removes a control, do not advance silently.
            TextButton(onClick = { index = -1 }, modifier = Modifier.align(Alignment.BottomCenter).systemBarsPadding()) {
                Text(label("wait") + " · " + label("skip"))
            }
            return@Box
        }
        val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        LaunchedEffect(anchor) {
            keyboard?.hide()
            anchor.requester.bringIntoView()
        }
        val bounds = anchor.bounds.inflate(4f)
        val audio = remember(id, locale) { MediaPlayer() }
        var playing by remember(audio) { mutableStateOf(false) }
        fun toggle() {
            if (playing) audio.pause() else {
                muted = false
                prefs.edit().putBoolean("muted", false).apply()
                audio.start()
            }
            playing = !playing
        }
        DisposableEffect(audio) {
            context.assets.openFd("guide/$locale-$id.mp3").use {
                audio.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            audio.setOnErrorListener { _, _, _ -> playing = false; true }
            audio.prepare()
            audio.setOnCompletionListener { playing = false }
            if (!muted) toggle()
            onDispose { audio.release() }
        }
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (playing) toggle() }
        BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        }) {
            val below = bounds.center.y < constraints.maxHeight / 2f
            val space = if (below) constraints.maxHeight - bounds.bottom else bounds.top
            val density = androidx.compose.ui.platform.LocalDensity.current
            Canvas(Modifier.fillMaxSize()) {
                val radius = CornerRadius(14.dp.toPx())
                val hole = Path().apply { addRoundRect(RoundRect(bounds, radius)) }
                clipPath(hole, ClipOp.Difference) { drawRect(Color(0xCF05182C)) }
                val accent = Color(0xFF60EAD7)
                drawPath(hole, accent, style = Stroke(3.dp.toPx()))
                val sign = if (below) 1 else -1
                val tip = Offset(bounds.center.x, if (below) bounds.bottom + 5 else bounds.top - 5)
                val d = 10.dp.toPx()
                drawLine(accent,tip,tip + Offset(0f,sign*3*d),4.dp.toPx())
                for (x in listOf(-d,d)) drawLine(accent,tip,tip+Offset(x,sign*d),4.dp.toPx())
            }
            key(id) {
                val visible = remember { androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true } }
                androidx.compose.animation.AnimatedVisibility(
                    visibleState = visible, enter = fadeIn() + scaleIn(initialScale = .9f),
                    modifier = Modifier.align(if (below) Alignment.BottomCenter else Alignment.TopCenter)
                        .systemBarsPadding().padding(10.dp)
                        .heightIn(max = with(density) { space.toDp() - 48.dp }.coerceAtLeast(100.dp))
                ) {
                    Card(shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(16.dp)) {
                            Text(label("guide") + "   " + (index+1) + " / " + steps.size, style = MaterialTheme.typography.titleMedium)
                            LinearProgressIndicator(progress = { (index+1f)/steps.size }, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
                            Text(strings.getJSONObject("steps").getJSONObject(id).getString(locale))
                            Row {
                                TextButton(onClick = ::toggle) { Text(label(if (playing) "pause" else "play")) }
                                TextButton(onClick = {
                                    audio.pause()
                                    audio.seekTo(0)
                                    playing = false
                                    muted = true
                                    prefs.edit().putBoolean("muted",true).apply()
                                }) { Text(label("stop")) }
                            }
                            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(onClick = { index = -1 }) { Text(label("skip")) }
                                TextButton(onClick = { index-- }, enabled = index > 0) { Text(label("back")) }
                                Button(onClick = { index = if (index == steps.lastIndex) -1 else index+1 }) {
                                    Text(label(if (index == steps.lastIndex) "done" else "next"))
                                }
                            }
                            TextButton(onClick = {
                                hidden = !hidden
                                prefs.edit().putBoolean("hidden",hidden).apply()
                                index = -1
                            }) { Text(if (hidden) label("start") else label("never")) }
                        }
                    }
                }
            }
        }
    }
}
