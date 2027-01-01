# CEE Medico Nepal ProGuard / R8 Rules

# Preserve line numbers for crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin Serialization (@Serializable routes and Room JSON payloads)
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.domain.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.feature.navigation.**$$serializer { *; }
-keepclassmembers class com.example.domain.model.** {
    *** Companion;
}
-keepclassmembers class com.example.feature.navigation.** {
    *** Companion;
}

# Firebase Realtime Database & Domain Models
-keepattributes Signature
-keepclassmembers class com.example.domain.model.** {
    *;
}
-keepclassmembers class com.example.core.database.** {
    *;
}

# Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
