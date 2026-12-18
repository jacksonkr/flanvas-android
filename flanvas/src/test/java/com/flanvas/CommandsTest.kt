package com.flanvas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandsTest {
    @Test
    fun buildsBridgeCalls() {
        assertEquals(
            "window.flanvasBridge ? flanvasBridge.call(\"gotoAndPlay\", [\"intro\",\"\"]) : null",
            Commands.script("gotoAndPlay", listOf("intro", ""))
        )
        assertEquals("[\"car\",{\"x\":200}]", Commands.toJson(listOf("car", mapOf("x" to 200))))
        assertEquals("[3,null,true,[1,2]]", Commands.toJson(listOf(3, null, true, listOf(1, 2))))
        // quotes and newlines can't break out of the call
        assertEquals("[\"a\\\"b\\nc\"]", Commands.toJson(listOf("a\"b\nc")))
    }

    @Test
    fun readsResults() {
        // evaluateJavascript returns the page's string as a JSON string literal
        val ok = Commands.parseResult("\"{\\\"ok\\\":true,\\\"value\\\":{\\\"x\\\":4,\\\"labels\\\":[\\\"a\\\"]}}\"")
        assertNull(ok.error)
        assertEquals(mapOf("x" to 4, "labels" to listOf("a")), ok.value)

        val err = Commands.parseResult("\"{\\\"ok\\\":false,\\\"error\\\":\\\"No instance named \\\\\\\"x\\\\\\\"\\\"}\"")
        assertEquals("No instance named \"x\"", err.error)

        assertEquals(null, Commands.parseResult("\"{\\\"ok\\\":true,\\\"value\\\":null}\"").value)
        assertEquals("The movie isn't loaded (no flanvasBridge in the page)", Commands.parseResult("null").error)
    }

    @Test
    fun readsMessages() {
        val ev = Commands.parseMessage("{\"type\":\"event\",\"name\":\"tapped\",\"data\":{\"scale\":1.2}}")!!
        assertEquals("event", ev.type)
        assertEquals("tapped", ev.name)
        assertEquals(mapOf("scale" to 1.2), ev.data)
        val ready = Commands.parseMessage("{\"type\":\"ready\",\"info\":{\"width\":550}}")!!
        assertEquals(550, ready.info!!.getInt("width"))
        assertNull(Commands.parseMessage("not json"))
    }
}
