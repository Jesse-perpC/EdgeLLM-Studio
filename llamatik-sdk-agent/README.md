# llamatik-sdk-agent (Android-only conversion)

Converted from Llamatik `:sdk-agent`. Both `src/commonMain/kotlin` and `src/androidMain/kotlin` were
merged into `src/main/java`; packages remain `com.llamatik.sdk.agent.*`.

## Code removed or guarded

- `src/main/java/com/llamatik/sdk/agent/memory/AgentMemory.kt`: removed the two
  `internal expect fun generateId()` / `currentTimeMs()` declarations. A single-source-set Android
  module cannot use `expect`/`actual`.
- `src/main/java/com/llamatik/sdk/agent/memory/Platform.kt` (from `androidMain`): removed the
  `actual` modifier from both functions; they are now plain internal functions in the same package,
  so `AgentMemory` resolves them normally.
- Not copied: `iosMain`, `jvmMain`, and `wasmJsMain` `Platform.kt` / action / capability providers
  (iOS/DNS/Desktop/WASM-only APIs such as `java.awt.Desktop`, `platform.Foundation`, `jsDateNow`).

## Build notes

- Namespace is `com.llamatik.sdk.agent` — `com.llamatik.sdk-agent` would be an invalid JVM package.
- Depends on `project(":llamatik-sdk")` (never `project(":sdk")`), plus `androidx.core.ktx` for
  `NotificationCompat`, serialization, coroutines, datetime, settings and kermit.
- Kotlin support is AGP 9 built-in; serialization plugin 2.2.10 is applied explicitly.
- `-Xskip-metadata-version-check` and `-opt-in=kotlin.time.ExperimentalTime` keep Kotlin 2.2.10
  compatible with the published core artifact (Kotlin 2.4 metadata) and pre-2.3 `Clock` APIs.

- The Kotlin stdlib is forced to 2.2.10 in each module so the core artifact cannot pull a newer
  (Kotlin 2.4) stdlib into a Kotlin 2.2.10 compilation.
