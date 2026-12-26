package com.example

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.example.registration.FaceExtractionResult
import com.example.registration.FaceStage
import com.example.ui.registration.NativeFace
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class FaceDeviceTest {
    @Test
    fun detectorRejectsBlankImageAndRequiresLiveCamera() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val engine = NativeFace.shared(context)
        val bitmap = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, bytes)
        bitmap.recycle()
        val result = engine.extractPhotoDescriptor(bytes.toByteArray())
        assertEquals("one_face", (result as FaceExtractionResult.BlockedByExternalProvider).reasonCode)
        val live = engine.extractLiveStage(FaceStage.FACE, "front", emptyList(), emptyList())
        assertEquals("camera_required", live.reasonCode)
    }
}
