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
        // The name in the Play Store. It can never change once the app has been uploaded there.
        applicationId = "com.nirvoy.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 5
        versionName = "3.1.1"
    }

    androidResources {
        // The libraries bring texts in 80 languages. With them, Android would take the app for one in all of these.
        localeFilters += listOf("en", "bn")
    }

    bundle {
        language {
            // Otherwise Play only installs the phone's language, and choosing another one in the app does nothing.
            enableSplit = false
        }
    }

    signingConfigs {
        if (key.isNotEmpty()) {
            create("release") {
                storeFile = keyFolder.resolve(key.getProperty("storeFile"))
                storePassword = key.getProperty("storePassword")
                keyAlias = key.getProperty("keyAlias")
                keyPassword = key.getProperty("keyPassword")
                // v2 is enough for Android. But the installers of some phones, such as vivo, look for the old v1 too.
                // Without it they refuse the app: "The APK is missing the developer certificate."
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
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
        jniLibs {
            excludes += listOf(
                // The engine's interface for other programming languages
                "**/libsherpa-onnx-c-api.so",
                "**/libsherpa-onnx-cxx-api.so",
                // Voice SOS is for phones. On other devices, the app works without it, see VoiceSos.isPossible().
                "lib/x86*/libsherpa-onnx-jni.so",
                "lib/x86*/libonnxruntime.so"
            )
            // An APK holds the engine for two kinds of processors. Packed, the download is half as big.
            // A bundle for Google Play stays as it is: Play sends each phone only its part, and packs it itself.
            useLegacyPackaging = gradle.startParameter.taskNames.none { it.contains("bundle", ignoreCase = true) }
        }
    }
}

dependencies {
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.database)
    implementation(libs.play.services.location)

    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.splashscreen)
    implementation(libs.material)
    implementation(libs.androidx.lifecycle.service)

    // Login with Google
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play)
    implementation(libs.googleid)

    // Video as evidence. Version 1.4 or newer: Google Play needs native code that suits 16 KB memory pages.
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.video)

    // Cuts the profile photo to a circle
    implementation(libs.image.cropper)

    // Notices calls for help on the phone itself
    implementation(variantOf(libs.sherpa.onnx) { artifactType("aar") })

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
