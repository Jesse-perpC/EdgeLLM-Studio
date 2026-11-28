# Llamatik merge status

This branch adds Llamatik's SDK layer to EdgeLLM-Studio while keeping EdgeLLM's
app, namespace, navigation and existing inference engines intact.

## What is included

- Android-only ports of five Llamatik modules, with `com.llamatik.*` packages
  preserved:
  - `:llamatik-sdk` — `Assistant`, chat/prompt rendering, model catalog,
    download orchestration interfaces, RAG vector store, Agent DSL
  - `:llamatik-sdk-agent` — `AgentRuntime`, permissions, companion profiles,
    audit log, workflow engine, 9 built-in platform tools
  - `:llamatik-network` — HTTP client, DTOs, mDNS discovery, remote routing
  - `:llamatik-server-lib` — Ktor `/v1` inference API and pairing
  - `:llamatik-host` — embedded LAN server and pairing approvals
- Native inference via the published `com.llamatik:core:2.5.2` AAR, which bundles
  the llama.cpp / whisper.cpp / stable-diffusion.cpp JNI libraries. Using the
  published artifact avoids two conflicting `llama.cpp` pins in one APK.
- A new **Llamatik** destination in EdgeLLM's UI (`LlamatikStudioScreen`) with
  working panels for:
  - GGUF chat streaming (`LlamaBridge`)
  - Whisper speech-to-text (`WhisperBridge`)
  - Stable Diffusion txt2img (`StableDiffusionBridge`)
  - Vision/image analysis (`MultimodalBridge`)
  - Embeddings (`LlamaBridge.initEmbedModel` / `embed`)
  - Text-to-video (`StableDiffusionBridge.txt2video`)
  - Device text-to-speech (`TextToSpeech`)
  - Agent streaming with built-in tools (`Agent` DSL)
  - Embedding-based RAG over user-provided documents
  - Share-device LAN server with pairing approval

## Toolchain changes required

Llamatik's published artifacts are built with Kotlin 2.4 metadata and require
minSdk 26 / compileSdk 37, so the whole project was aligned:

- Gradle 9.8.2, AGP 9.5.2, Kotlin 2.4.21, KSP 2.3.14
- `minSdk = 26`, `targetSdk = 37`, `compileSdk { release(37) { minorApiLevel = 0 } }`
- CI installs `platforms;android-37.0` from sdkmanager channel 3
- Gradle heap 3 GB / metaspace 2 GB (Kotlin 2.4 compilation OOMed at 512 MB)
- Maven Central access prefers `repo1.maven.org` because shared runner IPs get
  HTTP 429 from `repo.maven.apache.org`

## What is intentionally not ported

- Llamatik's `:shared` Compose UI module (273 Kotlin files: chat history,
  companion mode, settings, news/WebView, localization in 12 languages) and
  `:composeApp` entry points. EdgeLLM's own Compose UI remains.
- Building the three native submodules from source. The published `core` AAR
  provides the same bridges without adding a second `llama.cpp` checkout.
- Model weights. They are not in Llamatik's repository; supply your own GGUF,
  ggml Whisper, diffusion and mmproj files via the on-screen path fields.
- Video upscaling models (Llamatik has the API but no bundled model), ControlNet
  UI, and MTP/speculative-decoding UI.
- Firebase diagnostics, Play review prompts and the Hugo documentation site.

## Verification

`.github/workflows/build-apk.yml` runs `assembleDebug lintDebug ktlintCheck
testDebugUnitTest` and verifies that `libllama-android.so` is packaged. The
feature branch must be green before merging to `main`.
