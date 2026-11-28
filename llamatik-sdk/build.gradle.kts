plugins {
  alias(libs.plugins.android.library)
  id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21"
}

android {
  namespace = "com.llamatik.sdk"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    minSdk = 26
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
  }
}

kotlin {
  compilerOptions {    freeCompilerArgs.add("-opt-in=kotlin.time.ExperimentalTime")
  }
}

dependencies {
  // Published Llamatik core bundles the native libraries (no local core project dependency).
  api("com.llamatik:core:2.5.2")

  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
  implementation(libs.kotlinx.coroutines.core)
  implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
  implementation("org.jetbrains.kotlinx:kotlinx-io-core:0.8.0")

  implementation("io.ktor:ktor-client-core:3.3.3")
  implementation("io.ktor:ktor-client-android:3.3.3")
  implementation("io.ktor:ktor-client-content-negotiation:3.3.3")
  implementation("io.ktor:ktor-serialization-kotlinx-json:3.3.3")

  implementation("com.russhwolf:multiplatform-settings-no-arg:1.3.0")
  implementation("com.russhwolf:multiplatform-settings-serialization:1.3.0")
  implementation("co.touchlab:kermit:2.1.0")
}
