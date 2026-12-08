# WebView and browser extension classes are referenced through Android APIs.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
