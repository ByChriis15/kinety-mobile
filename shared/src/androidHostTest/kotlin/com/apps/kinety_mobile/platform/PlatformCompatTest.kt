package com.apps.kinety_mobile.platform

import com.apps.kinety_mobile.platform.http.urlEncode
import com.apps.kinety_mobile.platform.json.JSONArray
import com.apps.kinety_mobile.platform.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Las capas comunes deben responder igual que las APIs de Java/Android que reemplazan. */
class PlatformCompatTest {

    private val sample = """
        {"id":"iss_1","title":"Arreglar \"login\"\nya","count":3,"big":12345678901,"ratio":0.5,
         "whole":2.0,"flag":true,"flagText":"TRUE","nothing":null,"numText":"42",
         "nested":{"name":"Kinety","tags":["a","b",null,7]},"list":[{"x":1},{"x":2}]}
    """.trimIndent()

    @Test
    fun jsonObject_readsLikeOrgJson() {
        val ours = JSONObject(sample)
        val real = org.json.JSONObject(sample)
        for (key in listOf("id", "title", "count", "big", "ratio", "flag", "nothing", "numText", "missing")) {
            if (key != "nothing") {
                assertEquals("optString($key)", real.optString(key), ours.optString(key))
                assertEquals("optString($key, fb)", real.optString(key, "fb"), ours.optString(key, "fb"))
            }
            assertEquals("optInt($key)", real.optInt(key, -1), ours.optInt(key, -1))
            assertEquals("optLong($key)", real.optLong(key, -1), ours.optLong(key, -1))
            assertEquals("optBoolean($key)", real.optBoolean(key, false), ours.optBoolean(key, false))
            assertEquals("isNull($key)", real.isNull(key), ours.isNull(key))
            assertEquals("has($key)", real.has(key), ours.has(key))
        }
        // Android (no la librería org.json de referencia) devuelve "null" para un null de JSON:
        // la app ya lo limpia con optCleanString, así que la capa común lo mantiene.
        assertEquals("null", ours.optString("nothing"))
        assertEquals(real.optBoolean("flagText"), ours.optBoolean("flagText"))
        assertEquals("Kinety", ours.optJSONObject("nested")?.optString("name"))
        assertNull(ours.optJSONObject("id"))
        val tags = ours.getJSONObject("nested").getJSONArray("tags")
        assertEquals(4, tags.length())
        assertEquals("b", tags.getString(1))
        assertTrue(tags.isNull(2))
        assertEquals(7, tags.getInt(3))
        assertEquals(2, ours.getJSONArray("list").getJSONObject(1).getInt("x"))
    }

    @Test
    fun jsonObject_writesValidJsonThatRoundTrips() {
        val ours = JSONObject()
            .put("text", "línea\n\"comillas\" \\ tab\t")
            .put("int", 5)
            .put("double", 2.0)
            .put("bool", false)
            .put("null", JSONObject.NULL)
            .put("removed", null)
            .put("arr", JSONArray(listOf("a", 1, true)))
        val reparsed = org.json.JSONObject(ours.toString())
        assertEquals("línea\n\"comillas\" \\ tab\t", reparsed.getString("text"))
        assertEquals(5, reparsed.getInt("int"))
        assertEquals(2.0, reparsed.getDouble("double"), 0.0)
        assertFalse(reparsed.getBoolean("bool"))
        assertTrue(reparsed.isNull("null"))
        assertFalse(reparsed.has("removed"))
        assertEquals(3, reparsed.getJSONArray("arr").length())
        assertEquals("{\"a\":1}", JSONObject().put("a", 1).toString())
    }

    @Test
    fun sha256_matchesMessageDigest() {
        for (input in listOf("", "abc", "123456", "contraseña segura ñ", "x".repeat(1000))) {
            val expected = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
                .joinToString("") { "%02x".format(it) }
            assertEquals(expected, Sha256.hex(input))
        }
    }

    @Test
    fun urlEncode_matchesUrlEncoder() {
        for (input in listOf("hola mundo", "a+b=c&d", "ñandú/ä?#", "peer_123-x.y*z~")) {
            assertEquals(URLEncoder.encode(input, "UTF-8"), urlEncode(input))
        }
    }

    @Test
    fun formatUtcDate_matchesSimpleDateFormat() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        for (millis in listOf(0L, 1_700_000_000_000L, 1_798_761_599_000L)) {
            assertEquals(sdf.format(Date(millis)), formatUtcDate(millis))
        }
    }

    @Test
    fun formatOneDecimal_matchesStringFormat() {
        for (value in listOf(0.0, 1.04, 1.05, 2.5, 12.345, 999.99)) {
            assertEquals(String.format(Locale.US, "%.1f", value), formatOneDecimal(value))
        }
    }

    @Test
    fun parseColor_handlesHexAndNames() {
        assertEquals(0xFFA33C59.toInt(), parseColorArgb("#A33C59"))
        assertEquals(0x80FF0000.toInt(), parseColorArgb("#80FF0000"))
        assertEquals(0xFF0000FF.toInt(), parseColorArgb("blue"))
        assertTrue(runCatching { parseColorArgb("#ABC") }.isFailure)
    }
}
