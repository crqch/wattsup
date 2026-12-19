# WATTS up release R8 rules.
#
# The libraries that need keep rules (OkHttp/Okio, Room, kotlinx.serialization, ML Kit Face
# Detection, AndroidX CameraX) publish consumer rules inside their AAR/JAR artifacts, so no extra
# keep rules are required for the current feature set. Keep source file names readable in crash
# reports and avoid stripping line numbers.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# The full edition's throughput benchmark is loaded reflectively from shared code so the lite
# edition never links ML Kit. Keep the class, its factory and the shared interface intact.
-keep class com.wattsup.app.ui.components.MlKitFaceBenchmark { *; }
-keep interface com.wattsup.app.data.CameraPerformanceProbe$FaceThroughputBenchmark { *; }
