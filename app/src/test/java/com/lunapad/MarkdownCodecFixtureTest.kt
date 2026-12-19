package com.lunapad

import com.lunapad.data.Note
import com.lunapad.doc.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The web app has its own copy of the codec (web/js/codec.js). Both are checked against the same cases in
 * shared/codec-cases.json, so a note saved on one reads identically on the other.
 */
class MarkdownCodecFixtureTest {
    private fun rtJson(rt: RichText) = JSONObject()
        .put("text", rt.text)
        .put("paras", JSONArray(rt.paras.map { it.kind.name + if (it.checked) "+" else "" }))
        .put("runs", JSONArray(rt.runs.map { JSONArray(listOf(it.start, it.end, it.style.name, it.url ?: JSONObject.NULL)) }))

    private fun docJson(doc: Doc) = JSONArray(doc.blocks.map { b ->
        when (b) {
            is TextBlock -> rtJson(b.rt)
            is TableBlock -> JSONObject().put("rows", JSONArray(b.rows.map { r -> JSONArray(r.map(::rtJson)) }))
        }
    })

    @Test fun kotlinCodecMatchesSharedCases() {
        val file = listOf(File("../shared/codec-cases.json"), File("shared/codec-cases.json")).first { it.exists() }
        val cases = JSONArray(file.readText())
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val md = c.getString("md")
            val doc = MarkdownCodec.parse(md)
            assertEquals(md, c.getJSONArray("doc").toString(), docJson(doc).toString())
            assertEquals(md, c.getString("out"), MarkdownCodec.serialize(doc))
            assertEquals(md, c.getString("title"), Note.titleOf(md))
            assertEquals(md, c.getString("preview"), Note(uuid = "x", body = md, createdAt = 0, updatedAt = 0).preview)
        }
    }
}
