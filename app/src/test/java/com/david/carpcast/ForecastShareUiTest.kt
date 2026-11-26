package com.david.carpcast

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.david.carpcast.journal.SharedForecast
import com.david.carpcast.ui.ForecastShareButton
import com.david.carpcast.ui.HourlyEntry
import com.david.carpcast.ui.theme.CarpCastTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "es-rES-w411dp-h891dp-xhdpi", shadows = [WindowsFileProviderPathsShadow::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ForecastShareUiTest {
    @get:Rule val compose = createComposeRule()
    @org.junit.After fun resetLogOutput() { org.robolectric.shadows.ShadowLog.stream = null }

    @Test fun previewCreatesAReadablePngAndAChooserWithoutSendingAnything() {
        val app = RuntimeEnvironment.getApplication()
        org.robolectric.shadows.ShadowLog.stream = System.out
        val data = SharedForecast("2026-03-15", "carp", "2026-03-14T12:00:00Z", 64,
            listOf("10:00 – 12:00" to 70), listOf(HourlyEntry("2026-03-15T10:00:00Z",
                temperature = 18.0, precipitation = 0.0, windSpeed = 9.0, weatherCode = 0)), null)
        compose.setContent { CarpCastTheme { ForecastShareButton(data) } }
        compose.onNodeWithText("Compartir pronóstico").performClick()
        compose.onNodeWithText("Vista previa antes de compartir").assertExists()
        compose.onNodeWithText("No hay coordenadas guardadas para este pronóstico.").assertExists()
        compose.onNodeWithText("Compartir", useUnmergedTree = true).assertIsEnabled().performClick()
        var chooser: Intent? = null
        compose.waitUntil(10_000) {
            compose.waitForIdle()
            chooser = chooser ?: Shadows.shadowOf(app).nextStartedActivity
            chooser != null
        }
        assertEquals(Intent.ACTION_CHOOSER, chooser!!.action)
        @Suppress("DEPRECATION")
        val send = chooser!!.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/png", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertTrue(send.getStringExtra(Intent.EXTRA_TEXT)!!.contains("64/100"))
        assertFalse(send.getStringExtra(Intent.EXTRA_TEXT)!!.contains("google.com/maps"))
        @Suppress("DEPRECATION")
        val uri = send.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)!!
        assertEquals("content", uri.scheme)
        assertEquals(uri, send.clipData!!.getItemAt(0).uri)
        val bitmap = app.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) }!!
        assertEquals(1080, bitmap.width)
        assertTrue(bitmap.height > 100)
        bitmap.recycle()
    }
}
