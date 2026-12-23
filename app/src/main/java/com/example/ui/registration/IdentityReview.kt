package com.example.ui.registration

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.util.Base64
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.localization.AcmsLanguage
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun documentImage(bytes: ByteArray): String = withContext(Dispatchers.Default) {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    require(opts.outWidth > 0 && opts.outHeight > 0)
    opts.inSampleSize = 1
    while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > 2048) opts.inSampleSize *= 2
    opts.inJustDecodeBounds = false
    val original = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts))
    val orientation = runCatching { ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)
    val image = original.rotate(when (orientation) { 3, 4 -> 180; 5, 6 -> 90; 7, 8 -> 270; else -> 0 }, orientation in listOf(2, 4, 5, 7))
    try {
        val out = ByteArrayOutputStream()
        for (quality in listOf(90, 78, 64, 50, 36)) {
            out.reset()
            check(image.compress(Bitmap.CompressFormat.JPEG, quality, out))
            if (out.size() <= 1500000) return@withContext "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }
        error("document too large")
    } finally {
        if (image !== original) image.recycle()
        original.recycle()
    }
}

@Composable
internal fun IdentityReviewCard(status: String?, language: AcmsLanguage, note: String? = null) {
    val waiting = status == "PENDING" || status == "UNDER_REVIEW"
    val title = when(status) {
        "APPROVED" -> language.tr("هویت شما تأیید شد","ستاسو هویت تایید شو","Identity verified")
        "REJECTED" -> language.tr("مدارک تأیید نشد","اسناد تایید نه شول","Documents not approved")
        "RESUBMISSION_REQUIRED" -> language.tr("مدارک نیاز به اصلاح دارد","اسناد سم کړئ","Please update your documents")
        else -> language.tr("منتظر تأیید کارشناس","د کارپوه تایید ته منتظر","Awaiting review")
    }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (waiting) {
                val pulse by rememberInfiniteTransition(label="review").animateFloat(
                    initialValue=.82f, targetValue=1f, animationSpec=infiniteRepeatable(tween(1000), RepeatMode.Reverse),label="pulse")
                CircularProgressIndicator(Modifier.size(56.dp).graphicsLayer { scaleX=pulse; scaleY=pulse }, strokeWidth=4.dp)
            }
            Text(title, fontWeight=FontWeight.Bold, style=MaterialTheme.typography.titleLarge)
            if (waiting) Text(language.tr("مدارک شما در صف بررسی است. می‌توانید بعداً برگردید.","ستاسو اسناد د کتنې په کتار کې دي.","Your documents are queued. You can return later."))
            if (!note.isNullOrBlank()) Text(note)
        }
    }
}
