# Changelog

All notable changes to EdgeLLM Studio are documented here. Versions follow
`MAJOR.MINOR.PATCH`; `versionCode = major * 10000 + minor * 100 + patch`.

## [1.3.0] — 2026-12-26

### Added

- **Device-aware model suggestions** (`ModelSuggestionEngine`, new).
  The Models tab now shows a "Recommended for this device" card computed
  live from the phone's measured specs (`DeviceHardwareInfo` total RAM,
  core count, Vulkan/NPU presence):
  - Device tier label: 4 GB / 6 GB / 8 GB / 12 GB+ class.
  - Tier rules: a model is *Recommended* when its required RAM ≤ 55% of
    total RAM (OS + KV-cache headroom), *Fits with care* up to 80%, and
    *Too heavy* above that; system-provisioned models (AICore) are
    flagged "no download needed".
  - Ranking: within a tier the largest capable model comes first
    (downloaded models break size ties), so a 4 GB phone gets its best
    realistic fit — e.g. MiniCPM5 2B-class weights — instead of a toy.
  - Each suggestion row has a one-tap action: Get (download), Use
    (activate) or Open (chat).
  - Suggested models are re-ranked automatically when downloads complete,
    via `MainViewModel.deviceModelSuggestions`
    (`combine(models, hardwareInfo)`).
- **First-class uncensored-model support.**
  - `ModelSpec.isUncensored` flag, persisted through the JSON import
    format and the Room schema (`LocalModelEntity.isUncensored`,
    database version 6 → 7; destructive-migration fallback, so no data
    is lost — the table is re-seeded).
  - Engine adapts to the uncensored architecture: for flagged models the
    app uses a neutral system prompt (unless the user set their own) and
    skips the strict-factual jail wrap; standard models keep the exact
    default prompt path, so any model still runs.
  - UI: "🔓 Uncensored" badge on model cards + a new "Uncensored (n)"
    filter chip in the Models tab.
  - Flagged entries: Dolphin 3.0 Llama-3.1-1B abliterated, Huihui
    Gemma 3n E2B abliterated, Huihui Qwen3.5 0.8B/2B/4B abliterated
    (new), MiniCPM5 2B "heretic" abliterated (new).
- **Catalog expanded 27 → 34 entries; the seven new URLs verified live
  on 2026-12-26** (byte sizes from HF `x-linked-size` headers):
  - `smollm3-3b-gguf` — ggml-org SmolLM3-3B-GGUF, 1.92 GB Q4_K_M.
  - `lfm25-12b-instruct-gguf` — LiquidAI LFM2.5-1.2B-Instruct, 731 MB Q4_K_M.
  - `minicpm5-15b-a25b-gguf` — OpenBMB MiniCPM5-15B-A2.5B MoE flagship
    (Dec 2026), single-file 9.12 GB Q4_K_M; desktop-class, 16 GB+ RAM.
  - `huihui-qwen35-08b/2b/4b-uncensored-gguf` — mradermacher Huihui
    Qwen3.5 abliterated line: 528 MB / 1.27 GB / 2.71 GB Q4_K_M.
  - `minicpm5-2b-heretic-uncensored-gguf` — Abiray MiniCPM5-2B heretic
    abliterated, 1.56 GB Q4_K_M.

### Changed

- `LocalInferenceEngine.generateStreamingResponse` now derives
  `effectiveParams`/`uncensoredMode` once up front and threads them
  through the prefix-cache key, the AICore system-instruction call and
  the llama.cpp call, so every backend honors the uncensored adaptation
  consistently.
- `app/build.gradle.kts` default `semanticVersion` 1.2.0 → 1.3.0
  (tagged CI builds still inherit the git tag).

### Verified

- All 7 new catalog URLs: live HTTP 206 + `x-linked-size` byte counts.
- `ModelSuggestionEngine` covered by pure-JVM unit tests
  (`ModelSuggestionEngineTest`): tier classification at 4/6/8/12 GB,
  recommended/care/heavy boundaries, AICore no-download case, and
  best-fit-first ranking with downloaded-breaks-ties.
- Full AGP build/lint runs on CI (Codemagic) as in 1.2.0.

## [1.2.0] — 2026-12-22

### Added

- **Model catalog (27 entries), every download URL verified live on
  2026-12-22.** New generations:
  - Qwen3.5 small series: 0.8B / 2B / 4B (`unsloth/Qwen3.5-*-GGUF`, Q4_K_M).
  - Google Gemma 4 mobile pair: E2B and E4B
    (`bartowski/google_gemma-4-{E2B,E4B}-it-GGUF`, Q4_K_M).
  - LiquidAI LFM2.5-2.6B — top of the December 2026 Artificial Analysis
    mobile-device benchmark.
  - OpenBMB MiniCPM5 1B / 2B (Q4_K_M).
  - Qwen3 0.6B and Qwen2-VL 2B (+ its vision-projector mmproj sidecar, so
    the vision panel has a working pair).
- **Uncensored models:** Dolphin 3.0 Llama-3.1-1B abliterated and Huihui
  Gemma 3n E2B abliterated. Descriptions state plainly what an abliterated
  model is; they are research/creative tools, not a content filter.
- **Qwen4 35B-A3B (MoE) as an import-only entry.** The only open-weight
  Qwen4 model (December 2026, Apache 2.0, ~3B active of 35B). Its Q4_K_M
  GGUF is a 3-part, ~32.9 GB split that the single-URL downloader cannot
  fetch, so the entry ships with no download URL: the description points at
  `ggml-org/Qwen4-35B-A3B-GGUF` and the folder-import path. The download
  button for URL-less entries now reports "import-only / system model"
  instead of fetching an empty URL.

