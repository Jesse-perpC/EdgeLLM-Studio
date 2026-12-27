import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import org.gradle.api.tasks.testing.Test

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
  alias(libs.plugins.ktlint)
}

val releaseKeystorePath = System.getenv("KEYSTORE_PATH") ?: "$rootDir/my-upload-key.jks"
val hasReleaseKeystore = file(releaseKeystorePath).exists()
val allowDebugSignedRelease = System.getenv("ALLOW_DEBUG_SIGNED_RELEASE") == "true"

val releaseStorePassword = System.getenv("STORE_PASSWORD")
val releaseKeyAlias = System.getenv("KEY_ALIAS") ?: "upload"
val releaseKeyPassword = System.getenv("KEY_PASSWORD")

android {
  namespace = "com.perpcorp.edgellm"
  ndkVersion = "27.3.13750724"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.aistudio.edgellm.qvmxrp"
    minSdk = 26
    targetSdk = 37
    // Semantic version. Tag builds (v1.2.3) inherit the tag name; branch and
    // local builds use the default below. versionCode is derived from the
    // version (major * 10000 + minor * 100 + patch) so it is deterministic and
    // always increases for a new release.
    val semanticVersion =
      System.getenv("APP_VERSION_NAME")?.takeIf { it.isNotBlank() }
        ?: System.getenv("GITHUB_REF_NAME")
          ?.takeIf { System.getenv("GITHUB_REF_TYPE") == "tag" }
          ?.removePrefix("v")
        ?: "1.3.0"
    val semanticCode =
      semanticVersion.split(".").let { parts ->
        val major = parts.getOrNull(0)?.toIntOrNull() ?: 1
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        major * 10000 + minor * 100 + patch
      }
    versionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: semanticCode
    versionName = semanticVersion

    // Safety net when secrets plugin skips blank .env values
    buildConfigField("String", "GEMINI_API_KEY", "\"\"")
    // Derived from the same EDGELLM_GPU_VULKAN env var that is passed to
    // CMake below (see nativeGpuArgs), so a Vulkan-offloaded .so can never
    // claim CPU-only in BuildConfig or vice versa. Default is the honest
    // one: a stock-NDK build has no Vulkan backend linked.
    val ggmlVulkanCompiled = (System.getenv("EDGELLM_GPU_VULKAN") ?: "false").toBoolean()
    buildConfigField("boolean", "GGML_VULKAN_COMPILED", ggmlVulkanCompiled.toString())
    buildConfigField("String", "FLAVOR", "\"standard\"")
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    ndk {
      abiFilters += listOf("arm64-v8a", "x86_64")
    }
  }

  signingConfigs {
    create("debugConfig") {
      storeFile = file("$rootDir/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
    create("release") {
      if (hasReleaseKeystore) {
        storeFile = file(releaseKeystorePath)
        storePassword = releaseStorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
        enableV1Signing = false
        enableV2Signing = true
        enableV3Signing = true
      }
    }
  }

  // GPU/NPU backends are OFF by default (see src/main/cpp/CMakeLists.txt):
  // a stock NDK cannot build them. Opt in per build with env vars, e.g.
  //   EDGELLM_GPU_VULKAN=true ./gradlew assembleRelease
  // The values are normalized to true/false here so the same booleans that
  // reach CMake are exactly the ones computed into BuildConfig above — the
  // flag can never desync between native and Java.
  // AGP 9.x: CMake arguments/flags are no longer accepted on the
  // module-level externalNativeBuild block (it now only configures
  // path/version); they are set per build type and merged into the
  // variant's native build by AGP.
  val nativeGpuArgs =
    listOf(
      "EDGELLM_GPU_OPENCL" to "EDGELLM_GPU_OPENCL",
      "EDGELLM_GPU_VULKAN" to "EDGELLM_GPU_VULKAN",
      "EDGELLM_NPU_HEXAGON" to "EDGELLM_NPU_HEXAGON",
    ).map { (option, envVar) ->
      "-D$option=" + (System.getenv(envVar) ?: "false").toBoolean()
    }

  buildTypes {
    debug {
      signingConfig = signingConfigs.getByName("debugConfig")
      externalNativeBuild {
        cmake {
          if (nativeGpuArgs.isNotEmpty()) arguments(*nativeGpuArgs.toTypedArray())
        }
      }
    }
    release {
      isDebuggable = false
      isCrunchPngs = true
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      when {
        hasReleaseKeystore -> signingConfig = signingConfigs.getByName("release")
        // CI ONLY, explicitly opted in via env. A debug-signed "release" APK
        // must never be published: it carries the publicly known android
        // debug key and Play will reject it.
        allowDebugSignedRelease -> signingConfig = signingConfigs.getByName("debug")
        // Otherwise leave unsigned and fail loudly only when a release APK is
        // actually packaged (see the guard below), so debug/lint/test tasks
        // still work without a keystore.
      }
      externalNativeBuild {
        cmake {
          if (nativeGpuArgs.isNotEmpty()) arguments(*nativeGpuArgs.toTypedArray())
        }
      }
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }

  // Always build the native GGUF engine. A missing llama.cpp submodule must be
  // a loud CMake error (see src/main/cpp/CMakeLists.txt), never a silently
  // GGUF-disabled APK. Skipping CMake here also made the CI .so checks pass a
  // build that could not run any GGUF model.
  externalNativeBuild {
    cmake {
      path = file("src/main/cpp/CMakeLists.txt")
      version = "3.22.1"
    }
  }

  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      isReturnDefaultValues = true
      // Robolectric downloads its android-all jars at test runtime; the
      // default Maven host rate-limits shared CI IPs with HTTP 429.
      // Configured below via tasks.withType<Test>().
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Robolectric fetches android-all jars at test runtime; point it at the
// alternate Maven Central host to avoid 429s from repo.maven.apache.org.
tasks.withType<Test>().configureEach {
  systemProperty("robolectric.dependency.repo.url", "https://repo1.maven.org/maven2/")
}

// Fail loudly only when a release APK/AAB is actually packaged without a real
// key, so debug, lint, and test tasks work on machines without signing material.
tasks.configureEach {
  if (name == "packageRelease" || name == "packageReleaseBundle") {
    doFirst {
      if (!hasReleaseKeystore && !allowDebugSignedRelease) {
        throw GradleException(
          "Release keystore not found at $releaseKeystorePath. Provide a real upload key " +
            "via KEYSTORE_PATH (+ STORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD), or set " +
            "ALLOW_DEBUG_SIGNED_RELEASE=true for CI-only debug-signed artifacts.",
        )
      }
      if (hasReleaseKeystore && (releaseStorePassword.isNullOrBlank() || releaseKeyPassword.isNullOrBlank())) {
        throw GradleException(
          "Release keystore found at $releaseKeystorePath but STORE_PASSWORD and KEY_PASSWORD " +
            "must both be set for a signed release build.",
        )
      }
    }
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // Real on-device weight inference for Gemma/LiteRT .task models (MediaPipe LLM Inference API).
  // If manifest merger ever reports a minSdk conflict from this AAR, raise app minSdk to 26.
  implementation(libs.mediapipe.tasks.genai)
  // Real image generation via MediaPipe Vision Image Generator.
  implementation(libs.mediapipe.tasks.vision.image.generator)
  // Real ONNX Runtime for .onnx decoder models. Ships CPU + NNAPI + XNNPACK.
  // Replaces the previous ONNX branch, which produced canned text because no
  // ONNX runtime was ever on the classpath.
  implementation(libs.onnxruntime.android)
  // Real TensorFlow Lite runtime for .tflite classifiers (MobileBERT).
  // Replaces the path that answered classification prompts from the
  // hardcoded knowledge engine.
  implementation(libs.tensorflow.lite)
  implementation(libs.generative.ai)

  // Llamatik SDK modules (on-device LLM/STT/SD/VLM bridges, agents, RAG, LAN server).
  implementation(project(":llamatik-sdk"))
  implementation(project(":llamatik-sdk-agent"))
  implementation(project(":llamatik-network"))
  implementation(project(":llamatik-server-lib"))
  implementation(project(":llamatik-host"))

  // implementation(libs.play.services.location)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.json)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
