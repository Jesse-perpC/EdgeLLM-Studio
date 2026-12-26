# EdgeLLM Studio

**Version 1.3.0** — an Android on-device AI runtime that combines EdgeLLM's
multi-engine inference stack with the [Llamatik](https://github.com/llamatik/Llamatik)
SDK: llama.cpp, whisper.cpp, stable-diffusion.cpp, vision models, embeddings,
agents, RAG and a local-network model server.

Everything runs on the device. Cloud features (Gemini assist, model downloads,
Stripe checkout, Telegram/SSH bridges) are opt-in and are not part of the
offline path.

## What is new in 1.3.0

- **Device-aware model suggestions.** The app reads this phone's real specs
  (total RAM via `HardwareCapabilityDetector`, core count, Vulkan/NPU
  presence) and shows a "Recommended for this device" card on the Models tab:
  the device tier (4 GB / 6 GB / 8 GB / 12 GB+ class) and the best-fit model
  picks for that hardware — the *largest* model that still leaves headroom
  for the OS and the KV cache, so a 4 GB phone is pointed at MiniCPM5 2B-class
  weights with 3–4B quants flagged "Fits with care", while an 8 GB phone
  gets 4B-class recommendations. Each pick has a one-tap action
  (Download / Use / Open).
- **First-class uncensored-model support.** `ModelSpec.isUncensored`
  (persisted through the JSON import format and the Room schema) marks
  abliterated weights, and the inference engine adapts to that architecture:
  a neutral system prompt replaces the strict default when the user has not
  set one, the strict-factual jail wrap is skipped, an "Uncensored" badge
  shows on the model card, and a new "Uncensored" filter chip narrows the
  library. Standard models keep the default prompt path byte-for-byte, so
  the app still runs any model successfully.
- **Expanded 34-entry catalog, new URLs verified live on 2026-12-26.**
  MiniCPM family completed: MiniCPM5 15B-A2.5B MoE flagship (single-file
  9.1 GB Q4_K_M, December 2026 OpenBMB release, desktop-class) and
  MiniCPM5 2B "heretic" abliterated (the uncensored sibling of the standard
  2B entry). Best small models: SmolLM3 3B (ggml-org) and Liquid LFM2.5
  1.2B Instruct. New uncensored Huihui Qwen3.5 0.8B/2B/4B abliterated line
  (mradermacher GGUF builds). The two pre-existing uncensored entries are now
  flagged with the new `isUncensored` bit.

## What is new in 1.2.0

- **34-entry model catalog with every URL verified live** — Qwen3.5
  (0.8B/2B/4B), Gemma 4 (E2B/E4B), LiquidAI LFM2.5-2.6B, MiniCPM5 (1B/2B),
  Qwen3 0.6B, Qwen2-VL 2B with its vision-projector sidecar, plus two
  abliterated ("uncensored") models and Qwen4 35B-A3B as an import-only
  entry; 1.3.0 adds MiniCPM5 15B-A2.5B (MoE), MiniCPM5 2B heretic,
  SmolLM3 3B, LFM2.5 1.2B and the Huihui Qwen3.5 0.8B/2B/4B abliterated
  line.
- **Fabricated telemetry removed.** The speculative-decoding engine no
  longer simulates speedups with a dice roll; URL-less catalog entries
  (system/import-only) are reported plainly instead of fetching an empty
  URL.
- **Build-flag desync fixed:** `EDGELLM_GPU_VULKAN` / `EDGELLM_GPU_OPENCL`
  / `EDGELLM_NPU_HEXAGON` environment variables now reach CMake, and
  `BuildConfig.GGML_VULKAN_COMPILED` is computed from the same value.
- **llama.cpp submodule bumped to 2026-12-22 main** so the newest model
  architectures (Qwen3.5, Gemma 4, LFM2.5, MiniCPM5, Qwen4-MoE) load.

See [`CHANGELOG.md`](CHANGELOG.md) for the full list, including the seven
broken catalog URLs that were fixed, and the earlier
[1.1.0 notes](#what-is-new-in-110).

## Model catalog

`ModelDownloadManager` seeds the catalog from `initialModels` in
`app/src/main/java/com/perpcorp/edgellm/engine/ModelDownloadManager.kt`.
Every `downloadUrl` there was checked with a live HTTP request (Hugging
Face Xet-stored files: the real byte count is the `x-linked-size` response
header of `/resolve/main/<file>`) — the 1.2.0 set on 2026-12-22 and the
seven new 1.3.0 entries on 2026-12-26. Highlights:

| Class | Entry | Notes |
|:--|:--|:--|
| Sub-1B | Qwen3.5 0.8B, Huihui Qwen3.5 0.8B abliterated, Qwen3 0.6B, MiniCPM5 1B, SmolLM2 360M, Dolphin Llama-3.1-1B | smallest realistic chat models; 0.8B/0.6B run on any modern phone |
| ~1–2B | Llama 3.2 1B, Gemma 3 1B, BitNet b1.58 2B (ternary), Qwen2.5 1.5B, Gemma 2 2B, MiniCPM5 2B, LFM2.5 1.2B + 2.6B | the main mobile class; LFM2.5 tops the Dec-2026 mobile benchmark |
| 3–5B | SmolLM3 3B, Qwen3.5 4B, Gemma 4 E2B/E4B, Phi-2 2.7B, Phi-3 Mini 3.8B | 8GB+ RAM phones or a GPU-offloaded build; 4B is the phone-CPU ceiling |
| MoE / desktop class | MiniCPM5 15B-A2.5B (Dec-2026 OpenBMB flagship, single-file 9.1 GB Q4_K_M) | 16GB+ RAM desktops/laptops or GPU offload; agent-capable on-device |
| Vision | Qwen2-VL 2B + mmproj projector (separate entry) | the vision panel needs **both** files |
| Uncensored | Dolphin 3.0 Llama-3.1-1B abliterated, Huihui Gemma 3n E2B abliterated, Huihui Qwen3.5 0.8B/2B/4B abliterated, MiniCPM5 2B "heretic" abliterated | refusal layer removed; the flagged entries run in the engine's uncensored-adaptive mode; use responsibly |
| Import-only | Qwen4 35B-A3B (MoE, 3-part ~32.9 GB split) | fetch the three parts from `ggml-org/Qwen4-35B-A3B-GGUF`, keep the split names, import the folder; load part 1. 32GB+ RAM / GPU / NPU only |
| System | Gemini Nano via Android AICore | no download; the app probes AICore and reports honestly when it is absent |

The catalog ships GGUF builds for everything. The old MediaPipe/TFLite
`.bin` entries pointed at dead Google storage buckets and are gone; you can
still **import** `.task`/`.tflite`/`.onnx` files through the folder import,
and the MNN-LLM runtime is intentionally **not** linked (the engine says so
outright instead of simulating a run).

## What is new in 1.1.0

- Five Llamatik SDK modules are compiled into the app: `llamatik-sdk`,
  `llamatik-sdk-agent`, `llamatik-network`, `llamatik-server-lib`, `llamatik-host`.
- Native engines ship through the published `com.llamatik:core:2.5.2` AAR
  (llama.cpp, whisper.cpp, stable-diffusion.cpp, multimodal, video upscaling).
- New **Llamatik Engine Lab** destination with ten working panels:
  GGUF chat streaming, Whisper speech-to-text, Stable Diffusion txt2img,
  vision/image analysis, embeddings, text-to-video, on-device TTS, the Agent DSL
  with built-in tools, embedding RAG, and share-device LAN serving.
- Toolchain aligned to Llamatik: Gradle 9.8.2, AGP 9.5.2, Kotlin 2.4.21,
  KSP 2.3.14, `minSdk 26`, `compileSdk`/`targetSdk 37`.
- Release R8 rules keep the Llamatik JNI callbacks and Ktor server intact.

See [`CHANGELOG.md`](CHANGELOG.md) and [`docs/LLAMATIK_MERGE.md`](docs/LLAMATIK_MERGE.md).

## Feature status

| Area | Status |
|:--|:--|
| GGUF inference (EdgeLLM engine) | Implemented; builds `libllama-android.so` from the pinned `llama.cpp` submodule |
| GGUF inference (Llamatik engine) | Implemented; `LlamaBridge` streaming from the bundled AAR |
| Whisper speech-to-text | Implemented; `WhisperBridge` (16 kHz mono WAV in, text out) |
| Stable Diffusion txt2img | Implemented; `StableDiffusionBridge` returns raw RGBA pixels, which the lab renders to a `Bitmap` |
| Text-to-video | Implemented; `StableDiffusionBridge.txt2video` for video-capable models |
| Vision / VLM | Implemented; `MultimodalBridge` with a GGUF + mmproj pair |
| Embeddings | Implemented; `LlamaBridge.initEmbedModel` / `embed` |
| Agent framework | Implemented in the SDK; the lab streams an `Agent` with built-in tools registered. `AgentRuntime` is compiled but the UI does not yet attach a tool executor |
| RAG | Implemented; vector store, MMR retrieval, grounded prompt builder |
| LAN model sharing | Implemented; embedded Ktor `/v1` server with pairing approval |
| MediaPipe / LiteRT `.task` models | Implemented through the MediaPipe Tasks GenAI AAR |
| ONNX Runtime | Implemented; model + tokenizer sidecar required |
| TFLite classifiers | Implemented; needs `vocab.txt` / optional `labels.txt` |
| Gemini Nano (AICore) | Available only when Android 14+ AI Core is present and a probe succeeds |
| Alibaba MNN | Not bundled; manual build required |
| Local shell workspace | App-private shell directory, not a PRoot/chroot distro |
| OpenAI/Ollama-compatible local server | Implemented with bearer-token authentication |

Model weights are **not** bundled. Supply GGUF, ggml Whisper, diffusion and
mmproj files on the device and point the Llamatik panels at them.

## Architecture

```
app/                       EdgeLLM UI, engine router, servers, existing features
llamatik-sdk/              Assistant, chat templates, model catalog, RAG, Agent DSL
llamatik-sdk-agent/        AgentRuntime, permissions, workflows, platform tools
llamatik-network/          HTTP client, DTOs, mDNS discovery, remote routing
llamatik-server-lib/       Ktor /v1 inference API and pairing
llamatik-host/             Embedded LAN server and approval store
llama.cpp/                 Pinned submodule for EdgeLLM's own GGUF JNI engine
```

`com.llamatik:core:2.5.2` supplies the native libraries. EdgeLLM's own
`libllama-android.so` and Llamatik's `libllama_jni.so` are separate shared
objects with separate state, so both GGUF paths can coexist in one APK.

## Build

Requirements:

- JDK 21
- Android SDK platform **37.0** (currently on sdkmanager channel 3), build-tools 37.0.0
- NDK `27.3.13750724`, CMake `3.22.1`
- Gradle 9.8.2 (provided by the wrapper)

```bash
git clone https://github.com/Jesse-perpC/EdgeLLM-Studio.git
cd EdgeLLM-Studio
git submodule update --init --depth 1 -- llama.cpp

# SDK 37 is published on the preview channel.
sdkmanager --channel=3 \
  "platforms;android-37.0" "build-tools;37.0.0" \
  "ndk;27.3.13750724" "cmake;3.22.1"

./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug ktlintCheck
unzip -l app/build/outputs/apk/debug/*.apk | grep libllama-android.so
```

The application ID is `com.aistudio.edgellm.qvmxrp`; the source namespace is
`com.perpcorp.edgellm`. The shipped APK is a single variant (no `cpu`/`vulkan`
product flavors); GGUF uses the ARM NEON backend by default. GPU/NPU backends
are opt-in build flags, not separate APKs:

```bash
EDGELLM_GPU_VULKAN=true ./gradlew assembleRelease   # also flips BuildConfig.GGML_VULKAN_COMPILED
EDGELLM_GPU_OPENCL=true ./gradlew assembleDebug     # needs an OpenCL ICD for the target GPU
EDGELLM_NPU_HEXAGON=true ./gradlew assembleRelease  # needs the licensed Hexagon SDK
```

The same environment value that reaches CMake is the one computed into
`BuildConfig.GGML_VULKAN_COMPILED`, so the Java layer and the linked `.so`
cannot disagree about GPU support. The APK must contain
`libllama-android.so`; otherwise EdgeLLM's own GGUF engine reports an
`UnsatisfiedLinkError`. See [`INSTALL.md`](INSTALL.md) for details.

### Using the Llamatik Engine Lab

Open **Llamatik** from the navigation menu. Each panel accepts an absolute
on-device path to a model:

| Panel | Model file |
|:--|:--|
| LLM Chat / Agent / RAG generation | `.gguf` |
| Whisper STT | ggml Whisper `.bin` + a 16 kHz mono `.wav` |
| Image Gen / Video | stable-diffusion.cpp-compatible `.gguf`/`.safetensors` |
| Vision | VLM `.gguf` + matching `mmproj` `.gguf` |
| Embeddings / RAG indexing | embedding `.gguf` |
| Share Device | already-loaded model, or a path to load first |

The share server binds `0.0.0.0:8090` (EdgeLLM's own OpenAI/Ollama server uses
8080) and requires the user to approve each pairing request.

## Release signing

Release builds are **unsigned by default**. A real upload keystore is required:

```bash
export KEYSTORE_PATH=/secure/path/release-upload-key.jks
export STORE_PASSWORD=...
export KEY_ALIAS=...
export KEY_PASSWORD=...
./gradlew assembleRelease bundleRelease
```

`ALLOW_DEBUG_SIGNED_RELEASE=true` exists only for CI dry runs and must never be
used for a published artifact. The release workflow verifies the APK signer and
refuses debug certificates. See [`docs/PRODUCTION_CHECKLIST.md`](docs/PRODUCTION_CHECKLIST.md).

Versioning: `versionName` comes from `APP_VERSION_NAME`, then the Git tag on tag
builds, then the `1.2.0` default. `versionCode` is
`major * 10000 + minor * 100 + patch` (1.1.0 → 10100), so every semantic release
increases monotonically.

## Security model

- RESTRICTED agent tools and raw shell commands require explicit approval.
- Shell commands have a timeout, process kill, output caps, and a destructive
  command blocklist. The blocklist is defense-in-depth, not a sandbox.
- Cleartext HTTP is denied except loopback (`localhost`, `127.0.0.1`, `::1`).
- The Llamatik LAN server only serves text generation and embeddings; admin
  endpoints are disabled, and every new device must be approved in the UI.
- `allowBackup` is disabled; app data is not included in cloud backup or DTR.
- Release builds enable R8 shrinking and are not debuggable.
- Do not commit keystores, `.env`, or API keys.

Report vulnerabilities per [`SECURITY.md`](SECURITY.md), not in a public issue.

## Known limitations

- The Llamatik Engine Lab is a model-path-driven lab UI, not a full chat-history
  product. Llamatik's upstream Compose UI (history, companion mode, 12-language
  localization) was not ported.
- Agent tool calls stream through the `Agent` DSL, but the lab does not attach a
  tool executor, so built-in tools are registered without being run.
- Text-to-video writes packed RGBA frames (16-byte header + frames) to a `.bin`
  file; it is not an MP4 and needs a player that understands that layout.
- Model weights, video-upscaler models and ControlNet weights are not bundled.
- The LAN server runs inside the app process; long background sessions need a
  foreground service (not yet wired) and may be stopped by the OS.
- On-device MNN-LLM, voice cloning, and some benchmark cards remain partial.
- Model accuracy and throughput depend on the device, quantization and model; no
  universal performance claim is made.
- Automated coverage is focused on unit-level paths. Device/GPU/NPU behavior
  still needs physical-device testing before a production rollout.

## Documentation

- [`INSTALL.md`](INSTALL.md) — native JNI, engine and CI details.
- [`docs/LLAMATIK_MERGE.md`](docs/LLAMATIK_MERGE.md) — what was ported and what was not.
- [`docs/PRODUCTION_CHECKLIST.md`](docs/PRODUCTION_CHECKLIST.md) — release blockers.
- [`CHANGELOG.md`](CHANGELOG.md) — version history.
- [`SECURITY.md`](SECURITY.md) — vulnerability reporting and security properties.

## License

Apache License 2.0. See [`LICENSE`](LICENSE).
