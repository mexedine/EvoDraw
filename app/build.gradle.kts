plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("com.diffplug.spotless")
}

// Single source of truth for the shipped version: the VERSION file at the
// repository root (e.g. "1.4.0"). The release workflow publishes GitHub
// Releases from it (tag v<version>), and versionName/versionCode derive
// from it so EvoUpdateChecker compares the installed app against real
// releases. Bumping VERSION on main is all it takes to ship a new build.
val evodrawVersion = rootProject.file("VERSION")
    .takeIf { it.exists() }?.readText()?.trim()?.removePrefix("v")?.ifEmpty { null }
    ?: "1.4.0"
val evodrawVersionParts = evodrawVersion.split('.')
    .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
val evodrawVersionCode = evodrawVersionParts.getOrElse(0) { 0 } * 10000 +
    evodrawVersionParts.getOrElse(1) { 0 } * 100 +
    evodrawVersionParts.getOrElse(2) { 0 }

android {
    namespace = "com.evodraw.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.evodraw.app"
        minSdk = 26
        targetSdk = 35
        versionCode = evodrawVersionCode
        versionName = evodrawVersion

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing credentials are supplied by GitHub Actions secrets.
    // A missing keystore path keeps local assembleRelease builds installable
    // with the debug key, but the publishing workflow explicitly requires all
    // release secrets and always builds the release variant.
    signingConfigs {
        create("release") {
            System.getenv("EVODRAW_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }?.let { keystorePath ->
                storeFile = file(keystorePath)
                storePassword = System.getenv("EVODRAW_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("EVODRAW_KEY_ALIAS")
                keyPassword = System.getenv("EVODRAW_KEY_PASSWORD")
                    ?: System.getenv("EVODRAW_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (!System.getenv("EVODRAW_KEYSTORE_FILE").isNullOrBlank()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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

    testOptions {
        unitTests.isReturnDefaultValues = true
        // Required for Robolectric (real Android resources/SharedPreferences in unit tests)
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Compose renders whole screens in headless UI tests; the default heap OOMs
            it.maxHeapSize = "2g"
            // Robolectric downloads its android-all jar at test time. repo1.maven.org rate-limits
            // CI runners (HTTP 429) when several jobs fetch it in parallel, which fails every
            // Robolectric test with MavenArtifactFetcher; the Google mirror serves it reliably.
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2"
            )
            it.systemProperty("robolectric.dependency.repo.id", "google-maven-central")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.print)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)

    // Headless Compose UI tests run on Robolectric in the unit-test source set
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation(libs.androidx.ui.test.manifest)

    // The compose BOM must also be on the androidTest classpath, otherwise
    // ui-test-junit4 resolves without a version and lintDebug fails
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.ui.test.junit4)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

spotless {
    kotlin {
        ktlint()
    }
}