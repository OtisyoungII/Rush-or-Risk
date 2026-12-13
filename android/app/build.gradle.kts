plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

android {
    namespace = "com.otisexecutionsystems.rushorrisk"
    buildFeatures { buildConfig = true }
    compileSdk = 36
    defaultConfig {
        applicationId = "com.otisexecutionsystems.rushorrisk"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0-android-dev"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
