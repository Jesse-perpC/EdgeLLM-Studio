<div align="center">

```
   ███████╗██████╗  ██████╗ ███████╗██╗     ██╗     ███╗   ███╗
   ██╔════╝██╔══██╗██╔════╝ ██╔════╝██║     ██║     ████╗ ████║
   █████╗  ██║  ██║██║  ███╗█████╗  ██║     ██║     ██╔████╔██║
   ██╔══╝  ██║  ██║██║   ██║██╔══╝  ██║     ██║     ██║╚██╔╝██║
   ███████╗██████╔╝╚██████╔╝███████╗███████╗███████╗██║ ╚═╝ ██║
   ╚══════╝╚═════╝  ╚═════╝ ╚══════╝╚══════╝╚══════╝╚═╝     ╚═╝
             S  T  U  D  I  O  //  O N - D E V I C E  A I
```

### **EDGE LLM STUDIO — ANDROID ON-DEVICE AI RUNTIME**
*Universal GGUF • Whisper STT • Stable Diffusion • Vision VLMs • Embeddings • Agents • RAG • OpenAI-Compatible LAN Server • 34-Model Verified Catalog • 100% Air-Gappable*

<br>

[![Version 1.3.0](https://img.shields.io/badge/Version-1.3.0-10B981?style=for-the-badge&logo=android&logoColor=white)](CHANGELOG.md)
[![Platform](https://img.shields.io/badge/Platform-Android_8.0%2B_API_26--37-A855F7?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Engines](https://img.shields.io/badge/Engines-GGUF%7CWhisper%7CSD%7CVLM%7CEmbeddings-06B6D4?style=for-the-badge&logo=khronosgroup&logoColor=white)](https://github.com/llamatik/Llamatik)
[![Catalog](https://img.shields.io/badge/Model_Catalog-34_Entries_URL--Verified-7C3AED?style=for-the-badge&logo=huggingface&logoColor=white)](https://huggingface.co)
[![Privacy](https://img.shields.io/badge/Network-100%25_Air--Gappable_Zero--Telemetry-EF4444?style=for-the-badge&logo=shield&logoColor=white)](SECURITY.md)
[![License](https://img.shields.io/badge/License-Apache_2.0-F59E0B?style=for-the-badge&logo=apache&logoColor=white)](LICENSE)

[![CI](https://img.shields.io/github/actions/workflow/Jesse-perpC/EdgeLLM-Studio/build-apk.yml?label=GitHub_CI)](https://github.com/Jesse-perpC/EdgeLLM-Studio/actions)
[![Stars](https://img.shields.io/github/stars/Jesse-perpC/EdgeLLM-Studio?style=flat-square&labelColor=1E293B&color=FACC15)](https://github.com/Jesse-perpC/EdgeLLM-Studio)
[![Forks](https://img.shields.io/github/forks/Jesse-perpC/EdgeLLM-Studio?style=flat-square&labelColor=1E293B&color=38BDF8)](https://github.com/Jesse-perpC/EdgeLLM-Studio)

<br>

```
================================= BUILD TELEMETRY =================================
[VERSION: 1.3.0 / code 10300]   [SILICON: ARM NEON DEFAULT, VULKAN/OPENCL/HEXAGON]
[ENGINES: GGUF + WHISPER + SD + VISION + EMBEDDINGS + AGENTS + RAG]
[CATALOG: 34 ENTRIES, URL-VERIFIED LIVE 2027-01-01]   [NETWORK: AIR-GAPPED]
====================================================================================
```

</div>

---

## ⚡ Quick Facts

| | |
|:--|:--|
| **What** | Android on-device AI runtime: [Llamatik](https://github.com/llamatik/Llamatik) SDK (llama.cpp, whisper.cpp, stable-diffusion.cpp, vision, embeddings, agents, RAG, LAN model server) plus EdgeLLM's own GGUF JNI engine |
| **Where it runs** | 100% on the device. Cloud features (Gemini assist, model downloads, Stripe checkout, Telegram/SSH bridges) are opt-in and never on the offline path |
| **Models** | 34-entry catalog, every download URL verified live (Hugging Face `x-linked-size` byte counts) — sub-0.6B to 15B-MoE, plus uncensored ("abliterated") line and a vision model with projector |
| **Server** | OpenAI/Ollama-compatible HTTP server on the device (port 8080) + Llamatik LAN share on 8090, bearer-token protected |
| **Honesty** | No simulated results: a missing runtime reports *unavailable*, timing comes from real emission, and capability cards are labelled estimates, not measurements |

---

## 🚀 What is New in 1.3.0

- 🧠 **Device-aware model suggestions.** The app reads this phone's real specs
  (total RAM via `HardwareCapabilityDetector`, core count, Vulkan/NPU presence)
  and shows a "Recommended for this device" card on the Models tab: the device
  tier (4 GB / 6 GB / 8 GB / 12 GB+ class) and the best-fit model picks for
  that hardware — the *largest* model that still leaves headroom for the OS
  and the KV cache, so a 4 GB phone is pointed at MiniCPM5 2B-class weights
  with 3–4B quants flagged "Fits with care", while an 8 GB phone gets
  4B-class recommendations. Each pick has a one-tap action
  (Download / Use / Open).
- 🔓 **First-class uncensored-model support.** `ModelSpec.isUncensored`
  (persisted through the JSON import format and the Room schema) marks
  abliterated weights, and the inference engine adapts to that architecture:
  a neutral system prompt replaces the strict default when the user has not
  set one, the strict-factual jail wrap is skipped, an "Uncensored" badge
  shows on the model card, and a new "Uncensored" filter chip narrows the
  library. Standard models keep the default prompt path byte-for-byte, so
  the app still runs any model successfully.
- 📦 **Expanded 34-entry catalog, new URLs verified live on 2026-12-26.**
  MiniCPM family completed: MiniCPM5 15B-A2.5B MoE flagship (single-file
  9.1 GB Q4_K_M, December 2026 OpenBMB release, desktop-class) and
  MiniCPM5 2B "heretic" abliterated (the uncensored sibling of the standard
  2B entry). Best small models: SmolLM3 3B (ggml-org) and Liquid LFM2.5
  1.2B Instruct. New uncensored Huihui Qwen3.5 0.8B/2B/4B abliterated line
  (mradermacher GGUF builds). The two pre-existing uncensored entries are
  now flagged with the new `isUncensored` bit.

<details>
<summary><b>📜 What is new in 1.2.0 (and 1.1.0) — expand</b></summary>

### 1.2.0

- **34-entry model catalog with every URL verified live** — Qwen3.5
  (0.8B/2B/4B), Gemma 4 (E2B/E4B), LiquidAI LFM2.5-2.6B, MiniCPM5
  (1B/2B), Qwen3 0.6B, Qwen2-VL 2B with its vision-projector sidecar, plus
  two abliterated ("uncensored") models and Qwen4 35B-A3B as an
  import-only entry.
- **Fabricated telemetry removed.** The speculative-decoding engine no
  longer simulates speedups with a dice roll; URL-less catalog entries
  (system/import-only) are reported plainly instead of fetching an empty
  URL.
- **Build-flag desync fixed:** `EDGELLM_GPU_VULKAN` / `EDGELLM_GPU_OPENCL`
  / `EDGELLM_NPU_HEXAGON` environment variables now reach CMake, and
  `BuildConfig.GGML_VULKAN_COMPILED` is computed from the same value.
- **llama.cpp submodule bumped to 2026-12-22 main** so the newest model
  architectures (Qwen3.5, Gemma 4, LFM2.5, MiniCPM5, Qwen4-MoE) load.

### 1.1.0

- Five Llamatik SDK modules compiled into the app: `llamatik-sdk`,
  `llamatik-sdk-agent`, `llamatik-network`, `llamatik-server-lib`,
  `llamatik-host`.
- Native engines ship through the published `com.llamatik:core:2.5.2` AAR
  (llama.cpp, whisper.cpp, stable-diffusion.cpp, multimodal, video
  upscaling).
- New **Llamatik Engine Lab** with ten working panels: GGUF chat
  streaming, Whisper STT, Stable Diffusion txt2img, vision/image
  analysis, embeddings, text-to-video, on-device TTS, the Agent DSL with
  built-in tools, embedding RAG, and share-device LAN serving.
- Toolchain aligned to Llamatik: Gradle 9.8.2, AGP 9.5.2, Kotlin 2.4.21,
  KSP 2.3.14, `minSdk 26`, `compileSdk`/`targetSdk 37`.
- Release R8 rules keep the Llamatik JNI callbacks and Ktor server intact.

See [`CHANGELOG.md`](CHANGELOG.md) for the full list.
</details>

---

## 📦 Model Catalog (34 entries, URL-verified)

`ModelDownloadManager` seeds the catalog from `initialModels` in
`app/src/main/java/com/perpcorp/edgellm/engine/ModelDownloadManager.kt`.
Every `downloadUrl` was checked with a live HTTP request (Hugging Face
Xet-stored files: the real byte count is the `x-linked-size` response
header of `/resolve/main/<file>`) — the 1.2.0 set on 2026-12-22 and the
seven new 1.3.0 entries on 2026-12-26.

| Class | Entry | Notes |
|:--|:--|:--|
| 🟢 Sub-1B | Qwen3.5 0.8B, Huihui Qwen3.5 0.8B abliterated, Qwen3 0.6B, MiniCPM5 1B, SmolLM2 360M, Dolphin Llama-3.1-1B | smallest realistic chat models; 0.8B/0.6B run on any modern phone |
| 🔵 1–2B | Llama 3.2 1B, Gemma 3 1B, BitNet b1.58 2B (ternary), Qwen2.5 1.5B, Gemma 2 2B, MiniCPM5 2B, LFM2.5 1.2B + 2.6B | the main mobile class; LFM2.5 tops the Dec-2026 mobile benchmark |
| 🟣 3–5B | SmolLM3 3B, Qwen3.5 4B, Gemma 4 E2B/E4B, Phi-2 2.7B, Phi-3 Mini 3.8B | 8GB+ RAM phones or a GPU-offloaded build; 4B is the phone-CPU ceiling |
| 🟠 MoE / desktop | MiniCPM5 15B-A2.5B (Dec-2026 OpenBMB flagship, single-file 9.1 GB Q4_K_M) | 16GB+ RAM desktops/laptops or GPU offload; agent-capable on-device |
| 👁️ Vision | Qwen2-VL 2B + mmproj projector (separate entry) | the vision panel needs **both** files |
| 🔓 Uncensored | Dolphin 3.0 Llama-3.1-1B abliterated, Huihui Gemma 3n E2B abliterated, Huihui Qwen3.5 0.8B/2B/4B abliterated, MiniCPM5 2B "heretic" abliterated | refusal layer removed; flagged entries run in the engine's uncensored-adaptive mode; use responsibly |
| 📥 Import-only | Qwen4 35B-A3B (MoE, 3-part ~32.9 GB split) | fetch the three parts from `ggml-org/Qwen4-35B-A3B-GGUF`, keep the split names, import the folder; load part 1. 32GB+ RAM / GPU / NPU only |
| 📱 System | Gemini Nano via Android AICore | no download; the app probes AICore and reports honestly when it is absent |

The catalog ships GGUF builds for everything. The old MediaPipe/TFLite
`.bin` entries pointed at dead Google storage buckets and are gone; you
can still **import** `.task`/`.tflite`/`.onnx`/`.mnn` files through the
folder import. The MNN-LLM runtime is intentionally **not** linked — see
below; the engine says so outright instead of simulating a run.

**Device tier → what fits** (what the 1.3.0 recommender shows):

| Phone RAM | Sweet spot | Heads-up |
|:--|:--|:--|
| 4 GB | SmolLM2 360M, Qwen3 0.6B–1B, MiniCPM5 1B, SmolLM3 3B (tight) | 2B+ quants flagged "Fits with care" |
| 6 GB | Qwen3.5 0.8B/2B, LFM2.5 1.2B/2.6B, Gemma 3 1B, Qwen2.5 1.5B | close to the ceiling at 2.6B |
| 8 GB | Qwen3.5 4B, Gemma 4 E4B, Phi-3 Mini 3.8B, Qwen2-VL 2B (+mmproj) | GPU-offloaded build recommended |
| 12 GB+ | Anything up to the MoE flagship; MiniCPM5 15B-A2.5B on 16GB+/GPU | Qwen4 35B-A3B import-only, 32GB+ |

---

## 🔌 The MNN Engine — What It Can Do & How It Fits Here

**MNN** is Alibaba's lightweight on-device inference engine. Its LLM
runtime (**MNN-LLM**) can run language models from `.mnn` weights: a
config-driven `MNN::llm::Llm` C++ API (`createLLM` → `load` → `response`
/ `generate` with a streaming `std::ostream` sink), plus an `LlmContext`
that reports prefill/decode/sample timing, time-to-first-token and token
counts. With GPU delegation (OpenCL/Vulkan) and INT4 quantized `.mnn`
weights it targets the same on-device use cases as the GGUF path.

**What you can do with MNN in EdgeLLM-Studio today:**

| Capability | Status |
|:--|:--:|
| Import `.mnn` model files (folder import / format detection) | 🟢 works |
| Run MNN-LLM inference in-app | 🔴 runtime **not linked** — engine reports `MNN_LLM: Unavailable` honestly, never synthesizes text |
| Catalog coverage | 🟢 the MNN catalog entries were rewired to GGUF builds that run on `libllama-android.so` (the MNN org URL 404'd), so the same models work out of the box |

**Why it's not bundled:** Alibaba publishes no Maven artifact for MNN
(verified 404 on Central/JitPack/Aliyun), release zips ship the CV runtime
by default, and MNN-LLM is a separate `MNN_LLM=ON` C++ build target with
no Kotlin/Java binding — a small JNI layer must be written.

**What MNN-LLM would add if enabled:** a second LLM engine for
INT4-quantized `.mnn` weights (useful where GGUF quants aren't
available), MNN's own OpenCL/Vulkan GPU delegation, and per-stage timing
from `LlmContext` (`prefill_us`, `decode_us`, `ttfa_us`, …) that would
replace any simulated numbers with measured ones.

**Enable it manually** (full recipe in [`scripts/setup-mnn.md`](scripts/setup-mnn.md)):
build MNN for Android with `MNN_LLM=ON`, drop `libMNN.so` into
`app/src/main/jniLibs/<abi>/`, write the JNI binding against the
signatures in `setup-mnn.md`, and replace the `MNN_LLM` branch in
`LocalInferenceEngine.kt`.

---

## 🎨 Llamatik Engine Lab

Five Llamatik SDK modules are compiled into the app and exposed through
the **Llamatik** navigation destination (ten working panels). Each panel
accepts an absolute on-device path to a model:

| Panel | Model file |
|:--|:--|
| 🗨️ LLM Chat / Agent / RAG generation | `.gguf` |
| 🎙️ Whisper STT | ggml Whisper `.bin` + a 16 kHz mono `.wav` |
| 🖼️ Image Gen / Video | stable-diffusion.cpp-compatible `.gguf`/`.safetensors` |
| 👁️ Vision | VLM `.gguf` + matching `mmproj` `.gguf` |
| 🧮 Embeddings / RAG indexing | embedding `.gguf` |
| 📡 Share Device | already-loaded model, or a path to load first |

Feature status:

| Area | Status |
|:--|:--|
| GGUF inference (EdgeLLM engine) | 🟢 builds `libllama-android.so` from the pinned `llama.cpp` submodule |
| GGUF inference (Llamatik engine) | 🟢 `LlamaBridge` streaming from the bundled AAR |
| Whisper speech-to-text | 🟢 `WhisperBridge` (16 kHz mono WAV in, text out) |
| Stable Diffusion txt2img | 🟢 `StableDiffusionBridge` returns raw RGBA pixels, rendered to a `Bitmap` |
| Text-to-video | 🟢 `StableDiffusionBridge.txt2video` (packed RGBA frames, not MP4) |
| Vision / VLM | 🟢 `MultimodalBridge` with a GGUF + mmproj pair |
| Embeddings | 🟢 `LlamaBridge.initEmbedModel` / `embed` |
| Agent framework | 🟡 SDK implemented; the lab does not yet attach a tool executor |
| RAG | 🟢 vector store, MMR retrieval, grounded prompt builder |
| LAN model sharing | 🟢 embedded Ktor `/v1` server on 8090 with pairing approval |
| MediaPipe / LiteRT `.task` | 🟢 through the MediaPipe Tasks GenAI AAR |
| ONNX Runtime | 🟢 model + tokenizer sidecar required |
| TFLite classifiers | 🟢 needs `vocab.txt` / optional `labels.txt` |
| Gemini Nano (AICore) | 🟡 only when Android 14+ AI Core is present and a probe succeeds |
| Alibaba MNN | 🔴 not bundled; manual build — see above |
| OpenAI/Ollama-compatible local server | 🟢 bearer-token authentication, audit log |

Model weights are **not** bundled. Supply GGUF, ggml Whisper, diffusion
and mmproj files on the device and point the Llamatik panels at them.

The share server binds `0.0.0.0:8090` (EdgeLLM's own OpenAI/Ollama
server uses 8080) and requires the user to approve each pairing request.

---

## 🛡️ Honest Responses — No Fabricated Output

The app is built so that *nothing you read on screen is invented by the
app itself*:

- 🔍 **No simulated runs.** A missing runtime (e.g. MNN-LLM, absent
  AICore) returns an explicit *unavailable* result — the engine does not
  fall back to synthesized text. The 1.2.0 release removed the last
  fabricated telemetry (dice-rolled "speedups", empty-URL fetches); the
  engine now also falls back to CPU instead of faking success when a GPU
  context fails, and always emits a terminal chunk on interrupted
  generation.
- 🧠 **Memory without injected fiction.** Semantic recall now computes
  *true* cosine similarity (the old `(dot+1)/2` remap made even
  orthogonal vectors "match" at 0.5, so unrelated prompts recalled
  canned app-architecture blurbs). The synthetic seed memories old
  installs were seeded with are purged on startup, and only explicit
  "what do you remember" queries bypass the 0.35 similarity floor.
- ⏱️ **Real timing.** Token rates come from actual emission timing;
  device metrics are read from `/proc/stat`, thermal sysfs and
  `BatteryManager`. Capability cards are labelled *catalog estimates*,
  not on-device measurements.
- 🧯 **`OutputVerificationEngine`** post-generates: n-gram repetition
  detection (3–5-gram loop breaking), hallucination-keyword pruning for
  small models breaking character, and off-topic boundary enforcement.
- 🎯 **Deterministic defaults.** Greedy decoding (`temperature = 0`,
  `top_k = 1`) is available per-engine for reproducible, minimal-drift
  answers; the default system prompt is direct, factual, on-point.
- 📐 **Constrained decoding.** `GrammarConstraintEngine` filters
  candidate logits so structured outputs (JSON, SQL, Python) conform to
  the chosen schema.
- 🔓 **Uncensored line, clearly flagged.** Abliterated models run in an
  adaptive mode with a neutral prompt and a visible "Uncensored" badge —
  expect less reliable factuality and use responsibly.

**The one thing no app can guarantee:** LLMs — on-device or not — can
still hallucinate. Keep the temperature low for factual questions, use
the RAG panel to ground answers in your own documents, and verify
important facts against a primary source.

---

## 🏗️ Architecture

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
`libllama-android.so` and Llamatik's `libllama_jni.so` are separate
shared objects with separate state, so both GGUF paths coexist in one
APK.

---

## 📦 Building

Requirements: JDK 21 · Android SDK platform **37.0** (sdkmanager channel
3) + build-tools 37.0.0 · NDK `27.3.13750724` · CMake `3.22.1` ·
Gradle 9.8.2 (wrapper-provided).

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

The application ID is `com.aistudio.edgellm.qvmxrp`; the source namespace
is `com.perpcorp.edgellm`. The shipped APK is a single variant (no
`cpu`/`vulkan` product flavors); GGUF uses the ARM NEON backend by
default. GPU/NPU backends are opt-in build flags, not separate APKs:

```bash
EDGELLM_GPU_VULKAN=true ./gradlew assembleRelease   # also flips BuildConfig.GGML_VULKAN_COMPILED
EDGELLM_GPU_OPENCL=true ./gradlew assembleDebug     # needs an OpenCL ICD for the target GPU
EDGELLM_NPU_HEXAGON=true ./gradlew assembleRelease   # needs the licensed Hexagon SDK
```

> ⚙️ **AGP 9 note:** in AGP 9.5.2 the CMake flags above are no longer
> accepted on the module-level `externalNativeBuild { cmake { } }` block
> (it now exposes only `path`/`version`); the build script sets them
> **per build type** and AGP merges them into each variant's native
> build. The same environment value that reaches CMake is the one
> computed into `BuildConfig.GGML_VULKAN_COMPILED`, so the Java layer
> and the linked `.so` cannot disagree about GPU support.

The APK must contain `libllama-android.so`; otherwise EdgeLLM's own GGUF
engine reports an `UnsatisfiedLinkError`. See
[`INSTALL.md`](INSTALL.md) for details.

---

## 🔏 Release Signing

Release builds are **unsigned by default**. A real upload keystore is
required:

```bash
export KEYSTORE_PATH=/secure/path/release-upload-key.jks
export STORE_PASSWORD=...
export KEY_ALIAS=...
export KEY_PASSWORD=...
./gradlew assembleRelease bundleRelease
```

`ALLOW_DEBUG_SIGNED_RELEASE=true` exists only for CI dry runs and must
never be used for a published artifact. The release workflow verifies
the APK signer and refuses debug certificates.

Versioning: `versionName` comes from `APP_VERSION_NAME`, then the Git
tag on tag builds, then the `1.3.0` default. `versionCode` is
`major * 10000 + minor * 100 + patch` (1.3.0 → 10300), so every
semantic release increases monotonically.

See [`docs/PRODUCTION_CHECKLIST.md`](docs/PRODUCTION_CHECKLIST.md).

---

## 🔐 Security Model

- 🚫 RESTRICTED agent tools and raw shell commands require explicit
  approval (dialog shows tool name, description, arguments).
- ⏱️ Shell commands: timeout, process kill, output caps, destructive
  command blocklist. The blocklist is defense-in-depth, not a sandbox.
- 🌐 Cleartext HTTP denied except loopback (`localhost`, `127.0.0.1`,
  `::1`); model downloads are HTTPS-only.
- 📡 Llamatik LAN server serves text generation and embeddings only;
  admin endpoints disabled; every new device must be approved in the UI.
- 💾 `allowBackup` disabled; app data is excluded from cloud backup and
  DTR.
- ✂️ Release builds: R8 shrinking enabled, not debuggable.
- 🗝️ No committed keystores, `.env`, or API keys.

Report vulnerabilities per [`SECURITY.md`](SECURITY.md), not in a public
issue.

---

## ⚠️ Known Limitations

- The Llamatik Engine Lab is a model-path-driven lab UI, not a
  full chat-history product. Llamatik's upstream Compose UI (history,
  companion mode, 12-language localization) was not ported.
- Agent tool calls stream through the `Agent` DSL, but the lab does not
  attach a tool executor, so built-in tools are registered without being
  run.
- Text-to-video writes packed RGBA frames (16-byte header + frames) to a
  `.bin` file; it is not an MP4.
- Model weights, video-upscaler models and ControlNet weights are not
  bundled.
- The LAN server runs inside the app process; long background sessions
  need a foreground service (not yet wired) and may be stopped by the OS.
- On-device MNN-LLM, voice cloning, and some benchmark cards remain
  partial.
- Model accuracy and throughput depend on the device, quantization and
  model; no universal performance claim is made.
- Automated coverage is unit-level; device/GPU/NPU behavior still needs
  physical-device testing before a production rollout.

---

## 📚 Documentation

- [`INSTALL.md`](INSTALL.md) — native JNI, engine and CI details.
- [`docs/MODEL_VERIFICATION.md`](docs/MODEL_VERIFICATION.md) — catalog
  URL audit and on-CPU engine smoke test: which models were checked,
  how, and what they produced.
- [`docs/LLAMATIK_MERGE.md`](docs/LLAMATIK_MERGE.md) — what was ported and what was not.
- [`docs/PRODUCTION_CHECKLIST.md`](docs/PRODUCTION_CHECKLIST.md) — release blockers.
- [`scripts/setup-mnn.md`](scripts/setup-mnn.md) — enabling the MNN-LLM runtime.
- [`CHANGELOG.md`](CHANGELOG.md) — version history.
- [`SECURITY.md`](SECURITY.md) — vulnerability reporting and security properties.

---

<div align="center">

**EdgeLLM Studio** · Apache License 2.0 · [![LICENSE](https://img.shields.io/badge/License-Apache_2.0-F59E0B?style=for-the-badge&logo=apache&logoColor=white)](LICENSE)

*Every byte of inference on this device. Nothing leaves it unless you say so.*

</div>
