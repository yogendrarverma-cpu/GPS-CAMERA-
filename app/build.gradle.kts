plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.gpscamera"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.gpscamera"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.0"
        manifestPlaceholders["googleMapsApiKey"] = providers.gradleProperty("googleMapsApiKey").orElse("").get()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    val camerax = "1.4.1"
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    implementation("androidx.camera:camera-video:$camerax")
    implementation("androidx.exifinterface:exifinterface:1.4.0")
    implementation("com.google.android.gms:play-services-maps:19.0.0")
}
