import java.security.KeyStore
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

val updateKey = file(System.getProperty("user.home") + "/.android/rpe11.keystore")
val preview = providers.gradleProperty("sideBySide").isPresent
val checkUpdateKey by tasks.registering {
    doLast {
        check(updateKey.isFile) { "Install the original RPE 11 keystore in ~/.android or use -PsideBySide for preview builds." }
        val store = KeyStore.getInstance(updateKey, "android".toCharArray())
        val cert = store.getCertificate("androiddebugkey")
        val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
        check(digest.joinToString("") { "%02x".format(it) } ==
            "31caa174864f29fb9155accbd359bfc84c4b4bfde0530408147b7033866bd294") {
            "Wrong RPE 11 signing certificate"
        }
    }
}

android {
    testOptions.unitTests.isIncludeAndroidResources = true
    namespace = "com.antigravity.ironlog"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.antigravity.ironlog"
        manifestPlaceholders["appLabel"] = "@string/app_name"
        minSdk = 26
        targetSdk = 35
        versionCode = 36
        versionName = "2.10.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val original = signingConfigs.create("original") {
        storeFile = updateKey
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
    }
    buildTypes {
        if (!preview) configureEach { signingConfig = original }
        if (providers.gradleProperty("sideBySide").isPresent) {
            configureEach {
                applicationIdSuffix = ".preview"
                versionNameSuffix = "-preview"
                manifestPlaceholders["appLabel"] = "RPE 11 Preview"
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (preview) signingConfig = signingConfigs.getByName("debug")
        }
        if (!preview) create("sandbox") {
            initWith(getByName("release"))
            applicationIdSuffix = ".sandbox"
            versionNameSuffix = "-test"
            manifestPlaceholders["appLabel"] = "RPE 11 Test"
            matchingFallbacks += "release"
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

if (!preview) tasks.matching { it.name.startsWith("validateSigning") }.configureEach { dependsOn(checkUpdateKey) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Room local persistence
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // DataStore preferences
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Android Health Connect (steps sync)
    implementation("androidx.health.connect:connect-client:1.1.0-alpha11")

    // Kotlinx Serialization for JSON export/import and exercise DB
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Unit testing
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
