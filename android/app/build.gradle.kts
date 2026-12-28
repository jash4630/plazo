import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Notificaciones inmediatas: se activan solas al añadir android/app/google-services.json (fase 5).
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

val supabase = Properties().apply { rootProject.file("supabase.properties").inputStream().use { load(it) } }
val signingFile: String? = System.getenv("KEYSTORE_FILE")

android {
    namespace = "app.plazo"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jashflow.app"
        minSdk = 26 // Android 8.0
        targetSdk = 35
        versionCode = System.getenv("VERSION_CODE")?.toInt() ?: 1
        versionName = "1.0.$versionCode"
        buildConfigField("String", "SUPABASE_URL", "\"${supabase.getProperty("url").trim().trimEnd('/')}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${supabase.getProperty("key").trim()}\"")
    }

    signingConfigs {
        if (signingFile != null) create("release") {
            storeFile = file(signingFile)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "plazo"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Sin firma propia se usa la de pruebas: sirve para probar, no para actualizar.
            signingConfig = signingConfigs.getByName(if (signingFile != null) "release" else "debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
    testImplementation("junit:junit:4.13.2")
}
