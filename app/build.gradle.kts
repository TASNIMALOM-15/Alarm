plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.jhotpot.alarm"
    compileSdk = 34
    defaultConfig { applicationId = "com.jhotpot.alarm"; minSdk = 26; targetSdk = 34; versionCode = 8; versionName = "8.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
