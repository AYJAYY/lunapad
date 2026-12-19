package com.lunapad.ui.editor

import android.content.Context

/** Editor settings that survive restarts. */
object EditorPrefs {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("lunapad_prefs", Context.MODE_PRIVATE)
    /** false (default): formatting shows as formatting; true: the Markdown symbols are shown too. */
    fun showMarkdown(ctx: Context) = prefs(ctx).getBoolean("show_markdown", false)
    fun setShowMarkdown(ctx: Context, show: Boolean) = prefs(ctx).edit().putBoolean("show_markdown", show).apply()
}
