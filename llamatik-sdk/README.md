# llamatik-sdk (Android-only conversion)

Converted from Llamatik `:sdk` (`src/commonMain/kotlin` + `src/androidMain/kotlin`; this module had
no `androidMain` sources). All sources are under `src/main/java/com/llamatik/sdk/...`; package names
are unchanged.

## Code removed or guarded

- None. There were no `expect`/`actual` declarations, `platform.*` imports, or WASM/iOS-only APIs
  in the copied sources. iOS/JVM/WASM-only source sets were not copied.

## Build notes

- Uses `alias(libs.plugins.android.library)` (already declared in EdgeLLM's version catalog).
  Kotlin comes from AGP 9's built-in Kotlin support (KGP 2.2.10); no `kotlin-android` plugin.
- `org.jetbrains.kotlin.plugin.serialization` 2.2.10 is applied explicitly because `@Serializable`
  is used and the catalog has no serialization alias.
- `:core` is **not** a project dependency: `com.llamatik:core:2.5.2` supplies the native libraries.
  That artifact was published with Kotlin 2.4 metadata, so `-Xskip-metadata-version-check` is passed
  to the Kotlin 2.2.10 compiler. `Clock`/`TimeSource` are opted in via `-opt-in=kotlin.time.ExperimentalTime`.
- Versions aligned for Kotlin 2.2: kotlinx-serialization 1.8.1, ktor 3.3.3, kotlinx-io 0.8.0,
  kotlinx-datetime 0.8.0, multiplatform-settings 1.3.0, kermit 2.1.0 (Llamatik's 1.13.0/3.6.1/
  0.9.2/2.2.0 artifacts require Kotlin 2.3–2.4 metadata).
- `ktor-client-android` is declared so `LlamatikHttpClient` has a default engine on Android.
- If running on API 24–25 devices, enable core library desugaring in the consuming app for
  `kotlinx-datetime`; this affects runtime only, not compilation.

- The Kotlin stdlib is forced to 2.2.10 in each module so the core artifact cannot pull a newer
  (Kotlin 2.4) stdlib into a Kotlin 2.2.10 compilation.
