package com.flanvas

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.FrameLayout
import org.json.JSONObject

/**
 * Shows a Flanvas Studio movie (File > Export for apps) and lets the app control it.
 *
 *     val movie = FlanvasView(context)
 *     movie.loadAsset("intro.app.html")
 *     movie.gotoAndPlay("start")
 *     movie.stop("car.wheel1")                 // instances by instance name, dotted from the root
 *     movie.set("car", mapOf("x" to 200, "alpha" to 0.5))
 *     movie.get("car", "x") { value, error -> }
 *     movie.on("finished") { name, data -> }   // a frame script ran movie.emit('finished', data)
 *
 * Commands sent before the movie is ready are queued and run once it is.
 * Callbacks and listeners run on the main thread.
 */
class FlanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    fun interface EventListener { fun onEvent(name: String, data: Any?) }
    fun interface ResultCallback { fun onResult(value: Any?, error: String?) }
    fun interface ReadyListener { fun onReady(info: JSONObject?) }
    fun interface ErrorListener { fun onError(message: String) }

    /** The web view the movie plays in. */
    val webView: WebView = WebView(context)

    /** True once the movie has loaded and can take commands. */
    var isReady: Boolean = false
        private set

    /** Shows what's behind the view instead of the movie's background color. */
    var isTransparent: Boolean = false
        set(value) {
            field = value
            webView.setBackgroundColor(if (value) Color.TRANSPARENT else Color.WHITE)
            if (isReady) applyTransparency()
        }

    var readyListener: ReadyListener? = null
    var errorListener: ErrorListener? = null

    private val main = Handler(Looper.getMainLooper())
    private val pending = ArrayList<Pair<String, ResultCallback?>>()
    private val listeners = HashMap<String, MutableList<EventListener>>()

    init {
        @SuppressLint("SetJavaScriptEnabled")
        webView.settings.javaScriptEnabled = true
        webView.settings.mediaPlaybackRequiresUserGesture = false
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        webView.addJavascriptInterface(Bridge(), "FlanvasAndroid")
        addView(webView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /* --- loading --- */

    /** Loads an exported movie from the app's assets folder, e.g. "intro.app.html". */
    fun loadAsset(path: String) = loadUrl("file:///android_asset/" + path.removePrefix("/"))

    fun loadUrl(url: String) {
        reset()
        webView.loadUrl(url)
    }

    /** Loads an exported movie's HTML directly. */
    @JvmOverloads
    fun loadHtml(html: String, baseUrl: String? = null) {
        reset()
        webView.loadDataWithBaseURL(baseUrl, html, "text/html", "utf-8", null)
    }

    private fun reset() {
        isReady = false
    }

    /* --- timeline commands (path "" is the main timeline) --- */

    @JvmOverloads fun play(path: String = "") = run("play", listOf(path))
    @JvmOverloads fun stop(path: String = "") = run("stop", listOf(path))
    /** frame: a frame number (from 1) or a frame label. */
    @JvmOverloads fun gotoAndPlay(frame: Any, path: String = "") = run("gotoAndPlay", listOf(frame, path))
    @JvmOverloads fun gotoAndStop(frame: Any, path: String = "") = run("gotoAndStop", listOf(frame, path))
    @JvmOverloads fun nextFrame(path: String = "") = run("nextFrame", listOf(path))
    @JvmOverloads fun prevFrame(path: String = "") = run("prevFrame", listOf(path))

    /* --- properties, methods and events --- */

    /** Sets properties such as x, y, alpha, rotation, scaleX, visible. */
    fun set(path: String, properties: Map<String, Any?>) = run("set", listOf(path, properties))
    fun set(path: String, property: String, value: Any?) = run("set", listOf(path, property, value))

    fun get(path: String, property: String, callback: ResultCallback) = run("get", listOf(path, property), callback)

    /** Calls a method on an instance, e.g. call("star", "gotoAndStop", listOf(3)). */
    @JvmOverloads
    fun call(path: String, method: String, args: List<Any?> = emptyList(), callback: ResultCallback? = null) =
        run("call", listOf(path, method) + args, callback)

    /** Name, frame, labels, position and named children of an instance. */
    @JvmOverloads
    fun info(path: String = "", callback: ResultCallback) = run("info", listOf(path), callback)

    /** Sends an event to the movie's own listeners (frame scripts: movie.on(name, fn)). */
    @JvmOverloads
    fun emit(name: String, data: Any? = null) = run("emit", listOf(name, data))

    /** Listens for movie.emit(name, data) from frame scripts; "*" receives every event. */
    fun on(name: String, listener: EventListener) {
        listeners.getOrPut(name) { ArrayList() }.add(listener)
    }

    fun off(name: String, listener: EventListener) {
        listeners[name]?.remove(listener)
    }

    /** Runs any bridge command (see Flanvas src/control.js). */
    @JvmOverloads
    fun run(command: String, args: List<Any?>, callback: ResultCallback? = null) {
        val js = Commands.script(command, args)
        if (!isReady) {
            pending.add(js to callback)
            return
        }
        evaluate(js, callback)
    }

    private fun evaluate(js: String, callback: ResultCallback?) {
        webView.evaluateJavascript(js) { raw ->
            val r = Commands.parseResult(raw)
            if (callback != null) callback.onResult(r.value, r.error)
            else if (r.error != null) errorListener?.onError(r.error)
        }
    }

    /* --- lifecycle: call these from the Activity or Fragment --- */

    fun onPause() = webView.onPause()
    fun onResume() = webView.onResume()
    fun destroy() {
        listeners.clear()
        pending.clear()
        webView.destroy()
    }

    /* --- messages from the page --- */

    private fun applyTransparency() {
        if (isTransparent) webView.evaluateJavascript("flanvas.stage.color = null; document.body.style.background = 'transparent'; document.getElementById('stage').style.background = 'transparent';", null)
    }

    private fun handle(json: String) {
        val m = Commands.parseMessage(json) ?: return
        when (m.type) {
            "ready" -> {
                isReady = true
                applyTransparency()
                val queued = ArrayList(pending)
                pending.clear()
                for ((js, cb) in queued) evaluate(js, cb)
                readyListener?.onReady(m.info)
            }
            "event" -> {
                val name = m.name ?: return
                listeners[name]?.toList()?.forEach { it.onEvent(name, m.data) }
                listeners["*"]?.toList()?.forEach { it.onEvent(name, m.data) }
            }
            "error" -> errorListener?.onError(m.message ?: "error")
        }
    }

    private inner class Bridge {
        @JavascriptInterface
        fun postMessage(json: String) {
            main.post { handle(json) }
        }
    }
}
