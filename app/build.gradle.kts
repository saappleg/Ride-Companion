plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ridecompanion.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
        }
    }

    defaultConfig {
        applicationId = "com.ridecompanion.app"
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 114
        versionName = "1.0.0-beta.9"
    }



    buildFeatures {
        buildConfig = true
        compose = true
    }

    val musicRemoteRelayUrl = (
        providers.environmentVariable("RIDE_COMPANION_MUSIC_RELAY_URL").orNull
            ?: providers.gradleProperty("rideCompanionMusicRelayUrl").orNull
            ?: ""
        ).trim().trimEnd('/')
    val escapedMusicRemoteRelayUrl = musicRemoteRelayUrl
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
    defaultConfig.buildConfigField(
        "String",
        "MUSIC_REMOTE_RELAY_URL",
        "\"$escapedMusicRemoteRelayUrl\"",
    )

    val releaseStorePath = providers.environmentVariable("ANDROID_SIGNING_KEYSTORE_PATH").orNull
    val releaseStorePassword = providers.environmentVariable("ANDROID_SIGNING_STORE_PASSWORD").orNull
    val releaseKeyAlias = providers.environmentVariable("ANDROID_SIGNING_KEY_ALIAS").orNull
    val releaseKeyPassword = providers.environmentVariable("ANDROID_SIGNING_KEY_PASSWORD").orNull
    val releaseSigningValues = listOf(releaseStorePath, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
    if (releaseSigningValues.any { it != null } && releaseSigningValues.any { it.isNullOrBlank() }) {
        throw GradleException("Release signing requires ANDROID_SIGNING_KEYSTORE_PATH, ANDROID_SIGNING_STORE_PASSWORD, ANDROID_SIGNING_KEY_ALIAS, and ANDROID_SIGNING_KEY_PASSWORD.")
    }

    signingConfigs {
        if (releaseStorePath != null) {
            create("release") {
                storeFile = file(releaseStorePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = if (releaseStorePath != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.work:work-runtime:2.12.0")
    // Media3 provides the Android Auto library and playback interface used by BitChord.
    implementation("androidx.media3:media3-session:1.11.1")
    implementation("com.google.zxing:core:3.5.4")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")

    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    // Window size classes from currentWindowAdaptiveInfoV2 for adaptive layouts.
    implementation("androidx.compose.material3.adaptive:adaptive")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20261213")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}
