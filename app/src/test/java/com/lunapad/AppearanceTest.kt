package com.lunapad

import com.lunapad.ui.theme.Appearance
import com.lunapad.ui.theme.Scheme
import com.lunapad.ui.theme.Wallpaper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    @Test fun migratesTheOldThemeSetting() {
        assertEquals(Scheme.RoyaleNoir, Appearance.from(null, null, true, "Dark").scheme)
        assertEquals(Scheme.Blue, Appearance.from(null, null, true, "Light").scheme)
        assertEquals(Scheme.Blue, Appearance.from(null, null, true, "System").scheme)
        assertEquals(Scheme.Blue, Appearance.from(null, null, true, null).scheme)
        // A saved scheme wins over the legacy value.
        assertEquals(Scheme.Silver, Appearance.from("Silver", null, true, "Dark").scheme)
    }

    @Test fun eachSchemeBringsItsWallpaper() {
        val pairs = mapOf(Scheme.Blue to Wallpaper.Hill, Scheme.OliveGreen to Wallpaper.Autumn, Scheme.Silver to Wallpaper.Azure, Scheme.RoyaleNoir to Wallpaper.Night)
        for ((s, w) in pairs) {
            assertEquals(w, Appearance.from(s.name, null, true, null).wallpaper)
            assertEquals(w, Appearance().withScheme(s).wallpaper)
        }
        // A wallpaper picked separately is kept, and unknown values fall back.
        assertEquals(Wallpaper.Night, Appearance.from("Blue", "Night", true, null).wallpaper)
        assertEquals(Wallpaper.Hill, Appearance.from("nonsense", "nonsense", false, null).wallpaper)
        assertTrue(!Appearance.from("Blue", null, false, null).bootScreen)
        // Only Royale Noir is dark; only Silver needs dark status-bar icons.
        assertEquals(listOf(Scheme.RoyaleNoir), Scheme.entries.filter { it.colors.dark })
        assertEquals(listOf(Scheme.Silver), Scheme.entries.filter { !it.colors.statusBarDark })
    }
}
