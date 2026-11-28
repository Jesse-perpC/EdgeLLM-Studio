# llamatik-host (Android-only conversion)

Converted from Llamatik `:host`. Kotlin from `src/commonMain/kotlin`, `src/androidMain/kotlin`,
`src/serverShared/kotlin` and `src/jvmShared/kotlin` (the latter two were already compiled into
`androidMain` by the KMP build) is now in `src/main/java`. The Android manifest and
`res/values/strings.xml` were copied to `src/main/AndroidManifest.xml` and `src/main/res/`.
Packages remain `com.llamatik.host.*`.

## Code removed or guarded

- `src/main/java/com/llamatik/host/EmbeddedServer.kt`: removed the `expect class EmbeddedServer`
  declaration (and moved its KDoc to the implementation) and the `internal expect fun
  localIpAddresses()` declaration. All shared types (`HostConfig`, `EmbeddedServerState`,
  `LlamatikHost`, `LoadedModels`, `LocalInferenceActivity`, …) are unchanged.
- `src/main/java/com/llamatik/host/EmbeddedServer.server.kt` (from `serverShared`): the former
  `actual class EmbeddedServer actual constructor` is now a plain `class EmbeddedServer`; all
  `actual` modifiers on members were removed.
- `src/main/java/com/llamatik/host/LocalAddresses.android.kt` (renamed from `LocalAddresses.jvm.kt`):
  `internal actual fun localIpAddresses()` became `internal fun localIpAddresses()`; the
  `java.net.NetworkInterface` implementation is Android-compatible.
- Not copied: `iosMain` (`kotlinx.cinterop`, `platform.posix`, `getifaddrs`), `wasmJsMain` stubs,
  and `jvmTest`. The WASM "unsupported" implementation is irrelevant on Android.

## Build notes

- Depends on `project(":llamatik-network")`, `project(":llamatik-server-lib")`, and the published
  `com.llamatik:core:2.5.2` (never `project(":core")`).
- `ktor-server-cio:3.3.3` supplies the engine; Ktor server core and the Llamatik server API come
  transitively from `llamatik-server-lib`.
- `androidx.core.ktx` provides `ServiceCompat`/`ContextCompat`/`NotificationCompat`;
  `kotlinx-coroutines-android` provides `Dispatchers.Main` used by `EmbeddedServerService`.
- `-Xskip-metadata-version-check` and `-opt-in=kotlin.time.ExperimentalTime` keep Kotlin 2.2.10
  compatible with the published core artifact and `TimeSource` usage.

- The Kotlin stdlib is forced to 2.2.10 in each module so the core artifact cannot pull a newer
  (Kotlin 2.4) stdlib into a Kotlin 2.2.10 compilation.
