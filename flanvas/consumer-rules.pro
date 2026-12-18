# FlanvasView's JavaScript interface is called by name from the web view.
-keepclassmembers class com.flanvas.FlanvasView$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}
