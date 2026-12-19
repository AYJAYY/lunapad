package com.lunapad.ui.theme

import android.content.Context

enum class ThemeMode(val label: String) {
    System("Appearance: Auto"), Light("Appearance: Light"), Dark("Appearance: Dark");

    fun next() = entries[(ordinal + 1) % entries.size]

    companion object {
        private const val PREFS = "lunapad_prefs"
        private const val KEY = "theme_mode"
        fun load(ctx: Context): ThemeMode =
            entries.firstOrNull { it.name == ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) } ?: System
        fun save(ctx: Context, mode: ThemeMode) =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, mode.name).apply()
    }
}
