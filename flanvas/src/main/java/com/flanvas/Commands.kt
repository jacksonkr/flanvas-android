package com.flanvas

import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds the JavaScript that FlanvasView runs in the page, and reads what comes back.
 * Kept free of Android views so it can be unit tested on the JVM.
 */
object Commands {
    /** A call into the page's bridge (Flanvas src/control.js): flanvasBridge.call("gotoAndPlay", ["intro", ""]). */
    fun script(command: String, args: List<Any?>): String =
        "window.flanvasBridge ? flanvasBridge.call(${JSONObject.quote(command)}, ${toJson(args)}) : null"

    fun toJson(args: List<Any?>): String = JSONArray(args.map { JSONObject.wrap(it) ?: JSONObject.NULL }).toString()

    /** The value or error of a command. */
    data class Result(val value: Any?, val error: String?)

    /**
     * WebView.evaluateJavascript hands back the script's value as JSON: here a JSON string literal
     * holding the bridge's own JSON answer, {"ok": true, "value": ...} or {"ok": false, "error": "..."}.
     */
    fun parseResult(raw: String?): Result {
        if (raw == null || raw == "null" || raw == "undefined") return Result(null, "The movie isn't loaded (no flanvasBridge in the page)")
        return try {
            val inner = JSONArray("[$raw]").getString(0)
            val o = JSONObject(inner)
            if (o.optBoolean("ok")) Result(unwrap(o.opt("value")), null) else Result(null, o.optString("error", "error"))
        } catch (e: Exception) {
            Result(null, "Unexpected result from the page: $raw")
        }
    }

    /** A message the page posts: {"type": "ready" | "event" | "error", ...}. */
    data class Message(val type: String, val name: String?, val data: Any?, val info: JSONObject?, val message: String?)

    fun parseMessage(json: String): Message? = try {
        val o = JSONObject(json)
        Message(
            type = o.optString("type"),
            name = if (o.has("name")) o.optString("name") else null,
            data = unwrap(o.opt("data")),
            info = o.optJSONObject("info"),
            message = if (o.has("message")) o.optString("message") else null
        )
    } catch (e: Exception) {
        null
    }

    /** JSON values as plain Kotlin: maps, lists, strings, numbers, booleans and null. */
    fun unwrap(v: Any?): Any? = when (v) {
        null, JSONObject.NULL -> null
        is JSONObject -> v.keys().asSequence().associateWith { unwrap(v.opt(it)) }
        is JSONArray -> (0 until v.length()).map { unwrap(v.opt(it)) }
        // some org.json versions read decimals as BigDecimal; Android's gives Double
        is java.math.BigDecimal -> v.toDouble()
        is java.math.BigInteger -> v.toLong()
        else -> v
    }
}
