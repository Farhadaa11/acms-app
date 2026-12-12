package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name and official branding text from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ACMS Citizen", context.getString(R.string.app_name))
        assertEquals("امارت اسلامی افغانستان", context.getString(R.string.official_emirate_title))
    }
}
