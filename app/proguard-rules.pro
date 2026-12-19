# WATTS up release R8 rules.
#
# The libraries that need keep rules (OkHttp/Okio, Room, kotlinx.serialization, ML Kit Face
# Detection, AndroidX CameraX) publish consumer rules inside their AAR/JAR artifacts, so no extra
# keep rules are required for the current feature set. Keep source file names readable in crash
# reports and avoid stripping line numbers.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
