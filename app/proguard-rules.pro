# ARC LIFE release shrinking rules (R8, minify + shrinkResources).
# What each block protects is written above it. Smoke-test list: docs/APP_SIZE.md.

# --- App code -------------------------------------------------------------------------------
# Protects: Room entities/DAOs/TypeConverters, DataStore models, JSON data classes (org.json
# reads fields by name in hand-written parsers), Firestore maps, widget/receiver/worker classes
# named in the manifest, and the font/theme registries. App code is small, so keeping it whole
# costs little and removes every reflection risk. Libraries are still shrunk.
-keep class com.arclife.app.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*, SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# --- Room ----------------------------------------------------------------------------------
# Protects: the generated *_Impl database/DAO classes Room finds by name at runtime.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# --- WorkManager ---------------------------------------------------------------------------
# Protects: workers created by class name from the WorkManager database.
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }

# --- Firebase (Auth, Firestore, Functions) ---------------------------------------------------
# Protects: Firebase component registrars found through the manifest/metadata, and Firestore
# documents. Firebase ships consumer rules; these are a safety net for login and sync.
-keep class com.google.firebase.components.ComponentRegistrar { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keepclassmembers class * { @com.google.firebase.firestore.PropertyName <fields>; @com.google.firebase.firestore.PropertyName <methods>; }
-keep class com.google.firebase.auth.** { *; }
-dontwarn com.google.firebase.**

# --- ML Kit (unbundled, via Google Play services) -------------------------------------------
# Protects: barcode and text-recognition bridges that Play services loads by name (food scan).
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.gms.vision.** { *; }
-dontwarn com.google.mlkit.**

# --- CameraX -------------------------------------------------------------------------------
# Protects: the Camera2 config provider CameraX loads by class name (meal photo / label scan).
-keep class androidx.camera.camera2.Camera2Config$DefaultProvider { *; }
-keep class * implements androidx.camera.core.CameraXConfig$Provider { *; }

# --- OkHttp / Okio / org.json ----------------------------------------------------------------
# org.json is part of Android (nothing to keep). Optional TLS providers and annotations
# referenced by OkHttp and Guava-style dependencies are not on Android.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn okhttp3.internal.platform.**
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.slf4j.**

# --- Kotlin --------------------------------------------------------------------------------
# Protects: enum valueOf/entries (saved settings are stored as enum names), coroutines.
# The app does not use kotlin-reflect or kotlinx.serialization.
-keepclassmembers enum * { public static **[] values(); public static ** valueOf(java.lang.String); }
-dontwarn kotlinx.coroutines.debug.**

# --- Credential Manager (Continue with Google) ---------------------------------------------
# Protects: the Play-services credential provider that CredentialManager loads by class name.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# --- Remote Config -------------------------------------------------------------------------
# Protects: the phone_login_enabled flag lookup (Firebase ships consumer rules; safety net).
-keep class com.google.firebase.remoteconfig.** { *; }

# --- Guava (CameraX ListenableFuture) --------------------------------------------------------
# Optional annotations and JVM-only classes Guava references but Android doesn't need.
-dontwarn com.google.j2objc.annotations.**
-dontwarn org.checkerframework.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn java.lang.ClassValue
-dontwarn sun.misc.Unsafe
