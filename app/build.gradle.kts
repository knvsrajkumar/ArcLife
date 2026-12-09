plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("com.google.gms.google-services")
}

// Release signing is read from environment variables so no secret is ever committed.
// See README.md -> "Signing key".
val keystorePath: String? = System.getenv("ARC_KEYSTORE_PATH")
val hasReleaseKey = keystorePath != null && File(keystorePath).exists()

// GitHub repository ("owner/name") the in-app update checker reads releases from.
// GitHub Actions sets GITHUB_REPOSITORY automatically; ARC_UPDATE_REPO overrides it
// (e.g. a separate public repo for releases). Empty = update checks unavailable.
val updateRepo: String = (System.getenv("ARC_UPDATE_REPO")?.takeIf { it.isNotBlank() }
    ?: System.getenv("GITHUB_REPOSITORY") ?: "").trim()
    .filter { it.isLetterOrDigit() || it in "/_.-" }

// Installed app name (launcher label) from branding/app_name.txt; see branding/README.md.
// Same rules as BrandingRules.buildName: first line, control characters removed, max 30 chars.
val brandAppName: String = rootProject.file("branding/app_name.txt").let { f ->
    if (f.exists()) f.readLines().firstOrNull().orEmpty() else ""
}.filter { !it.isISOControl() }.trim().take(30).ifBlank { "arc life" }

// APK file name from the same name: lower case, letters/digits joined by '-' ("arc life" -> arc-life-debug.apk).
val apkBaseName: String = brandAppName.lowercase()
    .map { if (it.isLetterOrDigit() && it.code < 128) it else '-' }.joinToString("")
    .replace(Regex("-+"), "-").trim('-').ifBlank { "arc-life" }

extensions.configure<org.gradle.api.plugins.BasePluginExtension> { archivesName.set(apkBaseName) }

// Android string resources need these characters escaped.
fun androidStringEscape(s: String): String = s
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    .replace("'", "\\'").replace("\"", "\\\"")

android {
    namespace = "com.arclife.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.arclife.app" // NEVER change: updates must keep the same ID
        minSdk = 26
        targetSdk = 34
        versionCode = 22
        versionName = "2.1.0"
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
        // The real launcher label (replaces app_name in strings.xml).
        resValue("string", "app_name", androidStringEscape(brandAppName))
        // Phones are ARM; dropping x86/x86_64 copies of the ML Kit native libraries saves several MB.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        // Only English and Hindi strings from libraries (drops dozens of unused translations).
        resourceConfigurations += listOf("en", "hi")
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = File(keystorePath!!)
                storePassword = System.getenv("ARC_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ARC_KEY_ALIAS")
                keyPassword = System.getenv("ARC_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 code + resource shrinking. App classes are kept whole (see proguard-rules.pro), so
            // only unused library code and resources are removed.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseKey) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }

    packaging {
        resources.excludes += listOf(
            "/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.kotlin_module", "/META-INF/*.version",
            "/META-INF/LICENSE*", "/META-INF/NOTICE*", "/META-INF/DEPENDENCIES", "/META-INF/INDEX.LIST",
            "/META-INF/proguard/**", "/META-INF/com.android.tools/**", "/kotlin/**", "**/*.kotlin_builtins",
            "DebugProbesKt.bin", "/okhttp3/internal/publicsuffix/NOTICE"
        )
        // Native libraries are stored compressed and without debug symbols.
        jniLibs.useLegacyPackaging = true
    }

    // Bundled fonts are loaded with Typeface.createFromAsset, which reads compressed assets fine,
    // so they are left compressed in the APK (saves several MB).
}

// Room schema JSON files are committed so migrations can be tested later.
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // In-app food scanning: camera preview/capture, on-device barcode + label text, HTTPS to Groq.
    val cameraX = "1.3.4"
    implementation("androidx.camera:camera-core:$cameraX")
    implementation("androidx.camera:camera-camera2:$cameraX")
    implementation("androidx.camera:camera-lifecycle:$cameraX")
    implementation("androidx.camera:camera-view:$cameraX")
    // ProcessCameraProvider.getInstance() returns a Guava ListenableFuture; CameraX doesn't expose
    // Guava on the compile classpath (the bundled ML Kit used to bring it in). R8 strips the unused parts.
    implementation("com.google.guava:guava:33.3.1-android")
    // Unbundled ML Kit: models come from Google Play services, not the APK (saves several MB per ABI).
    implementation("com.google.android.gms:play-services-mlkit-barcode-scanning:18.3.1")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Account, cloud sync and server AI. BoM 33.1.2 is built with Kotlin 1.9, which this
    // project compiles with (newer BoMs need Kotlin 2.x).
    implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-functions")
    implementation("com.google.firebase:firebase-config")

    // "Continue with Google" through Android Credential Manager.
    implementation("androidx.credentials:credentials:1.2.2")
    implementation("androidx.credentials:credentials-play-services-auth:1.2.2")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    testImplementation("junit:junit:4.13.2")
}
