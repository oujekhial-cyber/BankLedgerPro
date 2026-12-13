plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.rahim.weatherwidget"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.rahim.weatherwidget"
        minSdk = 26
        targetSdk = 35
        versionCode = 2 + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0)
        versionName = "1.2.${System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0}"
    }
    // Public, non-production key: ensures debug APKs built on different runners can update each other.
    signingConfigs {
        getByName("debug") {
            storeFile = file("signing/public-debug.p12")
            storeType = "PKCS12"
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }

dependencies {
    testImplementation("junit:junit:4.13.2")
}
