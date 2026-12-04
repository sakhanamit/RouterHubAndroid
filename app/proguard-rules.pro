# RouterHub Android R8 / ProGuard Rules

# Preserve model data classes
-keep class com.routerhub.model.** { *; }

# Preserve AndroidX Security / Google Tink crypto classes used by EncryptedSharedPreferences
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**

# Preserve Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
