plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "fr.venga.dashboard"
    compileSdk = 34
    signingConfigs {
        getByName("debug") {
            storeFile = file("venga-debug.keystore")
            storePassword = "android"; keyAlias = "venga"; keyPassword = "android"
        }
    }
    defaultConfig {
        applicationId = "fr.venga.dashboard"
        minSdk = 23; targetSdk = 34
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt(); versionName = "1.0"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
