# Safe R8 rules for LOCKED-IN Study Native WebView + Focus Guard
# Keep all app components and helper classes intact while shrinking unused library code/resources.
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class app.omkar.lockedin.** { *; }
-keep class androidx.browser.** { *; }
-keep class androidx.webkit.** { *; }
-keep class com.google.androidbrowserhelper.** { *; }

-dontwarn java.lang.invoke.StringConcatFactory
