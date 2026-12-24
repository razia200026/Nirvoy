import java.util.Properties

plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
}

// The signing key lies next to the project, never in it. Without it the release build stays unsigned.
val keyFolder = rootProject.file("../Nirvoy-signing-key")
val key = Properties()
keyFolder.resolve("keystore.properties").takeIf { it.exists() }?.reader()?.use { key.load(it) }

android {
    namespace = "com.example.safetyapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.safetyapp"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "2.0.0"

        // Optimize native libraries
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    // Split APKs by architecture to reduce size
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = true  // Also generate a universal APK
        }
    }

    signingConfigs {
        if (key.isNotEmpty()) {
            create("release") {
                storeFile = keyFolder.resolve(key.getProperty("storeFile"))
                storePassword = key.getProperty("storePassword")
                keyAlias = key.getProperty("keyAlias")
                keyPassword = key.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true  // Enable code shrinking
            isShrinkResources = true  // Remove unused resources
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    // Optimize packaging
    packaging {
        resources {
            excludes += listOf(
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/*.kotlin_module"
            )
        }
    }
}

dependencies {
    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)

    // Basic Android libraries
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation ("androidx.activity:activity:1.10.1")
    implementation ("com.google.firebase:firebase-database:21.0.0")
    implementation ("com.google.android.gms:play-services-location:21.3.0")
    implementation ("com.google.android.gms:play-services-auth:21.3.0")

    // Image Cropper
    implementation ("com.vanniktech:android-image-cropper:4.5.0")

    // CameraX for modern video recording
    implementation ("androidx.camera:camera-core:1.3.1")
    implementation ("androidx.camera:camera-camera2:1.3.1")
    implementation ("androidx.camera:camera-lifecycle:1.3.1")
    implementation ("androidx.camera:camera-video:1.3.1")

    // Lifecycle Service for background camera recording
    implementation ("androidx.lifecycle:lifecycle-service:2.6.2")

    // Guava for ListenableFuture (required by CameraX)
    implementation ("com.google.guava:guava:31.1-android")

    testImplementation(libs.junit)
    testImplementation ("org.robolectric:robolectric:4.14.1")
}