plugins {
  alias(libs.plugins.android.library)
  id("org.jetbrains.kotlin.plugin.serialization") version "2.2.10"
}

android {
  // No `server-lib` hyphen in JVM package names; published artifact id is `com.llamatik:server`.
  namespace = "com.llamatik.server"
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
    freeCompilerArgs.add("-opt-in=kotlin.time.ExperimentalTime")
    // kotlin.uuid.Uuid.random() was experimental until Kotlin 2.4.
    freeCompilerArgs.add("-opt-in=kotlin.uuid.ExperimentalUuidApi")
  }
}

dependencies {
  // Published Llamatik core bundles the native libraries (no local core project dependency).
  api("com.llamatik:core:2.5.2")

  api("io.ktor:ktor-server-core:3.3.3")
  api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

  implementation("io.ktor:ktor-server-status-pages:3.3.3")
  implementation("io.ktor:ktor-server-content-negotiation:3.3.3")
  implementation("io.ktor:ktor-serialization-kotlinx-json:3.3.3")

  implementation(libs.kotlinx.coroutines.core)
}
