# llamatik-network (Android-only conversion)

Converted from Llamatik `:network`. `src/commonMain/kotlin` and `src/androidMain/kotlin` were merged
into `src/main/java`; packages remain `com.llamatik.network.*`.

## Code removed or guarded

- Deleted `src/main/java/com/llamatik/network/discovery/NodeDiscovery.kt` (the commonMain file): it
  contained only the `expect object NodeDiscovery` declaration and no other types.
- `src/main/java/com/llamatik/network/discovery/NodeDiscovery.android.kt`: `actual object` became
  `object`, the `actual` modifiers were dropped from all four functions, and
  `startAdvertising(port, serviceName)` regained the common declaration's default
  `serviceName = "Llamatik"` so the public API is unchanged.
- Not copied: `iosMain` (`platform.Foundation.NSNetService`, `dispatch_*`), `jvmMain` (JMDNS /
  `java.net` discovery) and `wasmJsMain` discovery stubs. The Android implementation uses
  `NsdManager` and keeps its API-34 `hostAddresses` guard.

## Build notes

- `:core` is replaced by `com.llamatik:core:2.5.2`; `-Xskip-metadata-version-check` is needed
  because that artifact ships Kotlin 2.4 metadata.
- Ktor 3.3.3 / kotlinx-serialization 1.8.1 / kermit 2.1.0 were chosen over Llamatik's 3.6.1 /
  1.13.0 / 2.2.0 because those require Kotlin 2.3+ metadata.
- Kotlin comes from AGP 9 built-in Kotlin; serialization plugin 2.2.10 is applied explicitly.

- The Kotlin stdlib is forced to 2.2.10 in each module so the core artifact cannot pull a newer
  (Kotlin 2.4) stdlib into a Kotlin 2.2.10 compilation.
