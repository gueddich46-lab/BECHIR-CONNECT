plugins { id("com.android.application") }
android {
 namespace = "com.bechir.connect"
 compileSdk = 35
 defaultConfig { applicationId = "com.bechir.connect"; minSdk = 29; targetSdk = 34; versionCode = 12; versionName = "0.8" }
 signingConfigs {
  create("owner") {
   storeFile = System.getenv("CONNECT_KEYSTORE_PATH")?.let { file(it) }
   storePassword = System.getenv("CONNECT_KEYSTORE_PASSWORD")
   keyAlias = System.getenv("CONNECT_KEY_ALIAS")
   keyPassword = System.getenv("CONNECT_KEY_PASSWORD")
   storeType = "PKCS12"
  }
 }
 buildTypes { getByName("release") { signingConfig = signingConfigs.getByName("owner") } }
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

