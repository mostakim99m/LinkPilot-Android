plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.linkpilot.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.linkpilot.app"
        minSdk = 26
        targetSdk = 35
        // Every CI build gets a higher versionCode, so updates install over the old app.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "1.2.0"
    }

    // Always the same key, so new builds install over the old app. Never change it.
    signingConfigs {
        create("linkpilot") {
            // The key is not in the repo: the build writes it from the repository secrets.
            storeFile = file(System.getenv("SIGNING_KEYSTORE") ?: "signing.jks")
            storePassword = System.getenv("SIGNING_STORE_PASSWORD")
            keyAlias = System.getenv("SIGNING_KEY_ALIAS")
            keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("linkpilot")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

// No libraries on purpose: plain Android views keep the APK tiny and the picker instant.
