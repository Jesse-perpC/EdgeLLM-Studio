# llamatik-server-lib (Android-only conversion)

Converted from Llamatik `:server-lib` (`src/commonMain/kotlin`, plus the JVM `Platform` actual
adapted for Android). All sources are in `src/main/java/com/llamatik/...`; packages are unchanged.

## Code removed or guarded

- `src/main/java/com/llamatik/util/Platform.kt`: removed all `expect` declarations (`Lock`,
  `blockingDispatcher`, `secureRandomBytes`, `envVar`, `pathSeparator`, `normalizeAbsolutePath`,
  `SendChannel.sendBlocking`). Only the shared `Lock.withLock` inline helper remains.
- `src/main/java/com/llamatik/util/Platform.android.kt` (renamed from `Platform.jvm.kt`): all
  `actual` modifiers were removed. `normalizeAbsolutePath` was rewritten from
  `java.nio.file.Path.of(...).toAbsolutePath().normalize()` to
  `File(raw).canonicalFile.absolutePath`: `java.nio.file` is only available from Android API 26,
  while this module's `minSdk` is 24. Invalid/NUL paths still throw `IllegalArgumentException` so
  `PathValidator` and the `StatusPages` handler still return HTTP 400.
- Not copied: `iosMain` (`platform.Foundation`, `platform.Security`, `getenv`) and all `jvmTest`
  sources.

## Build notes

- `:core` is replaced by `com.llamatik:core:2.5.2`; that artifact's Kotlin 2.4 metadata requires
  `-Xskip-metadata-version-check` with KGP 2.2.10.
- `kotlin.uuid.Uuid.random()` (stable only in Kotlin 2.4) and `Clock` are enabled with
  `-opt-in=kotlin.uuid.ExperimentalUuidApi` and `-opt-in=kotlin.time.ExperimentalTime`.
- Uses `api(io.ktor:ktor-server-core:3.3.3)` and `api(kotlinx-serialization-json:1.8.1)` because
  the former commonMain API exposed them to hosts. Ktor 3.3.3/serialization 1.8.1 are the newest
  releases published with Kotlin 2.2-compatible metadata.
- Namespace is `com.llamatik.server` (the published artifact id); `com.llamatik.server-lib` would
  be an invalid JVM package name.

- The Kotlin stdlib is forced to 2.2.10 in each module so the core artifact cannot pull a newer
  (Kotlin 2.4) stdlib into a Kotlin 2.2.10 compilation.
