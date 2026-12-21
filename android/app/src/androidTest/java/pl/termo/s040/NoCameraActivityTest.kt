package pl.termo.s040

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.hardware.usb.UsbManager
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withTagValue
import androidx.test.espresso.matcher.ViewMatchers.withText
import org.hamcrest.CoreMatchers.equalTo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Real Activity on emulator without USB devices; no synthetic image or fake camera. */
@RunWith(AndroidJUnit4::class)
class NoCameraActivityTest {
    private fun tag(value: String) = withTagValue(equalTo<Any>(value))
    private fun checkNoCamera(a: MainActivity) {
        val root = a.window.decorView
        assertEquals(View.VISIBLE, root.findViewWithTag<View>("emptyState").visibility)
        assertNull(root.findViewWithTag<ThermalView>("thermalView").current())
        for (key in listOf("shutter", "rotate", "palette", "emissivity", "area", "record", "snapshot", "range")) {
            assertFalse(key, root.findViewWithTag<Button>(key).isEnabled)
        }
        for (key in listOf("log", "retry", "language", "theme", "settings")) assertTrue(key, root.findViewWithTag<Button>(key).isEnabled)
    }

    @Test fun noCameraLandscapeLanguageThemeAndBack() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val usb = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        assertFalse("This test must run without a USB camera", usb.deviceList.values.any { CameraModels.candidateScore(it) > 0 })
        val prefs = ctx.getSharedPreferences("termo", Context.MODE_PRIVATE)
        prefs.edit().clear().putString("lang", "en").commit()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { a ->
                checkNoCamera(a)
                assertEquals(Configuration.ORIENTATION_LANDSCAPE, a.resources.configuration.orientation)
                assertEquals(I18n.t("no_camera"), a.window.decorView.findViewWithTag<TextView>("cameraStatus").text.toString())
            }
            onView(tag("retry")).perform(click())
            scenario.onActivity { checkNoCamera(it) }
            onView(tag("theme")).perform(click())
            onView(withText("Dark")).perform(click())
            assertEquals("dark", prefs.getString("theme", null))
            onView(tag("theme")).perform(click())
            onView(withText("Light")).perform(click())
            assertEquals("light", prefs.getString("theme", null))
            onView(tag("theme")).perform(click())
            onView(withText("Follow system")).perform(click())
            assertEquals("system", prefs.getString("theme", null))
            onView(tag("language")).perform(click())
            onView(withText("🇩🇪 Deutsch")).perform(click())
            assertEquals("de", prefs.getString("lang", null))
            scenario.onActivity { a ->
                checkNoCamera(a)
                assertEquals("Keine USB-Kamera", a.window.decorView.findViewWithTag<TextView>("cameraStatus").text.toString())
                a.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            }
            // Existing sensor-landscape behavior includes both landscape directions.
            scenario.onActivity { a ->
                assertEquals(Configuration.ORIENTATION_LANDSCAPE, a.resources.configuration.orientation)
                checkNoCamera(a)
            }
            onView(tag("settings")).perform(click())
            pressBack() // dismiss dialog, not the application
            scenario.onActivity { checkNoCamera(it) }
        }
    }
}
