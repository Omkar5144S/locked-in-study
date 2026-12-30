# Safe R8 rules for LOCKED-IN Study Native WebView + Focus Guard
# Keep all app components and helper classes intact while shrinking unused library code/resources.
-keepattributes *Annotation*

# v3.5.5 G0 — Disable all R8 optimizations (-dontoptimize) to permanently eliminate
# R8 VerifyError / ClassCastException regressions on Compose-generated lambdas.
# Shrinking and obfuscation remain active (no -dontobfuscate / -dontshrink).
-dontoptimize

-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class app.omkar.lockedin.** { *; }
-keep class androidx.browser.** { *; }
-keep class androidx.webkit.** { *; }
-keep class com.google.androidbrowserhelper.** { *; }

# v3.4.1.9 P0: Prevent R8 from stripping interfaces/metadata on Compose popup/dialog/menu synthetic lambdas
# v3.4.1.10 G0: Complete R8 keeps for Compose, ViewModel, Notebook, NativeMainActivity, and synthetic lambdas
-keep class androidx.compose.runtime.** { *; }
-keep class androidx.compose.ui.** { *; }
-keep class androidx.compose.foundation.** { *; }
-keep class androidx.compose.material3.** { *; }
-keep class androidx.compose.animation.** { *; }
-keep class androidx.compose.ui.window.** { *; }
-keep interface androidx.compose.ui.window.** { *; }
-keep interface androidx.compose.material3.** { *; }
-keep interface androidx.compose.foundation.** { *; }

# ViewModel keeps (fixes .4.1.8 / .4.1.9 ClassCastException)
-keep class * extends androidx.lifecycle.ViewModel { *; }
-keep class * extends androidx.lifecycle.AndroidViewModel { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel { <init>(...); *; }
-keep class androidx.lifecycle.ViewModelProvider$Factory { *; }
-keep interface androidx.lifecycle.ViewModelProvider$Factory { *; }
-keep class androidx.lifecycle.ViewModelProvider { *; }
-keep class androidx.lifecycle.ViewModelStore { *; }

# Notebook package (surgical — both crashes here)
-keep class app.omkar.lockedin.nativeui.ui.notebook.** { *; }
-keep interface app.omkar.lockedin.nativeui.ui.notebook.** { *; }

# v3.5.47 G1/G2: Targeted InkRenderer & Toolbar R8 keeps (preserves -dontoptimize & fullMode=false)
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}
-keep class app.omkar.lockedin.nativeui.ink.** { *; }
-keep interface app.omkar.lockedin.nativeui.ink.** { *; }
-keep class app.omkar.lockedin.nativeui.ink.**$* { *; }
-keep class app.omkar.lockedin.nativeui.ui.notebook.NotebookScreenKt$* { *; }
-keep class app.omkar.lockedin.nativeui.ui.notebook.NotebookEditorChromeKt$* { *; }
-keep class app.omkar.lockedin.nativeui.ui.notebook.PointerRadialMenuKt$* { *; }

# Rooms package (NotesShelfLevel enum lives here; referenced by ProNotebookStudio)
-keep class app.omkar.lockedin.nativeui.ui.rooms.** { *; }
-keep interface app.omkar.lockedin.nativeui.ui.rooms.** { *; }

# NativeMainActivity + inner classes (the $147$1 lambda lives here)
-keep class app.omkar.lockedin.nativeui.NativeMainActivity { *; }
-keep class app.omkar.lockedin.nativeui.NativeMainActivity$* { *; }

# Synthetic lambda classes (v3.5.2 G1: remove allowoptimization from app lambdas to fix VerifyError)
-keep class app.omkar.lockedin.**$* { *; }
-keep,allowoptimization class androidx.compose.**$* { *; }
-keep,allowoptimization class androidx.lifecycle.**$* { *; }

# Attributes for type identity and Android bytecode verifier
-keepattributes InnerClasses,EnclosingMethod,Signature,Synthetic,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault,StackMapTable,Exceptions

# Constructor keep + Compose implementer keeps
-keepclassmembers class ** { <init>(...); }
-keep,allowoptimization class * implements androidx.compose.ui.window.** { *; }
-keep,allowoptimization class * implements androidx.compose.material3.** { *; }

-dontwarn java.lang.invoke.StringConcatFactory
