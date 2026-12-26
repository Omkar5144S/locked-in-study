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

# v3.4.1.9 P0: Prevent R8 from stripping interfaces/metadata on Compose popup/dialog/menu synthetic lambdas
-keep class androidx.compose.ui.window.** { *; }
-keep interface androidx.compose.ui.window.** { *; }
-keep class androidx.compose.material3.** { *; }
-keep interface androidx.compose.material3.** { *; }
-keep class androidx.compose.foundation.** { *; }
-keep interface androidx.compose.foundation.** { *; }
-keepclassmembers class ** { <init>(...); }
-keepattributes InnerClasses,EnclosingMethod,Signature,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault
-keep,allowoptimization class * implements androidx.compose.ui.window.** { *; }
-keep,allowoptimization class * implements androidx.compose.material3.** { *; }

-dontwarn java.lang.invoke.StringConcatFactory
