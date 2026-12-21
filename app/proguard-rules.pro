# Memento release ProGuard/R8 rules.

# Room resolves generated database implementations by class name at runtime. Keep the
# generated AppDatabase_Impl and its package so R8 cannot rename/remove it.
-keep class com.memento.data.database.** { *; }

# LiteRT contains JNI/native entry points and reflection-annotated classes. Its AAR ships
# consumer rules for @UsedByReflection; keep the runtime package too to avoid native callback
# name mismatches across LiteRT releases.
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn com.google.ai.edge.litert.**

# TFLite annotation types referenced by LiteRT consumer rules (present transitively in some
# versions; harmless when absent).
-dontwarn org.tensorflow.lite.**

# ONNX Runtime uses JNI names for tensor and session classes.
-keep class ai.onnxruntime.** { *; }
