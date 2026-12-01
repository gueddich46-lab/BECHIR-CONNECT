plugins { id("com.android.application") }
android {
 namespace = "com.bechir.connect"
 compileSdk = 35
 defaultConfig { applicationId = "com.bechir.connect"; minSdk = 29; targetSdk = 34; versionCode = 6; versionName = "0.4.2" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
 implementation("com.google.zxing:core:3.5.3")
 implementation("com.journeyapps:zxing-android-embedded:4.3.0")
 // The scanner's published POM does not export all its runtime dependencies.
 implementation("androidx.core:core:1.13.1")
 implementation("androidx.fragment:fragment:1.6.2")
}

