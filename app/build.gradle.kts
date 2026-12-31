plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release keystore: provided by CI secret (BTV_KEYSTORE) or a local keystore/btv-release.jks.
// When absent, the release build is signed with the same debug key the CI already used, so an
// APK is always installable. Nothing else about signing changes.
val releaseKeystorePath: String? = System.getenv("BTV_KEYSTORE")
    ?: file("../keystore/btv-release.jks").takeIf { it.exists() }?.absolutePath

android {
    namespace = "com.btvplayer.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.btvplayer.tv"
        minSdk = 26
        targetSdk = 34
        versionCode = 41
        versionName = "1.8.7"
        vectorDrawables {
            useSupportLibrary = true
        }
        // Google OAuth (TV / limited-input client) for YouTube QR sign-in. Supplied by CI
        // secrets; empty in a plain local build, where the sign-in tab says so plainly.
        buildConfigField("String", "YT_OAUTH_CLIENT_ID", "\"" + (System.getenv("YT_OAUTH_CLIENT_ID") ?: "") + "\"")
        buildConfigField("String", "YT_OAUTH_CLIENT_SECRET", "\"" + (System.getenv("YT_OAUTH_CLIENT_SECRET") ?: "") + "\"")
        // The app ships Arabic + English only; this strips the other locales bundled by libraries.
        resourceConfigurations += listOf("ar", "en")
    }

    signingConfigs {
        create("release") {
            if (releaseKeystorePath != null) {
                storeFile = file(releaseKeystorePath)
                storePassword = System.getenv("BTV_STORE_PASSWORD") ?: ""
                keyAlias = System.getenv("BTV_KEY_ALIAS") ?: "btv"
                keyPassword = System.getenv("BTV_KEY_PASSWORD") ?: ""
            }
        }
    }
    buildTypes {
        release {
            // R8 shrinks, optimises and obfuscates: this is what makes the APK small and fast.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (releaseKeystorePath != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            applicationIdSuffix = ""
            isDebuggable = true
            if (releaseKeystorePath != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        // Strong skipping: composables with unstable parameters can be skipped and lambdas are
        // memoised automatically, which removes most needless recomposition in the TV UI.
        freeCompilerArgs = freeCompilerArgs + listOf(
            "-P",
            "plugin:androidx.compose.compiler.plugins.kotlin:strongSkipping=true"
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/*.kotlin_module",
                "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            )
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // AndroidX Media3 (ExoPlayer) for Live TV, VOD, Series & Egyptian Radio
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("androidx.media3:media3-session:1.4.1")

    // Networking & JSON & Coroutines
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Image loading for channel logos, movie/series posters
    implementation("io.coil-kt:coil-compose:2.6.0")

    // QR Code generation for phone-to-TV subscription login
    implementation("com.google.zxing:core:3.5.3")
}
