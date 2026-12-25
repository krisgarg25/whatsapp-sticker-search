# ONNX Runtime's native code finds these classes and their members by name.
-keep class ai.onnxruntime.** { *; }

# Readable line numbers in crash reports; Play turns the names back with the mapping file in the bundle.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
