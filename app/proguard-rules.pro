# Preserva o bridge JavaScript -> Kotlin usado pelo widget
-keepclassmembers class gg.alertoverlay.app.web.AlertJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}
