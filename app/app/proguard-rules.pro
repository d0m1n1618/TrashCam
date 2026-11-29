# Reguły R8 dla wersji release (domyślnie minifikacja jest wyłączona w app/build.gradle.kts).
# ONNX Runtime woła klasy Javy z kodu natywnego, więc nie mogą zostać usunięte ani przemianowane.
-keep class ai.onnxruntime.** { *; }
