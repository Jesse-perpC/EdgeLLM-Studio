plugins {
  alias(libs.plugins.android.library)
  id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21"
}

android {
  namespace = "com.llamatik.network"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    minSdk = 26
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
  }
}

kotlin {
  compilerOptions {
  }
}

dependencies {
  // Published Llamatik core bundles the native libraries (no local core project dependency).
  api("com.llamatik:core:2.5.2")

  implementation("io.ktor:ktor-client-core:3.3.3")
  implementation("io.ktor:ktor-client-android:3.3.3")
  implementation("io.ktor:ktor-client-content-negotiation:3.3.3")
  implementation("io.ktor:ktor-serialization-kotlinx-json:3.3.3")

  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
  implementation(libs.kotlinx.coroutines.core)
  implementation("co.touchlab:kermit:2.1.0")
}
