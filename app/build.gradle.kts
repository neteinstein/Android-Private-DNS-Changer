import java.time.Duration

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.kover)
    alias(libs.plugins.play.publisher)
}

kotlin {
    jvmToolchain(21)
}

hilt {
    // Aggregate in the KSP step instead of Hilt's separate javac task: that task reads Kotlin
    // metadata through Dagger's bundled kotlin-metadata-jvm, which (as of Dagger 2.61) cannot read
    // Kotlin 2.5 metadata. KSP reads the classes itself, so this works with any Kotlin version.
    enableAggregatingTask = false
}

android {
    namespace = "org.neteinstein.privatednschanger"
    // Compose 1.13 (BOM 2026.11.01) needs compileSdk 37.1 or later; minor SDK levels need this form.
    compileSdk {
        version =
            release(
                libs.versions.android.compileSdk
                    .get()
                    .toInt(),
            ) {
                minorApiLevel =
                    libs.versions.android.compileSdkMinor
                        .get()
                        .toInt()
            }
    }

    defaultConfig {
        applicationId = "org.neteinstein.privatednschanger"
        // Private DNS exists since Android 9; the quick settings tile APIs used need 29+.
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
        // .github/workflows/release.yml sets these from the run number, so every release has a
        // unique, increasing versionCode without editing this file. Local builds use the defaults.
        versionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("APP_VERSION_NAME") ?: "1.0.0"
    }

    // Filled by release.yml from Action secrets (KEYSTORE_BASE64 decoded to KEYSTORE_FILE, plus
    // KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD). Unset locally: see the release fallback below.
    signingConfigs {
        create("release") {
            val keystoreFile = System.getenv("KEYSTORE_FILE")
            if (keystoreFile != null) {
                storeFile = file(keystoreFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 (full mode, see gradle.properties) shrinks, optimises and obfuscates, and drops
            // unused resources. Keep rules live in proguard-rules.pro; scripts/verify-obfuscation.sh
            // checks the result on every PR and release.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Real release key on CI; debug signing otherwise, so `./gradlew assembleRelease`
            // still works on a machine without the secrets.
            signingConfig =
                if (System.getenv("KEYSTORE_FILE") != null) {
                    signingConfigs.getByName("release")
                } else {
                    signingConfigs.getByName("debug")
                }
        }
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Robolectric's SDK 36 shadows reach into JDK internals.
                it.jvmArgs("--add-exports=java.base/jdk.internal.access=ALL-UNNAMED")
            }
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkDependencies = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    // Glance runs every widget session as a WorkManager job but only asks for an old WorkManager
    // that predates targetSdk 34+. Pin a current one.
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.coroutines.android)

    // Optional: grants WRITE_SECURE_SETTINGS through Shizuku, for people without a computer.
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.work.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// A hung Robolectric test (e.g. one blocking the main looper) fails the build instead of running
// until the CI job's time limit.
tasks.withType<Test>().configureEach {
    timeout.set(Duration.ofMinutes(15))
}

roborazzi {
    outputDir.set(file("src/test/screenshots"))
}

kover {
    reports {
        filters {
            excludes {
                // Hilt / Dagger generated code.
                classes(
                    "*Hilt_*",
                    "*_Factory",
                    "*_Factory\$*",
                    "*_HiltModules*",
                    "*_MembersInjector",
                    "*_GeneratedInjector",
                    "*_ComponentTreeDeps",
                    "*_Impl",
                    "dagger.hilt.*",
                    "hilt_aggregated_deps.*",
                    "org.neteinstein.privatednschanger.DaggerPrivateDnsApp_HiltComponents_SingletonC*",
                    "org.neteinstein.privatednschanger.PrivateDnsApp_HiltComponents*",
                    "org.neteinstein.privatednschanger.BuildConfig",
                    "org.neteinstein.privatednschanger.ComposableSingletons*",
                    "*ComposableSingletons*",
                )
            }
        }
        verify {
            rule {
                minBound(70)
            }
        }
    }
}

// Uploads the release App Bundle to the Play Console (`publishReleaseBundle`, run by release.yml
// only when the ANDROID_PUBLISHER_CREDENTIALS secret exists). Goes to the "internal" track unless
// PLAY_TRACK says otherwise, so nothing reaches production without a promotion in the console.
// release.yml validates the secret's JSON and writes it to PLAY_SERVICE_ACCOUNT_FILE
// (scripts/play-credentials.py); without that variable the plugin reads ANDROID_PUBLISHER_CREDENTIALS.
play {
    System.getenv("PLAY_SERVICE_ACCOUNT_FILE")?.takeIf { it.isNotBlank() }?.let { serviceAccountCredentials.set(file(it)) }
    track.set(System.getenv("PLAY_TRACK")?.takeIf { it.isNotBlank() } ?: "internal")
    defaultToAppBundles.set(true)
}
