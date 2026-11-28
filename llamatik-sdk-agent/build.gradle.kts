plugins {
  alias(libs.plugins.android.library)
  id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21"
}

android {
  // Hyphens are illegal in JVM package names, so the original KMP namespace is kept.
  namespace = "com.llamatik.sdk.agent"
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
