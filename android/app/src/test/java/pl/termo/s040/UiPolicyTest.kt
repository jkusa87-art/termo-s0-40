package pl.termo.s040

import org.junit.Assert.*
import org.junit.Test

class UiPolicyTest {
    @Test fun noFrameDisablesImageAndCameraActions() {
        for (key in listOf("shutter", "rotate", "palette", "emissivity", "area", "record", "snapshot", "range", "fullscreen", "share")) {
            assertFalse(key, ControlPolicy.enabled(key, false, false))
            assertTrue(key, ControlPolicy.enabled(key, true, false))
        }
        assertTrue(ControlPolicy.enabled("log", false, false))
        assertTrue(ControlPolicy.enabled("record", false, true))
    }

    @Test fun languagesAndFallback() {
        assertEquals(14, I18n.Lang.entries.size)
        assertEquals(I18n.Lang.EN, I18n.resolve(null, "ja"))
        assertEquals(I18n.Lang.DE, I18n.resolve(null, "de"))
        assertEquals(I18n.Lang.PL, I18n.resolve("pl", "en"))
        assertNotEquals(I18n.lookup("rec_empty", I18n.Lang.EN), I18n.lookup("rec_empty", I18n.Lang.DE))
        for (l in I18n.Lang.entries) {
            assertFalse(I18n.lookup("connect_hint", l).isBlank())
            assertFalse(I18n.lookup("theme_system", l).isBlank())
            assertFalse(I18n.lookup("permission", l).isBlank())
        }
    }
}
