package com.sharmadhiraj.giko.helper

import android.os.SystemClock
import org.json.JSONObject

/** The local port on which the app passes the browser's debugging channel on. */
class Bridge(val port: Int, val token: String)

/**
 * Reads and uses the page shown in a Chromium browser. Chrome hides page content from screen readers like ours, so this asks
 * the browser itself. The script runs in its own world, where the page cannot see or change it.
 */
class WebReader(private val devTools: DevTools) {
    private var tab: DevToolsTab? = null
    private var world = 0
    private var lastError = ""

    class Snapshot(val page: String, val ready: Boolean, val quietMillis: Long, val loadedAt: Long, val hasMore: Boolean, val elements: List<JSONObject>)

    fun close() {
        tab?.close()
        tab = null
    }

    /** Right after a link was opened, the old page is still there for a moment. [newerThan] is when that was. */
    fun readWhenStill(newerThan: Long): Snapshot? {
        val start = SystemClock.uptimeMillis()
        while (true) {
            val snapshot = runCatching { read() }.onFailure(::reportOnce).getOrNull()
            val waited = SystemClock.uptimeMillis() - start
            val isNew = snapshot != null && snapshot.loadedAt >= newerThan || waited >= NEW_PAGE_MILLIS
            if (snapshot != null && snapshot.ready && isNew) {
                val isStill = snapshot.quietMillis >= STILL_MILLIS
                val longEnough = if (snapshot.elements.isEmpty()) EMPTY_WAIT_MILLIS else BUSY_WAIT_MILLIS
                if (isStill && snapshot.elements.isNotEmpty() || waited >= longEnough) return snapshot
            }
            if (waited >= MAX_WAIT_MILLIS) return snapshot
            SystemClock.sleep(100)
        }
    }

    fun wholeText(): String =
        evaluate("({ text: (document.querySelector('main, article, [role=main]') || document.body).innerText })").getString("text")

    fun tap(page: String, id: Int, long: Boolean) {
        val spot = onElement(page, id, SPOT)
        val params = JSONObject().put("x", spot.getDouble("x")).put("y", spot.getDouble("y"))
        if (long) params.put("duration", 700)
        call("Input.synthesizeTapGesture", params)
    }

    fun type(page: String, id: Int, text: String) {
        val field = onElement(page, id, FOCUS)
        require(!field.optBoolean("refused")) { "Text cannot be typed here. Pick the field itself, and leave passwords to the person." }
        val takesOneCharacter = field.getBoolean("single")
        if (takesOneCharacter) {
            text.forEach { call("Input.dispatchKeyEvent", JSONObject().put("type", "char").put("text", it.toString())) }
        } else {
            call("Input.insertText", JSONObject().put("text", text))
        }
    }

    private fun reportOnce(error: Throwable) {
        if (error.javaClass.name == lastError) return
        lastError = error.javaClass.name
        System.err.println("The page could not be read: $error")
    }

    private fun read(): Snapshot {
        val result = try {
            connectToVisibleTab()
            evaluate(SCRIPT)
        } catch (error: Exception) {
            close()
            throw error
        }
        val found = result.getJSONArray("found")
        return Snapshot(
            result.getString("page"), result.getBoolean("ready"), result.getLong("quiet"), result.getLong("loaded"), result.getBoolean("more"),
            (0 until found.length()).map(found::getJSONObject),
        )
    }

    private fun onElement(page: String, id: Int, action: String): JSONObject {
        val result = evaluate(
            "(() => { const state = globalThis.agent; const element = state?.page === '$page' && state.elements.get($id);" +
                "if (!element?.isConnected) return { gone: true }; $action })()",
        )
        check(!result.optBoolean("gone")) { "This element is gone. Read the screen again." }
        return result
    }

    private fun connectToVisibleTab() {
        if (tab != null && runCatching { isVisible() }.getOrDefault(false)) return
        close()
        for (page in devTools.pages().take(MAX_TABS)) {
            val path = page.optString("webSocketDebuggerUrl").substringAfter("localhost", "").ifEmpty { continue }
            val opened = runCatching {
                tab = DevToolsTab(devTools, path)
                world = 0
                isVisible()
            }.getOrDefault(false)
            if (opened) return
            close()
        }
        error("No page is open")
    }

    private fun isVisible() = evaluate("({ visible: document.visibilityState === 'visible' })").getBoolean("visible")

    private fun evaluate(script: String): JSONObject {
        if (world == 0) world = createWorld()
        val params = JSONObject().put("expression", script).put("returnByValue", true)
        val reply = runCatching { call("Runtime.evaluate", params.put("contextId", world)) }.getOrElse {
            world = createWorld()
            call("Runtime.evaluate", params.put("contextId", world))
        }
        reply.optJSONObject("exceptionDetails")?.let { error("Page script failed: ${it.optJSONObject("exception")?.optString("description")}") }
        return reply.getJSONObject("result").getJSONObject("value")
    }

    private fun createWorld(): Int {
        val frame = call("Page.getFrameTree").getJSONObject("frameTree").getJSONObject("frame").getString("id")
        return call("Page.createIsolatedWorld", JSONObject().put("frameId", frame).put("worldName", "giko"))
            .getInt("executionContextId")
    }

    private fun call(method: String, params: JSONObject = JSONObject()) =
        checkNotNull(tab) { "The page is closed" }.call(method, params)

    companion object {
        private const val MAX_TABS = 12
        private const val STILL_MILLIS = 300L

        /** Some pages never stop changing. */
        private const val BUSY_WAIT_MILLIS = 1_200L
        private const val EMPTY_WAIT_MILLIS = 1_500L

        /** Some links only move within the open page. */
        private const val NEW_PAGE_MILLIS = 3_000L
        private const val MAX_WAIT_MILLIS = 6_000L
        private const val SPOT = "element.scrollIntoView({ block: 'nearest', inline: 'nearest' }); const box = element.getBoundingClientRect();" +
            "return { x: box.x + box.width / 2 - visualViewport.offsetLeft, y: box.y + box.height / 2 - visualViewport.offsetTop };"
        private const val FOCUS = "element.focus(); const active = element.getRootNode().activeElement;" +
            "if (active !== element || element.type === 'password') return { refused: true };" +
            "if (element.select) element.select(); else getSelection().selectAllChildren(element);" +
            "return { single: element.maxLength === 1 };"
        private val SCRIPT by lazy { WebReader::class.java.getResource("/page.js")!!.readText() }
        private val SOCKETS = mapOf(
            "com.android.chrome" to "chrome_devtools_remote",
            "com.brave.browser" to "chrome_devtools_remote",
            "com.microsoft.emmx" to "chrome_devtools_remote",
            "com.sec.android.app.sbrowser" to "Terrace_devtools_remote",
        )

        fun forApp(packageName: String, bridge: Bridge) = SOCKETS[packageName]?.let { WebReader(DevTools(bridge.port, bridge.token, it)) }
    }
}
