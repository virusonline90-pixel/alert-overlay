# Preserva o bridge JavaScript -> Kotlin usado pelo widget
-keepclassmembers class gg.alertoverlay.app.web.AlertJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# RootEncoder (transmissao RTMP/RTMPS): evita que o R8 remova ou renomeie
# classes dos encoders, das fontes de captura e do cliente RTMP no build release.
-keep class com.pedro.** { *; }
-dontwarn com.pedro.**
