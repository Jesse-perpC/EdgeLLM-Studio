plugins {
  alias(libs.plugins.android.library)
  id("org.jetbrains.kotlin.plugin.serialization") version "2.2.10"
}

android {
  // Hyphens are illegal in JVM package names, so the original KMP namespace is kept.
  namespace = "com.llamatik.sdk.agent"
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
  }
}

dependencies {
  api(project(":llamatik-sdk"))

  implementation(libs.androidx.core.ktx)
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
  implementation(libs.kotlinx.coroutines.core)
  implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
  implementation("com.russhwolf:multiplatform-settings-no-arg:1.3.0")
  implementation("com.russhwolf:multiplatform-settings-serialization:1.3.0")
  implementation("co.touchlab:kermit:2.1.0")
}
