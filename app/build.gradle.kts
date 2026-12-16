// Module build file: how the app itself is built.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose) // Compose compiler plugin (turns @Composable functions into UI code)
}

android {
    namespace = "com.sosmesh.app"   // package used for generated code (R class etc.)
    compileSdk = 36                 // the Android API we compile against

    defaultConfig {
        applicationId = "com.sosmesh.app" // unique ID of the app on a phone / Play Store
        minSdk = 26                       // oldest Android we support (8.0)
        targetSdk = 36                    // the Android behaviour we have tested against
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false // keep simple for the demo
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.androidx.datastore.preferences) // tiny local key-value storage for contacts

    implementation(libs.play.services.location)            // Google's "fused" location (GPS + Wi-Fi + cell)
    implementation(libs.kotlinx.coroutines.play.services)  // lets us "await()" Google's Task results

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)

    // The BOM chooses matching versions for every Compose library below.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
