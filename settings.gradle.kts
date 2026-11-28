pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    // Alternate Maven Central host first: shared CI IPs get 429s from
    // repo.maven.apache.org on large plugin/dependency artifacts.
    maven { url = uri("https://repo1.maven.org/maven2/") }
    mavenCentral()
    gradlePluginPortal()
  }
}

// No Java toolchain DSL is used in this build (AGP compiles with the JDK
// installed by CI), so the foojay resolver convention plugin is unnecessary.
// Keeping it made every build depend on the Gradle Plugin Portal being up at
// settings-evaluation time; a transient 404/5xx there failed CI before any
// source was compiled.

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    // repo.maven.apache.org rate-limits shared CI IPs with HTTP 429 on large
    // jars (Robolectric's nativeruntime-dist-compat). Use the alternate Maven
    // Central host first; Gradle does not reliably fail over after a 429.
    maven { url = uri("https://repo1.maven.org/maven2/") }
    mavenCentral()
  }
}

rootProject.name = "EdgeLLM Studio"

include(":app")

// Llamatik SDK modules (Android-only ports of the upstream KMP modules).
include(":llamatik-server-lib")
include(":llamatik-network")
include(":llamatik-sdk")
include(":llamatik-sdk-agent")
include(":llamatik-host")
