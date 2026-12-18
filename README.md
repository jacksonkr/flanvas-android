# Flanvas for Android

Play animations made in [Flanvas Studio](https://jacksonkr.github.io/flanvas-studio/) inside an Android app, and control them from Kotlin or Java: jump to labels, start and stop any symbol, move and fade things, and hear back from the movie's scripts.

Make the animation in Flanvas Studio (by hand, or have an AI assistant draft it with **Create with AI** and finish it by hand), choose **File > Export for apps**, and add the file to your app. It's one self-contained HTML file that plays offline in a `WebView`.

```kotlin
val movie = FlanvasView(context)
movie.loadAsset("intro.app.html")          // app/src/main/assets/intro.app.html

movie.gotoAndPlay("start")                 // a frame label (or a frame number, from 1)
movie.stop("car.frontWheel")               // instances by instance name, dotted from the main timeline
movie.set("car", mapOf("x" to 200, "alpha" to 0.5))
movie.get("car", "x") { value, error -> Log.d("movie", "car is at $value") }
movie.call("star", "gotoAndStop", listOf(3))

movie.on("finished") { name, data -> showNextScreen() }   // a frame script ran movie.emit('finished', data)
movie.readyListener = FlanvasView.ReadyListener { info -> /* size, frames, labels, named instances */ }
```

Commands sent before the movie has loaded are queued and run when it's ready. Callbacks run on the main thread. Forward `onPause()`, `onResume()` and `destroy()` from your Activity or Fragment. Set `isTransparent = true` to show your layout behind the movie instead of its background color.

From Java it's the same API: `movie.gotoAndPlay("start", "")`, `movie.on("finished", (name, data) -> …)`.

### Talking to the app from the movie

In a Flanvas Studio frame script:

```js
movie.emit('finished', { score: 3 });          // arrives in movie.on("finished") in the app
movie.on('reset', () => this.gotoAndPlay(1));  // the app calls movie.emit("reset")
```

## Install

Copy the `flanvas` module into your project, or use [JitPack](https://jitpack.io/#jacksonkr/flanvas-android):

```kotlin
// settings.gradle.kts
dependencyResolutionManagement { repositories { maven("https://jitpack.io") } }
// app/build.gradle.kts
dependencies { implementation("com.github.jacksonkr:flanvas-android:0.1.0") }
```

Requires Android 7.0 (API 24) or later.

## Sample app

`sample/` plays the "Interactive buttons" tutorial from Flanvas Studio and drives it with native buttons; tapping the star in the movie reports back to the app.

```
./gradlew :sample:installDebug
```

## How it works

`FlanvasView` is a `FrameLayout` around a `WebView`. The exported page runs the [Flanvas](https://github.com/jacksonkr/Flanvas) player and its control API (`src/control.js`); commands go in through `evaluateJavascript` and events come back through a JavaScript interface. The iOS version is [flanvas-ios](https://github.com/jacksonkr/flanvas-ios).

## License

MIT
