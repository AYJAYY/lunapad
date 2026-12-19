package com.lunapad.data

import org.json.JSONArray
import org.json.JSONObject

/** Backup file format: {"app":"Lunapad","version":1,"notes":[...]} */
object Backup {
    fun toJson(notes: List<Note>): String {
        val arr = JSONArray()
        notes.forEach {
            arr.put(JSONObject().put("id", it.uuid).put("body", it.body).put("pinned", it.pinned)
                .put("created", it.createdAt).put("updated", it.updatedAt))
        }
        return JSONObject().put("app", "Lunapad").put("version", 1).put("notes", arr).toString(2)
    }

    /** Throws IllegalArgumentException if the text isn't a Lunapad (or older AquaPad) backup. */
    fun fromJson(json: String): List<Note> {
        val root = try { JSONObject(json) } catch (e: Exception) { throw IllegalArgumentException("Not a valid backup file") }
        if (root.optString("app") !in setOf("Lunapad", "AquaPad")) throw IllegalArgumentException("Not a Lunapad backup")
        val arr = root.optJSONArray("notes") ?: throw IllegalArgumentException("Backup has no notes")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Note(
                uuid = o.getString("id"), body = o.optString("body"), pinned = o.optBoolean("pinned"),
                createdAt = o.optLong("created"), updatedAt = o.optLong("updated"),
            )
        }
    }
}
