# Keep Kotlin serialization generated serializers and DTO classes
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.antigravity.ironlog.**$$serializer { *; }
-keepclassmembers class com.antigravity.ironlog.** {
    *** Companion;
}
-keepclasseswithmembers class com.antigravity.ironlog.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.antigravity.ironlog.data.local.BundledExerciseDto { *; }
-keep class com.antigravity.ironlog.data.local.RemoteFreeExerciseDto { *; }
-keep class com.antigravity.ironlog.data.backup.BackupPayload { *; }
-keep class com.antigravity.ironlog.data.backup.BackupWorkout { *; }
-keep class com.antigravity.ironlog.data.backup.BackupSet { *; }
