# EdgeLLM Studio

**Version 1.1.0** — an Android on-device AI runtime that combines EdgeLLM's
multi-engine inference stack with the [Llamatik](https://github.com/llamatik/Llamatik)
SDK: llama.cpp, whisper.cpp, stable-diffusion.cpp, vision models, embeddings,
agents, RAG and a local-network model server.

Everything runs on the device. Cloud features (Gemini assist, model downloads,
Stripe checkout, Telegram/SSH bridges) are opt-in and are not part of the
offline path.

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
product flavors); GGUF uses the ARM NEON backend by default. Vulkan is an opt-in
CMake flag (`EDGELLM_GPU_VULKAN`), not a separate APK. The APK must contain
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
builds, then the `1.1.0` default. `versionCode` is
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
