package com.lunapad

import com.lunapad.ui.theme.ToolIcon
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The app's toolbar icons must match shared/tool-icons.json, which the web app also uses. */
class ToolIconsTest {
    @Test fun iconsMatchSharedFile() {
        val file = listOf(File("../shared/tool-icons.json"), File("shared/tool-icons.json")).first { it.exists() }
        val json = JSONObject(file.readText()).apply { remove("_about") }
        assertEquals(json.keySet(), ToolIcon.entries.map { it.key }.toSet())
        for (icon in ToolIcon.entries) {
            val parts = json.getJSONArray(icon.key)
            assertEquals(icon.key, parts.length(), icon.parts.size)
            for (i in 0 until parts.length()) {
                val p = parts.getJSONArray(i)
                assertEquals(icon.key, p.getString(0) to p.getString(1), icon.parts[i])
            }
        }
    }
}
