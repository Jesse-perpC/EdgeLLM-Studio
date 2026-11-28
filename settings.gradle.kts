pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    // Fallback host: GitHub-hosted runners share an IP pool and Maven Central
    // can return 429 for plugin artifacts too.
    maven { url = uri("https://repo1.maven.org/maven2/") }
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
    mavenCentral()
    // repo.maven.apache.org rate-limits shared CI IPs with HTTP 429 when
    // downloading Robolectric's large nativeruntime-dist-compat jar. Try the
    // alternate canonical host before giving up.
    maven { url = uri("https://repo1.maven.org/maven2/") }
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
