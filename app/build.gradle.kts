plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.impera.islamrehberi"
    compileSdk = 35
    dependencies {\n    implementation("androidx.core:core-ktx:1.15.0")\n}\ndefaultConfig {
        applicationId = "com.impera.islamrehberi"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }
}
