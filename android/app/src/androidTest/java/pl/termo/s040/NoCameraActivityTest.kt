package pl.termo.s040

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.hardware.usb.UsbManager
import android.graphics.Rect
import android.os.SystemClock
import android.view.Surface
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.platform.app.InstrumentationRegistry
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
        for (key in listOf("shutter", "rotate", "palette", "emissivity", "area", "record", "snapshot", "range", "fullscreen", "share")) {
            assertFalse(key, root.findViewWithTag<Button>(key).isEnabled)
        }
        for (key in listOf("log", "retry", "settings")) assertTrue(key, root.findViewWithTag<Button>(key).isEnabled)
    }

    /** Orientation changes are asynchronous even after ActivityScenario.onActivity returns.
     * Require the physical display rotation and stable visible button bounds before touch injection.
     */
    private fun awaitRotation(scenario: ActivityScenario<MainActivity>, expected: Int, tall: Boolean = false) {
        val deadline = SystemClock.elapsedRealtime() + 10_000
        var identical = 0
        var previous: Rect? = null
        while (SystemClock.elapsedRealtime() < deadline) {
            var current: Rect? = null
            scenario.onActivity { a ->
                val root = a.window.decorView
                val button = root.findViewWithTag<Button>("settings")
                val bounds = Rect()
                if (root.display?.rotation == expected &&
                    a.resources.configuration.orientation == (if (tall) Configuration.ORIENTATION_PORTRAIT else Configuration.ORIENTATION_LANDSCAPE) &&
                    root.hasWindowFocus() && (root.width > root.height) != tall &&
                    button.isShown && button.isEnabled && !button.isLayoutRequested &&
                    button.getGlobalVisibleRect(bounds) &&
                    bounds.width() >= button.width * 0.9f && bounds.height() >= button.height * 0.9f
                ) {
                    current = bounds
                }
            }
            identical = if (current != null && current == previous) identical + 1 else 0
            previous = current
            if (identical >= 3) {
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                return
            }
            SystemClock.sleep(150)
        }
        fail("Emulator did not settle into expected display rotation $expected")
    }

    @Test fun pictureFollowsPhone() {
        // kamera wpieta w telefon: poziomo bez zmian, pionowo cwierc obrotu, odwrocony poziom pol obrotu
        assertEquals(listOf(1, 0, 3, 2), listOf(Surface.ROTATION_0, Surface.ROTATION_90, Surface.ROTATION_180, Surface.ROTATION_270).map { pictureTurn(it) })
    }

    @Test fun portraitPutsButtonsUnderThePicture() {
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("termo", Context.MODE_PRIVATE).edit().clear().putString("lang", "pl").commit()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            fun box(a: MainActivity, key: String) = IntArray(2).let { p -> a.window.decorView.findViewWithTag<View>(key).run { getLocationOnScreen(p); Rect(p[0], p[1], p[0] + width, p[1] + height) } }
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            awaitRotation(scenario, Surface.ROTATION_0, true)
            scenario.onActivity { a ->
                val picture = box(a, "thermalView"); val button = box(a, "shutter")
                assertTrue("$picture $button", button.top >= picture.bottom && picture.width() > a.window.decorView.width * 9 / 10 && picture.height() > button.height() * 3)
                assertEquals(1, a.window.decorView.findViewWithTag<ThermalView>("thermalView").rotation90)
            }
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            awaitRotation(scenario, Surface.ROTATION_90)
            scenario.onActivity { a -> assertTrue(box(a, "shutter").left >= box(a, "thermalView").right); assertEquals(0, a.window.decorView.findViewWithTag<ThermalView>("thermalView").rotation90) }
        }
    }

    @Test fun noCameraLandscapeLanguageThemeAndBack() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val usb = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        assertFalse("This test must run without a USB camera", usb.deviceList.values.any { CameraModels.candidateScore(it) > 0 })
        val prefs = ctx.getSharedPreferences("termo", Context.MODE_PRIVATE)
        prefs.edit().clear().putString("lang", "en").commit()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { a -> a.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            awaitRotation(scenario, Surface.ROTATION_90)
            scenario.onActivity { a ->
                checkNoCamera(a)
                assertEquals(Configuration.ORIENTATION_LANDSCAPE, a.resources.configuration.orientation)
                assertEquals(I18n.t("no_camera"), a.window.decorView.findViewWithTag<TextView>("cameraStatus").text.toString())
            }
            onView(tag("retry")).perform(click())
            scenario.onActivity { checkNoCamera(it) }
            onView(tag("settings")).perform(click())
            onView(withText("Appearance")).perform(click(), click()) // one button: automatic, light, dark
            SystemClock.sleep(1800) // the menu closes by itself and applies the choice
            assertEquals("dark", prefs.getString("theme", null))
            onView(tag("settings")).perform(click())
            onView(withText("Appearance")).perform(click(), click()) // one button: automatic, light, dark
            SystemClock.sleep(1800) // the menu closes by itself and applies the choice
            assertEquals("light", prefs.getString("theme", null))
            onView(tag("settings")).perform(click())
            onView(withText("Appearance")).perform(click(), click()) // one button: automatic, light, dark
            SystemClock.sleep(1800) // the menu closes by itself and applies the choice
            assertEquals("system", prefs.getString("theme", null))
            onView(tag("settings")).perform(click())
            onView(withText("Language")).perform(click())
            onView(withText("Deutsch")).perform(scrollTo(), click())
            assertEquals("de", prefs.getString("lang", null))
            scenario.onActivity { a ->
                checkNoCamera(a)
                assertEquals("Keine USB-Kamera", a.window.decorView.findViewWithTag<TextView>("cameraStatus").text.toString())
            }
            onView(tag("settings")).perform(click())
            onView(withText("Darstellung")).check(matches(isDisplayed()))
            pressBack()
            scenario.onActivity { a -> a.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE }
            // Existing sensor-landscape behavior includes both landscape directions.
            awaitRotation(scenario, Surface.ROTATION_270)
            scenario.onActivity { a ->
                assertEquals(Configuration.ORIENTATION_LANDSCAPE, a.resources.configuration.orientation)
                checkNoCamera(a)
            }
            onView(tag("settings")).perform(click())
            onView(withText("Darstellung")).check(matches(isDisplayed()))
            pressBack() // dismiss dialog, not the application
            scenario.onActivity { checkNoCamera(it) }
        }
    }
}
