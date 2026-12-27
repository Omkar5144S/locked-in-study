# Safe R8 rules for LOCKED-IN Study Native WebView + Focus Guard
# Keep all app components and helper classes intact while shrinking unused library code/resources.
-keepattributes *Annotation*

# v3.5.3 — VerifyError fix. R8 full mode + aggressive optimization produces invalid
# bytecode for Compose-generated lambdas (NotebookScreenKt$ProNotebookStudio$51:
# register type confusion at 0x37B: AnimatedContentScope expected Integer).
# -keep rules cannot prevent this — mapping.txt showed class kept 1:1 but bytecode
# inside was still rewritten. Disable the specific optimizations responsible:
#   !class/unboxing/enum       — enum unboxing (NotesShelfLevel is an enum in AnimatedContent targetState)
#   !class/merging/*           — class merging (caused v3.4.1.8 ClassCastException)
#   !code/simplification/cast  — cast simplification
#   !code/allocation/variable  — register reallocation (likely cause of 0x37B type confusion)
#   !code/merging/*            — code merging
# Shrinking and obfuscation still work. If APK grows too much, narrow this list.
-optimizations !class/unboxing/enum,!class/merging/*,!code/simplification/cast,!code/allocation/variable,!code/merging/*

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
