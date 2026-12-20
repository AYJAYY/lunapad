package com.lunapad.ui.theme

import android.content.Context

/** XP's colour schemes, plus Royale Noir. Each comes with a matching wallpaper. */
enum class Scheme(val label: String, val wallpaper: Wallpaper) {
    Blue("Blue (default)", Wallpaper.Hill),
    OliveGreen("Olive Green", Wallpaper.Autumn),
    Silver("Silver", Wallpaper.Azure),
    RoyaleNoir("Royale Noir", Wallpaper.Night);

    val colors: LunaColors
        get() = when (this) { Blue -> LunaBlue; OliveGreen -> com.lunapad.ui.theme.OliveGreen; Silver -> com.lunapad.ui.theme.Silver; RoyaleNoir -> com.lunapad.ui.theme.RoyaleNoir }
}

enum class Wallpaper(val label: String) {
    Hill("Coastline"), Autumn("Harvest"), Azure("Still Water"), Night("Midnight"), None("(None)")
}

/** What Display Properties controls. */
data class Appearance(val scheme: Scheme = Scheme.Blue, val wallpaper: Wallpaper = scheme.wallpaper, val bootScreen: Boolean = true) {
    /** Picking a scheme also brings its wallpaper, like an XP theme; the wallpaper can be changed afterwards. */
    fun withScheme(s: Scheme) = copy(scheme = s, wallpaper = s.wallpaper)

    companion object {
        private const val PREFS = "lunapad_prefs"

        /** Reads saved values; [legacyMode] is the old Auto/Light/Dark setting ("System", "Light", "Dark"). */
        fun from(scheme: String?, wallpaper: String?, boot: Boolean, legacyMode: String?): Appearance {
            val s = Scheme.entries.firstOrNull { it.name == scheme }
                ?: if (legacyMode == "Dark") Scheme.RoyaleNoir else Scheme.Blue
            val w = Wallpaper.entries.firstOrNull { it.name == wallpaper } ?: s.wallpaper
            return Appearance(s, w, boot)
        }

        fun load(ctx: Context): Appearance {
            val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return from(p.getString("scheme", null), p.getString("wallpaper", null), p.getBoolean("boot_screen", true), p.getString("theme_mode", null))
        }

        fun save(ctx: Context, a: Appearance) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("scheme", a.scheme.name).putString("wallpaper", a.wallpaper.name)
                .putBoolean("boot_screen", a.bootScreen).remove("theme_mode").apply()
        }
    }
}
