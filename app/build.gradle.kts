import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
}

// Release signing is read from an untracked `keystore.properties` at the repository root:
//   storeFile=keystore/wattsup-release.jks
//   storePassword=...
//   keyAlias=wattsup
//   keyPassword=...
// Without that file, `assembleRelease` still produces an unsigned APK for local verification.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        FileInputStream(keystorePropertiesFile).use { load(it) }
    }
}
val hasReleaseKeystore = keystorePropertiesFile.exists() && keystoreProperties.getProperty("storeFile") != null

// Default server URL: the hosted watts up global counter. Override at build time with
// `-PwattsupServerUrl=https://your.server` or the WATTSUP_SERVER_URL environment variable (for
// local development use http://10.0.2.2:8787); users can also change it at runtime in
// Settings → Global count → Connection.
val wattsupServerUrl: String = (
    (project.findProperty("wattsupServerUrl") as String?)
        ?: System.getenv("WATTSUP_SERVER_URL")
        ?: "https://wattsup.crqch.dev"
    ).trim().trimEnd('/')

val appVersionName = "0.4.16"
val appVersionCode = 27

// Optional ABI filter for single-architecture review builds, e.g. `-PwattsupAbi=arm64-v8a`.
// Unset (the default) keeps the full edition as one universal APK with every packaged ABI.
val wattsupAbi: String = (
    (project.findProperty("wattsupAbi") as String?)
        ?: System.getenv("WATTSUP_ABI")
        ?: ""
    ).trim()

// Google OAuth Android client IDs registered for the debug and release package names and signing
// certificates. Play services AuthorizationClient matches the installed package and certificate
// automatically; these are kept in BuildConfig so each build records its matching client ID.
val googleDriveDebugClientId: String = (
    (project.findProperty("wattsupGoogleDriveDebugClientId") as String?)
        ?: System.getenv("WATTSUP_GOOGLE_DRIVE_DEBUG_CLIENT_ID")
        ?: "1083530918601-6gqmqgbffrc7mlbfk6otn0tpr9t45fhk.apps.googleusercontent.com"
    ).trim()

val googleDriveProdClientId: String = (
    (project.findProperty("wattsupGoogleDriveProdClientId") as String?)
        ?: System.getenv("WATTSUP_GOOGLE_DRIVE_PROD_CLIENT_ID")
        ?: "1083530918601-b17c0n4vp5kfsu2bpbqrfcoflhfc9igs.apps.googleusercontent.com"
    ).trim()

android {
    namespace = "com.wattsup.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.wattsup.app"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        buildConfigField("String", "SERVER_URL", "\"${wattsupServerUrl.replace("\"", "\\\"")}\"")
        if (wattsupAbi.isNotEmpty()) {
            ndk {
                abiFilters += wattsupAbi.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            }
        }
        vectorDrawables {
            useSupportLibrary = true
        }
        // Temporary detector review tools (live overlay + telemetry recording/export). Enabled in
        // the 0.4.0 review builds; set to false or remove when tuning is finished.
        buildConfigField("boolean", "DETECTOR_REVIEW", "true")
    }

    // Two editions share the same application ID and signing key, so moving between them keeps
    // local history intact:
    // - full: unified APK with all ABIs, CameraX and on-device ML Kit face detection.
    // - lite: manual +1 counting only, no camera permission, no ML Kit, tiny universal APK.
    flavorDimensions += "edition"
    productFlavors {
        create("full") {
            dimension = "edition"
            buildConfigField("boolean", "CAMERA_COUNTING", "true")
            buildConfigField("String", "APP_VERSION_LABEL", "\"$appVersionName ($appVersionCode)\"")
        }
        create("lite") {
            dimension = "edition"
            buildConfigField("boolean", "CAMERA_COUNTING", "false")
            buildConfigField("String", "APP_VERSION_LABEL", "\"$appVersionName-lite ($appVersionCode)\"")
            versionNameSuffix = "-lite"
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            buildConfigField("String", "GOOGLE_DRIVE_CLIENT_ID", "\"${googleDriveDebugClientId.replace("\"", "\\\"")}\"")
        }
        release {
            buildConfigField("String", "GOOGLE_DRIVE_CLIENT_ID", "\"${googleDriveProdClientId.replace("\"", "\\\"")}\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseKeystore) {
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
        freeCompilerArgs += listOf("-opt-in=kotlin.RequiresOptIn")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
            )
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all {
                // Roborazzi reads this to record PNGs into app/build/outputs/roborazzi when the
                // Roborazzi Gradle tasks are invoked. Plain `testDebugUnitTest` runs stay side-effect free.
                it.systemProperty("robolectric.logging", "stdout")
            }
        }
    }
}

roborazzi {
    outputDir.set(file("build/outputs/roborazzi"))
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.animation)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)
    add("fullImplementation", libs.androidx.camera.core)
    add("fullImplementation", libs.androidx.camera.camera2)
    add("fullImplementation", libs.androidx.camera.lifecycle)
    add("fullImplementation", libs.androidx.camera.view)
    add("fullImplementation", libs.mlkit.face.detection)
    implementation(libs.play.services.auth)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
