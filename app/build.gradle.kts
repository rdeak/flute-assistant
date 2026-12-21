// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Release signing. Credentials never live in the repo: they come from the environment
// (FLUTE_ASSISTANT_STORE_PASSWORD and friends, e.g. injected at build time from AWS Secrets
// Manager) or from keystore.properties in the project root (gitignored, see docs/release).
// Without them the release build is left unsigned so any machine can still compile it.
val keystoreProperties = Properties().apply {
    val file = rootDir.resolve("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun signingValue(property: String, envVar: String): String? =
    System.getenv(envVar)?.takeIf { it.isNotBlank() } ?: keystoreProperties.getProperty(property)
val releaseStoreFile = signingValue("storeFile", "FLUTE_ASSISTANT_STORE_FILE")?.let { rootDir.resolve(it) }
val releaseStorePassword = signingValue("storePassword", "FLUTE_ASSISTANT_STORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "FLUTE_ASSISTANT_KEY_ALIAS") ?: "upload"
val releaseKeyPassword = signingValue("keyPassword", "FLUTE_ASSISTANT_KEY_PASSWORD") ?: releaseStorePassword
val canSignRelease = releaseStoreFile?.exists() == true && releaseStorePassword != null

android {
    namespace = "hr.bertlab.fluteassistant"
    compileSdk {
        // Compose 1.13.1 (BOM 2026.12.00) asks for 37.1's APIs; targetSdk stays 37.
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "hr.bertlab.fluteassistant"
        minSdk = 24
        targetSdk = 37
        versionCode = (property("fluteAssistant.versionCode") as String).toInt()
        versionName = property("fluteAssistant.versionName") as String

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (canSignRelease) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            // Whole-app R8 (shrink, optimize, obfuscate). Keep rules come from the libraries'
            // consumer rules. Upload app/build/outputs/mapping/release/mapping.txt to Play so
            // crash reports are readable. (A package-scoped optimization was tried and crashed
            // at startup with an IllegalAccessError in androidx.startup.)
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        // With AGP's built-in Kotlin, Kotlin's jvmTarget follows targetCompatibility.
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    androidResources {
        // Shipped languages: English (default resources), Croatian, German, Spanish, Italian and French
        // (the four since 2026-12-17). Other library locales are stripped, and Play lists exactly these.
        @Suppress("UnstableApiUsage")
        localeFilters += listOf("en", "hr", "de", "es", "it", "fr")
    }
    sourceSets {
        // The screen tests (src/androidTest) are compiled a second time as JVM tests and run under
        // Robolectric by testDebugUnitTest: all of them in seconds, where the emulator takes many
        // minutes. The few a JVM cannot judge skip themselves there (needsDevice()). The emulator
        // run (connectedDebugAndroidTest) stays the check before a release. Android Studio lists
        // a folder under one source set only, so it shows these files as instrumented tests.
        getByName("test") {
            java.directories.add("src/androidTest/java")
            kotlin.directories.add("src/androidTest/java")
        }
    }
    testOptions {
        // Robolectric reads the app's real resources (strings in both languages, the font).
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // Robolectric reaches into the JDK for file descriptors, which Java 17+ refuses without this.
            test.jvmArgs("--add-exports=java.base/jdk.internal.access=ALL-UNNAMED")
            // captureToImage draws through the hardware renderer, which is what a device does.
            test.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            // A recorded "Your turn" session to replay on the JVM (SessionReplayTest; see
            // ui/flute/CLAUDE.md, "Sessions"): -Psession=<folder>, relative to the repository
            // root, and -Psweep=<rule>:<v1>,<v2>,... The task is never up to date while one is
            // named, so a second replay of the same folder runs again.
            val session = providers.gradleProperty("session").map { rootDir.resolve(it).absolutePath }.getOrElse("")
            test.systemProperty("fa.session", session)
            test.systemProperty("fa.sweep", providers.gradleProperty("sweep").getOrElse(""))
            if (session.isNotEmpty()) test.outputs.upToDateWhen { false }
            // -Pgate=1 lets ScalesGatePictures save its pictures (build/reports/scales-gate); it is never up to date then.
            val gate = providers.gradleProperty("gate").getOrElse("")
            test.systemProperty("fa.gate", gate)
            if (gate.isNotEmpty()) test.outputs.upToDateWhen { false }
            // The website's tune library and scales, which LibraryTunesTest checks against the app's reader (and whose
            // scales it writes again with WRITE_SCALES=1): inputs, so a changed file or the flag runs the tests again
            // rather than leaving them "up to date" over a file nobody checked (the review of 2026-12-02).
            for (dir in listOf("site/public/musicxml", "site/public/scales")) {
                test.inputs.dir(rootDir.resolve(dir)).withPropertyName(dir).withPathSensitivity(PathSensitivity.RELATIVE).optional()
            }
            for (file in listOf("site/src/data/tunes.ts", "site/src/data/scales.json")) {
                test.inputs.file(rootDir.resolve(file)).withPropertyName(file).withPathSensitivity(PathSensitivity.RELATIVE).optional()
            }
            test.inputs.property("writeScales", providers.environmentVariable("WRITE_SCALES").orElse(""))
        }
    }
}

// Android Studio reads Kotlin with its own compiler (2.4.255-dev in 2026.2), where `val _ = ...` is still an experimental
// feature, on by default from Kotlin 2.5, the catalog's. Only a sync hands it this flag, so the editor stops marking those lines
// as errors; no build compiles with it, from Android Studio or the command line. Drop it once the IDE's Kotlin reaches 2.5.
if (providers.systemProperty("idea.sync.active").orNull == "true") {
    kotlin {
        compilerOptions {
            freeCompilerArgs.add("-XXLanguage:+UnnamedLocalVariables")
        }
    }
}

dependencies {
    // AndroidX core + Activity/Lifecycle
    implementation(libs.androidx.core.ktx)
    // In-app language switch: AppCompatDelegate.setApplicationLocales works back to minSdk.
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Jetpack Compose + Material 3
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Leak detection, only in a debug build made with -PleakCanary (for the emulator): it freezes the
    // app for each heap dump and adds a launcher icon, which the debug build on a child's phone and
    // the Robolectric runs of testDebugUnitTest must not have.
    if (providers.gradleProperty("leakCanary").isPresent) {
        debugImplementation(libs.leakcanary.android)
    }

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    // Hilt 2.61 brings kotlin-metadata-jvm 2.4, which refuses Kotlin 2.5 classes; drop this once a Hilt release brings 2.5.
    ksp(libs.kotlin.metadata.jvm)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    // Unit tests
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // The screen tests on the JVM (the sourceSets block above): Robolectric and what the tests use.
    testImplementation(libs.robolectric)
    testImplementation(libs.kxml2)
    testImplementation(libs.androidx.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    // The Espresso the Compose rule brings by itself is too old for API 34 and later.
    testImplementation(libs.androidx.espresso.core)

    // Instrumented tests
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    // FileBookStoreTest (androidTest, run on the emulator too) drives the store's dispatcher with runTest.
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
