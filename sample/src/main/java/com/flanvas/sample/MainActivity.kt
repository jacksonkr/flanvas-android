package com.flanvas.sample

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.flanvas.FlanvasView

/**
 * Plays the "Interactive buttons" tutorial from Flanvas Studio (assets/interactive.app.html)
 * and drives it from native buttons, while the movie reports taps back to the app.
 */
class MainActivity : Activity() {
    private lateinit var movie: FlanvasView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val log = TextView(this).apply { setPadding(24, 12, 24, 12); text = "Loading…" }

        movie = FlanvasView(this).apply {
            readyListener = FlanvasView.ReadyListener { info -> log.text = "Ready: ${info?.optInt("width")}×${info?.optInt("height")}" }
            errorListener = FlanvasView.ErrorListener { message -> log.text = "Error: $message" }
            on("starTapped") { _, data -> log.text = "The movie says: star tapped $data" }
            loadAsset("interactive.app.html")
        }

        fun button(label: String, action: () -> Unit) = Button(this).apply { text = label; setOnClickListener { action() } }
        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            addView(button("Spin") { movie.play("star") })
            addView(button("Stop") { movie.stop("star") })
            addView(button("Turn 45°") {
                movie.get("star", "rotation") { value, _ -> movie.set("star", "rotation", ((value as? Number)?.toDouble() ?: 0.0) + 45) }
            })
            addView(button("Fade") {
                movie.get("star", "alpha") { value, _ -> movie.set("star", mapOf("alpha" to if ((value as? Number)?.toDouble() == 1.0) 0.3 else 1.0)) }
            })
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(movie, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(controls)
            addView(log)
        })
    }

    override fun onPause() { movie.onPause(); super.onPause() }
    override fun onResume() { super.onResume(); movie.onResume() }
    override fun onDestroy() { movie.destroy(); super.onDestroy() }
}
