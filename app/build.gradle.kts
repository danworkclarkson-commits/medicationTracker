plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.danworkclarkson.medicationtracker"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.danworkclarkson.medicationtracker"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // A fixed, public key. Every build must be signed with the same key or Android refuses
    // to update in place, and uninstalling would erase the pill history.
    signingConfigs {
        create("shared") {
            storeFile = file("signing.keystore")
            storePassword = "medication"
            keyAlias = "medicationtracker"
            keyPassword = "medication"
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("shared") }
        release { signingConfig = signingConfigs.getByName("shared") }
    }
    testBuildType = "release" // the emulator tests the same build people install

    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:core:1.7.0")
}
