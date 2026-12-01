plugins { id("com.android.application") }
android {
 namespace = "com.bechir.connect"
 compileSdk = 35
 defaultConfig { applicationId = "com.bechir.connect"; minSdk = 29; targetSdk = 34; versionCode = 5; versionName = "0.4.1" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.google.zxing:core:3.5.3"); implementation("com.journeyapps:zxing-android-embedded:4.3.0") }
