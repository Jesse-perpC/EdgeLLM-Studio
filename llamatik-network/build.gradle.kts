plugins {
  alias(libs.plugins.android.library)
  id("org.jetbrains.kotlin.plugin.serialization") version "2.2.10"
}

android {
  namespace = "com.llamatik.network"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    minSdk = 24
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
}

// AGP 9 built-in Kotlin: no org.jetbrains.kotlin.android plugin is applied.
// The published core artifact asks for Kotlin 2.4 stdlib; keep the compiler-aligned 2.2.10 one.
configurations.configureEach {
  resolutionStrategy.force(
    "org.jetbrains.kotlin:kotlin-stdlib:2.2.10",
    "org.jetbrains.kotlin:kotlin-stdlib-common:2.2.10",
    "org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.2.10",
    "org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.2.10",
  )
}

kotlin {
  compilerOptions {
    freeCompilerArgs.add("-Xskip-metadata-version-check")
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
