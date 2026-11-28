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
  }
}

rootProject.name = "EdgeLLM Studio"

include(":app")
