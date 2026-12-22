plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.example.instrumentcalc"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.instrumentcalc.v11"
        minSdk = 26
        targetSdk = 35
        versionCode = 11
        versionName = "11.0"
    }
  compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
dependencies {
    implementation("org.apache.poi:poi-ooxml:5.2.5")
}
