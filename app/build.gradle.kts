import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Glass Music signing key (his order 2026-12-01: ONE saved key for ALL
// versions — "وقع كل نسخ لمفاتح واحد واحقظه"). The keystore + password
// live OUTSIDE the repo at ~/workspace/glass-music-signing/ (durable home,
// survives VM replacements) and never ship in the public source. When the
// file is absent (anyone else building from the public repo) the build
// falls back to default debug signing. SHA-256:
// 1823e043a9b8cf3b5170c9c368a8ad6d4ba3bc476252e90a0a313bd63661736f
val glassSigningProps = Properties().apply {
    val f = file("/home/hatch/workspace/glass-music-signing/signing.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.taki.glassmusic"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.taki.glassmusic"
        minSdk = 26
        targetSdk = 36
        versionCode = 29
        versionName = "1.3.23"
    }

    if (glassSigningProps.containsKey("storeFile")) {
        signingConfigs {
            create("glassMusic") {
                storeFile = file(glassSigningProps.getProperty("storeFile"))
                storePassword = glassSigningProps.getProperty("storePassword")
                keyAlias = glassSigningProps.getProperty("keyAlias")
                keyPassword = glassSigningProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Signed with the saved Glass Music key when present, so every
            // version installs over the previous one.
            if (glassSigningProps.containsKey("storeFile")) {
                signingConfig = signingConfigs.getByName("glassMusic")
            }
        }
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    // v1.3.23 — lint does NOT gate release builds here. The lint tooling
    // (com.android.tools.lint:lint-gradle:31.7.3) is not in this
    // environment's Gradle cache and Gradle cannot resolve it (its .pom
    // fetch fails even though the same URL answers curl fine), so
    // lintVital* fails every release build. Lint still runs on demand
    // with ./gradlew lint. The Kotlin compile is the real gate and it
    // runs on every build.
    lint {
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    // v1.3.3 — Custom Tabs for the Spotify login page (OAuth PKCE).
    implementation(libs.androidx.browser)

    // Jetpack Compose + Material 3 (BOM manages the versions).
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.foundation.layout)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.animation)

    // PrismalAGSL v1.0.7 — real liquid glass for Compose (AGSL refraction,
    // chromatic aberration, Fresnel specular, spring physics). JitPack.
    // Verified from JitPack's own build log: it publishes the module as
    // group com.github.styropyr0, artifact PrismalAGSL (repo name), v1.0.7 —
    // the README's 4-part coordinate misparses in Gradle as a classifier.
    // LOCAL PATCH (code untouched): upstream AAR declares minCompileSdk=37,
    // but no API 37 platform exists anywhere (Google's repo stops at
    // android-36), so this build consumes a local copy with ONLY that
    // metadata line changed to 36 (local-repo/, 1.0.7-patched36). Library
    // targets API 33+ features (AGSL/RenderEffect); its android.* calls are
    // verified against the API 36 platform after the build.
    // NOTE: its transitive Compose BOM (2026.06.01) is excluded — it would
    // force core-ktx 1.19.0 / lifecycle 2.9.4, which need AGP 9.1 + SDK 37.
    // Our BOM 2025.05.00 (Compose 1.8) governs all androidx versions instead.
    // core-ktx is also excluded: the library demands 1.19.0 explicitly, but
    // this project already depends on core-ktx 1.15.0, which the exclusion
    // leaves as the single resolved version (AGP 8.5.2 + SDK 36 compatible).
    implementation("com.github.styropyr0:PrismalAGSL:1.0.7-patched36") {
        exclude(group = "androidx.compose", module = "compose-bom")
        exclude(group = "androidx.core", module = "core-ktx")
    }
    // WavySlider 2.1.0 — Android 13 media-style animated wavy seek bar.
    // (2.2.0 pulls JetBrains Compose 1.9.3 / material3 1.9.0-beta03, which
    // needs AGP 8.6+ and compileSdk 37 via the BOM chain; 2.1.0 is built
    // against material3 1.8.2 and matches this project's Compose 1.8 stack.)
    implementation("ir.mahozad.multiplatform:wavy-slider:2.1.0")
    // v1.3 — Coil: remote artwork for online search results / previews.
    implementation(libs.io.coil.kt.coil.compose)
    // v1.3.18 — ExoPlayer (AndroidX Media3) for ONLINE playback only.
    // MediaPlayer has no buffering control, no retry on stalls, and dies
    // on state errors (-38); every serious YouTube app (NewPipe, ViMusic,
    // InnerTune, SimpMusic) plays through ExoPlayer + a disk cache, which
    // is what makes flaky connections usable (stall = pause, not death;
    // replay from cache is instant). Local library files stay on
    // MediaPlayer — only the online path moves. 1.7.1: stable, and its
    // POM + Guava transitives are reachable from here (verified).
    implementation("androidx.media3:media3-exoplayer:1.7.1")
    implementation("androidx.media3:media3-datasource:1.7.1")
}
