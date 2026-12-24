package pl.termo.s040

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withTagValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.hamcrest.CoreMatchers.equalTo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Uklad pelnego ekranu i banera na sztucznej klatce - to nie jest test kamery ani pomiaru. */
@RunWith(AndroidJUnit4::class)
class FullscreenTest {
    private fun frame(): ThermalFrame {
        val w = 256; val h = 192
        val raw = IntArray(w * h) { (it % w) * 16 + (it / w) }
        val lut = FloatArray(16384) { 20f + it / 256f }
        return ThermalFrame(w, h, raw, lut, 25.0, 25.0, 25.0, 0.98f, 1, 25f, 25f, raw.min(), raw.max(),
            raw.indices.minBy { raw[it] }, raw.indices.maxBy { raw[it] }, ShortArray(w * (h + 4)) { (it * 7).toShort() }, 1.0, 0.0)
    }

    private fun settle() { InstrumentationRegistry.getInstrumentation().waitForIdleSync(); SystemClock.sleep(1500) }

    private fun shot(name: String) {
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun checkNormal(a: MainActivity) {
        val root = a.window.decorView
        val bar = root.findViewWithTag<View>("banner")
        assertFalse(a.fullscreen)
        assertTrue(bar.isShown)
        assertEquals(a.resources.configuration.let { if (it.screenHeightDp < 480 && it.screenWidthDp >= 560) 32 else PakerAds.HEIGHT }.let { (it * a.resources.displayMetrics.density).toInt() }, bar.height)
        assertNotNull("ikona banera bez internetu", root.findViewWithTag<View>("adIcon"))
        val open = root.findViewWithTag<TextView>("adOpen")
        assertTrue("przycisk banera ucięty", open.right <= (open.parent as View).width && open.layout.getEllipsisCount(0) == 0)
        assertTrue(root.findViewWithTag<View>("settings").isShown)
        assertTrue(root.findViewWithTag<View>("cameraStatus").isShown)
        assertFalse(root.findViewWithTag<View>("exitFullscreen").isShown)
    }

    @Test fun measurementIsSavedToPublicDownloads() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { a ->
                val f = frame()
                val uri = a.exportMeasurement(f, "termo_test")
                assertNotNull(uri)
                try {
                    val bytes = a.contentResolver.openInputStream(uri!!)!!.use { it.readBytes() }
                    val n = f.source.size * 2
                    assertEquals(f.source[1], (bytes[2].toInt() and 0xFF or (bytes[3].toInt() shl 8)).toShort())
                    val tail = String(bytes, n, bytes.size - n, Charsets.UTF_8)
                    assertTrue(tail, tail.startsWith(MeasurementFile.MAGIC + "kamera="))
                    assertTrue(tail, tail.contains("zakresM=1.000") && tail.contains("obrot="))
                } finally { a.contentResolver.delete(uri!!, null, null) }
            }
        }
    }

    @Test fun imageCoversWholeScreenAndBackRestoresLayout() {
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("termo", Context.MODE_PRIVATE)
            .edit().clear().putString("lang", "pl").putString("theme", "dark").commit()
        // Jednorazowy dymek systemu o pelnym ekranie zabiera fokus; na emulatorze oznaczamy go jako przeczytany.
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("settings put secure immersive_mode_confirmations confirmed").close()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settle()
            scenario.onActivity { a ->
                a.window.decorView.findViewWithTag<View>("emptyState").visibility = View.GONE
                a.window.decorView.findViewWithTag<ThermalView>("thermalView").setFrame(frame())
            }
            settle(); shot("1_zwykly")
            scenario.onActivity { checkNormal(it) }
            for (exit in listOf("button", "back")) {
                scenario.onActivity { it.enterFullscreen(true) }
                settle(); shot("2_pelny_ekran_$exit")
                scenario.onActivity { a ->
                    val root = a.window.decorView
                    val v = root.findViewWithTag<ThermalView>("thermalView")
                    val at = IntArray(2).also { v.getLocationOnScreen(it) }
                    val screen = a.windowManager.maximumWindowMetrics.bounds
                    assertEquals(0, at[0]); assertEquals(0, at[1])
                    assertEquals(screen.width(), v.width); assertEquals(screen.height(), v.height)
                    for (t in listOf("banner", "settings", "cameraStatus", "log")) assertFalse(t, root.findViewWithTag<View>(t).isShown)
                    assertTrue(root.findViewWithTag<View>("exitFullscreen").isShown)
                    assertTrue(v.captureHeight < v.height)
                }
                if (exit == "back") pressBack() else onView(withTagValue(equalTo<Any>("exitFullscreen"))).perform(click())
                settle()
                scenario.onActivity { checkNormal(it) }
            }
            shot("3_po_wyjsciu")
        }
    }
}
