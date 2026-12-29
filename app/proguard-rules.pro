# Autopilot release rules
# Keep app classes (Room entities, receivers, reflection-free but untestable here); R8 still shrinks libraries.
-keep class com.allonapp.planner.** { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn org.jetbrains.annotations.**
