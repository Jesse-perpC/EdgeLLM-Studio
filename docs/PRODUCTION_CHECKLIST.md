# Production Readiness Checklist

This checklist tracks the hardening work required before shipping a release
build of EdgeLLM-Studio. An item is only checked when it is verified in the
repository, not merely planned.

## Build & CI

- [x] Kotlin compile gate (`compileDebugKotlin`) passes.
- [x] CMake is wired through `externalNativeBuild` and builds
  `libllama-android.so` from the `llama.cpp` submodule.
- [x] CI verifies the debug APK and release AAB contain `libllama-android.so`
  for `arm64-v8a` and `x86_64`.
- [x] R8 minification and resource shrinking enabled for release.
- [x] `versionName` from `APP_VERSION_NAME` / Git tag; `versionCode` derived as
  `major * 10000 + minor * 100 + patch`.
- [x] CI verifies debug/release builds, lint, ktlint, and unit tests.
- [x] Five Llamatik SDK modules compile and are packaged in the APK.
- [x] R8 keep rules protect Llamatik JNI callbacks and the embedded Ktor server.
- [ ] Release APK built with R8 and smoke-tested on a physical device (the tag
  job requires the signing secrets to be configured).
- [x] Release job builds both an APK and an AAB (`bundleRelease`).
- [x] Release job rejects APKs signed with the Android debug certificate.
- [x] CI rejects committed signing material and common hardcoded-secret patterns.
- [ ] Signed release APK/AAB produced by CI (requires signing secrets).
- [ ] Full `assembleDebug` / `assembleRelease` verified on a glibc/x86_64
  toolchain (the local sandbox is aarch64 and cannot run the x86_64 NDK).

## Secrets & Configuration

- [x] No hardcoded Supabase URL / anon key.
- [x] No hardcoded Stripe publishable key.
- [x] No hardcoded user id / email / billing allocation.
- [x] Signing material (`*.jks`, `*.keystore`, …) ignored and removed from VCS.
- [x] `BuildConfig` kept by ProGuard where reflection/serialization needs it.
- [ ] Remote config keys provisioned through build secrets for release.

## Network

- [x] Cleartext HTTP denied app-wide except loopback.
- [x] Model downloads restricted to HTTPS.
- [x] Ollama CORS disabled by default.
- [x] Model catalog placeholder checksums removed (blank = unverified).
- [x] Llamatik LAN server binds port 8090, disables admin endpoints, and
  requires per-device pairing approval.

## Agent & Shell Security

- [x] `RESTRICTED` tools are default-deny and require explicit approval.
- [x] Approval dialog shows tool name, description, and arguments.
- [x] Raw shell commands require explicit approval before execution.
- [x] Shell executor enforces a timeout and terminates hung processes.
- [x] Shell executor drains stdout/stderr concurrently (no pipe deadlock).
- [x] Destructive command patterns blocked by the sandbox.
- [ ] Per-tool argument validation / allow-listing reviewed.
- [ ] Network egress policy for agent tools documented and tested.

## Data Integrity

- [x] No simulated downloads or fake progress; model capability cards are
  labelled as catalog estimates rather than on-device measurements.
- [x] Token rate measured from real emission timing.
- [x] Device metrics read from `/proc/stat`, thermal sysfs, and BatteryManager.
- [ ] End-to-end checksum verification for all downloadable models.
- [x] `allowBackup=false` and backup/DTR extraction rules exclude app data.

## Testing

- [x] Unit/instrumentation scaffolding for the inference flow.
- [x] Coverage for the approval gate (approve / deny paths).
- [x] Coverage for the shell timeout, blocklist, and output paths.
- [ ] Physical-device coverage for GGUF, ONNX, MediaPipe, Vulkan, and AICore.
- [ ] Physical-device smoke test for the Llamatik panels (chat, Whisper, SD,
  VLM, embeddings, video, agent, RAG, LAN share).
