plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.llamatik.host"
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
  compilerOptions {
    freeCompilerArgs.add("-opt-in=kotlin.time.ExperimentalTime")
  }
}

dependencies {
  // Published Llamatik core bundles the native libraries (no local core project dependency).
  api("com.llamatik:core:2.5.2")

  implementation(project(":llamatik-network"))
  implementation(project(":llamatik-server-lib"))

  implementation("io.ktor:ktor-server-cio:3.3.3")
  implementation(libs.androidx.core.ktx)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.coroutines.android)
}
