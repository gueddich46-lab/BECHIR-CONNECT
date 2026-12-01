plugins { id("com.android.application") }
android {
 namespace = "com.bechir.connect"
 compileSdk = 35
 defaultConfig { applicationId = "com.bechir.connect"; minSdk = 29; targetSdk = 34; versionCode = 9; versionName = "0.5.1" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
// Keep the Kotlin standard library modules on the same version to avoid duplicate DEX classes.
configurations.configureEach {
 resolutionStrategy.force(
  "org.jetbrains.kotlin:kotlin-stdlib:1.8.22",
  "org.jetbrains.kotlin:kotlin-stdlib-jdk7:1.8.22",
  "org.jetbrains.kotlin:kotlin-stdlib-jdk8:1.8.22"
 )
}
dependencies {
 implementation("com.google.zxing:core:3.5.3")
 implementation("com.journeyapps:zxing-android-embedded:4.3.0")
 // The scanner's published POM does not export all its runtime dependencies.
 implementation("androidx.core:core:1.13.1")
 implementation("androidx.fragment:fragment:1.6.2")
}

