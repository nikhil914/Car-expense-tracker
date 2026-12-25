plugins {
    id("com.android.application")
}

android {
    namespace = "ae.sayyara.automotive"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "ae.redbrickdev.sayyara" // same package as phone app; separate AAOS APK/track
        minSdk = 29
        targetSdk = 37
        versionCode = 12
        versionName = "0.2.5"
    }
    useLibrary("android.car")
    signingConfigs {
        // Release key from CI secrets (base64 keystore decoded to SAYYARA_KEYSTORE_FILE).
        // Without it, release builds stay unsigned.
        val ks = System.getenv("SAYYARA_KEYSTORE_FILE")
        if (ks != null && file(ks).exists()) {
            create("release") {
                storeFile = file(ks)
                storePassword = System.getenv("SAYYARA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SAYYARA_KEY_ALIAS")
                keyPassword = System.getenv("SAYYARA_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions { optIn.add("kotlin.time.ExperimentalTime") }
}

dependencies {
    implementation(project(":core"))
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.car.app:app:1.7.0")
    implementation("androidx.car.app:app-automotive:1.7.0")
}
