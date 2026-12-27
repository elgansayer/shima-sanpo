# Media3, Room and kotlinx.serialization ship their own consumer rules.
-keepattributes *Annotation*, InnerClasses, Signature
# Kuromoji finds its dictionary files next to its own classes, so the package name must stay.
-keeppackagenames com.atilika.kuromoji.**
-keepnames class com.atilika.kuromoji.**

# ML Kit finds its parts by class name and creates them with their empty constructor, which R8's
# full mode removes. Without this the phone translator fails in release builds only.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
