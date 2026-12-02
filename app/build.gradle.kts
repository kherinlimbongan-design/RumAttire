plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)

    // Mengaktifkan konfigurasi Firebase.
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.rumattire"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.rumattire"

        minSdk = 24
        targetSdk = 37

        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }
}

dependencies {

    // ==========================================
    // JETPACK COMPOSE
    // ==========================================

    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")

    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")


    // ==========================================
    // FIREBASE CLOUD MESSAGING
    // ==========================================

    // Firebase BoM mengatur versi library Firebase.
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))

    // Firebase Cloud Messaging untuk push notification.
    implementation("com.google.firebase:firebase-messaging")


    // ==========================================
    // QR CODE
    // ==========================================

    // Library untuk membuat QR Code.
    implementation("com.google.zxing:core:3.5.3")

    // Dukungan cetak.
    implementation("androidx.print:print:1.0.0")

    // Dukungan SVG.
    implementation("com.caverock:androidsvg-aar:1.4")


    // ==========================================
    // CAMERAX
    // ==========================================

    val cameraxVersion = "1.6.2"

    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")


    // ==========================================
    // GOOGLE ML KIT BARCODE SCANNING
    // ==========================================

    implementation("com.google.mlkit:barcode-scanning:17.3.0")


    // ==========================================
    // UNIT TEST
    // ==========================================

    testImplementation(libs.junit)


    // ==========================================
    // ANDROID TEST
    // ==========================================

    androidTestImplementation(platform(libs.androidx.compose.bom))

    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)


    // ==========================================
    // DEBUG
    // ==========================================

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}