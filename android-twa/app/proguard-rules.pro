# Safe R8 rules for LOCKED-IN Study TWA + Native Focus Guard
# Keep all app components and helper classes intact while shrinking unused library code/resources.
-keep class app.omkar.lockedin.** { *; }
-keep class androidx.browser.** { *; }
-keep class com.google.androidbrowserhelper.** { *; }

-dontwarn java.lang.invoke.StringConcatFactory