### Fixed

- **Seven broken catalog URLs.** `HuggingFaceTB/SmolLM-360M` (gated →
  401) now ships the ungated `SmolLM2-360M` Q8_0; `google/gemma-3-1b`
  (gated) now points at the `ggml-org` mirror; the 1.58-bit BitNet entry
  now points at a real IQ2_BN ternary 2B 4T file; the dead
  `storage.googleapis.com` TFLite/MediaPipe `.bin` entries (403/404
  buckets) were replaced with the GGUF builds of the same models, which
  run on the real llama.cpp engine; `model.onnx`/`Llama-3.2-1B`/
  `TinyLlama`/`Qwen2.5-0.5B` file sizes corrected to the verified byte
  counts.
- **Fabricated speculative-decoding telemetry removed.**
  `SpeculativeDecodingEngine` no longer rolls dice
  (`kotlin.random.Random`) to invent acceptance rates and 2.2–3.85x
  speedup multipliers. It now returns honestly zeroed metrics with a 1.0
  multiplier, and the offline-fallback path in `LocalInferenceEngine`
  stopped invoking it with a simulated KV-cache savings profile. No
  feature in this build reports numbers it did not measure.
- **MNN catalog entries rewired.** `qwen25-15b-mnn` and `qwen2-vl-mnn`
  pointed at a non-existent `Alibaba-MNN` org (404) and a runtime that is
  not linked into this build. They are now plain GGUF entries with live
  URLs that actually run on `libllama-android.so`. The MNN-LLM runtime
  remains explicitly unlinked and the engine reports that honestly.
- **Gradle↔CMake↔BuildConfig desync.** `GGML_VULKAN_COMPILED` was
  hardcoded `false` in Gradle while `CMakeLists.txt` exposes
  `EDGELLM_GPU_OPENCL` / `EDGELLM_GPU_VULKAN` / `EDGELLM_NPU_HEXAGON`
  options that Gradle never forwarded. All three are now forwarded from
  environment variables, and `GGML_VULKAN_COMPILED` is computed from the
  same value that reaches CMake — a Vulkan-offloaded `.so` can no longer
  claim CPU-only (or vice versa) in Java. Usage:
  `EDGELLM_GPU_VULKAN=true ./gradlew assembleRelease`.
- **llama.cpp pin bumped** from 2025-08 `8df332de` to 2026-12-22 main
  `e251ff1` so the new catalog architectures (Qwen3.5, Gemma 4, LFM2.5,
  MiniCPM5, Qwen4-MoE) actually load. `llama-android.cpp` was re-checked
  against the new public headers (host compile + smoke test, see
  "Host-Side Verification Without a Device" in INSTALL.md);
  `scripts/setup-llama-cpp.sh` pins the same
  commit and prints the pin date.
- **JNI bridge migrated to the ext-batch API.** At the new pin the old
  `llama_batch` / `llama_decode` pair is deprecated, so the prefill and
  decode loops in `llama-android.cpp` now use `llama_batch_ext_init` +
  `llama_process(LLAMA_PROCESS_TYPE_DECODE)`, the same shape upstream's
  `examples/simple` uses. The host compile is warning-free at `-Wall`
  and the host smoke test (load Qwen3.5 0.8B GGUF, apply the model's
  chat template, prefill, sample, decode) prints `SMOKE-TEST OK` with
  real generated text.

### Changed

- Default `versionName` is now `1.2.0` (tag builds still inherit the Git
  tag name).

## [1.1.0] — 2026-11-29

### Added

- Llamatik SDK integration: `llamatik-sdk`, `llamatik-sdk-agent`,
  `llamatik-network`, `llamatik-server-lib` and `llamatik-host` modules.
- Native Llamatik engines through `com.llamatik:core:2.5.2` (llama.cpp,
  whisper.cpp, stable-diffusion.cpp, multimodal, video upscaling).
- **Llamatik Engine Lab** destination with panels for GGUF chat, Whisper STT,
  Stable Diffusion txt2img, vision/VLM, embeddings, text-to-video, on-device
  TTS, Agent DSL, embedding RAG, and share-device LAN serving.
- LAN server pairing approval and revocation UI on port 8090.
- `CHANGELOG.md` and `docs/LLAMATIK_MERGE.md`.

### Changed

- Toolchain: Gradle 9.8.2, AGP 9.5.2, Kotlin 2.4.21, KSP 2.3.14.
- `minSdk 26`, `compileSdk`/`targetSdk 37` (SDK platform 37.0, channel 3).
- Semantic versioning: `versionName` from the Git tag (or `1.1.0`), with a
  deterministic `versionCode`.
- CI prefers `repo1.maven.org` to avoid HTTP 429 from shared runner IPs, and
  points Robolectric at the same host.
- Larger Gradle heap/metaspace for Kotlin 2.4 compilation.

### Fixed

- Release R8 rules now keep `com.llamatik.**` so JNI callbacks and the Ktor
  server survive minification.
- Llamatik is reachable from the navigation menu.
- Share server no longer collides with EdgeLLM's own API server on 8080.
- The Image Gen panel now converts stable-diffusion.cpp's raw RGBA output to a
  `Bitmap` instead of trying to decode it as PNG.
- Model loading errors are reported on the UI thread rather than from a
  background coroutine.

## [1.0.99]

- Previous public release. Debug-signed; build a signed release from current
  `main` before distributing.
