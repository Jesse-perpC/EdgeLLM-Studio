# EdgeLLM Studio — Installation & Native Engine Guide

EdgeLLM Studio is an on-device private LLM and ML runtime for Android featuring a real **llama.cpp** native JNI bridge, the **Llamatik** engine SDK (llama.cpp / whisper.cpp / stable-diffusion.cpp), multi-engine routing (GGUF / MediaPipe / ONNX / TFLite / AICore), and an embedded OpenAI-compatible HTTP daemon.

---

## Architecture Overview

```
                  ┌──► Air-Gapped Mode ON (or no network)
                  │    └─► ROUTE TO: Local GGUF/MediaPipe/ONNX/TFLite/AICore engine
                  │        (strict prompt jail + temp 0.0 + unified sanitizer)
[ User Prompt ] ──┤
                  │
                  └──► Cloud Assist enabled + online
                       └─► ROUTE TO: Gemini Cloud API (optional helper only)
```

1. **Local Engines (default, offline-first)**:
   - GGUF, MediaPipe/LiteRT, ONNX and TFLite run real on-device weights. If no usable model file is present the app reports the failure explicitly; it does not substitute canned knowledge-base answers.
   - The **Llamatik Engine Lab** adds a second GGUF path plus Whisper STT, Stable Diffusion image/video generation, VLM image analysis, embeddings, agents, RAG and LAN model sharing, all through `com.llamatik:core`.
   - `temperature = 0.0` greedy decoding + GBNF grammar (GGUF) or ChatML prompt jail (others) + unified post-decoder sanitizer prevent drift and hallucinations.
2. **Cloud Assist (opt-in)**:
   - Handles overflow queries only when the user enables it and the device is online.
   - Temperature 0.0–0.2 for deterministic precision.

---

## Native llama.android JNI Files

- **`app/src/main/cpp/logging.h`**: Android NDK logger macros (`LOGI`, `LOGW`, `LOGE`, `LOGD`).
- **`app/src/main/cpp/llama-android.cpp`**: Real JNI bridge — `nativeInit`, `nativeCompletion` (token-by-token `llama_decode` loop with GBNF grammar sampling), `nativeSetSampling` / `nativeSetGrammar` / `nativeSetCancelled`, `nativeGetChatTemplate`, `nativeGetStats`, `nativeListBackends`, `nativeRelease`. Symbols follow the `com.perpcorp.edgellm` package.
- **`app/src/main/cpp/CMakeLists.txt`**: Builds `libllama-android.so` against the pinned `llama.cpp` submodule. **Hard build error if the submodule is missing** — there is no stub fallback. CPU (ARM NEON) is always enabled; Vulkan / OpenCL / Hexagon are opt-in CMake flags (see below).
- **`app/src/main/java/com/perpcorp/edgellm/engine/LlamaContext.kt`**: Kotlin wrapper owning the native `llama_context`, with measured per-completion stats and streaming via `completionStream`.
- **`app/src/main/java/com/perpcorp/edgellm/engine/OnnxLlmEngine.kt`**: Real ONNX Runtime decoder. Needs the `.onnx` file plus its `tokenizer.json` sidecar.
- **`app/src/main/java/com/perpcorp/edgellm/engine/TfliteClassifierEngine.kt`**: Real TFLite BERT classifier (needs `vocab.txt`, optional `labels.txt`).

## Llamatik Engine Modules

The Llamatik SDK is compiled into the app as five Android library modules:

- `:llamatik-sdk` — `Assistant`, chat templates, model catalog, RAG vector store, Agent DSL
- `:llamatik-sdk-agent` — `AgentRuntime`, permissions, workflows, platform tools
- `:llamatik-network` — HTTP client, DTOs, mDNS discovery, remote routing
- `:llamatik-server-lib` — Ktor `/v1` inference API and pairing
- `:llamatik-host` — embedded LAN server and approval store

Native code comes from the published `com.llamatik:core:2.5.2` AAR. Its
`libllama_jni.so` contains the llama.cpp, whisper.cpp and stable-diffusion.cpp
JNI entry points (image, video, multimodal, upscaling). The AAR also ships
`libllama.so`, `libggml*.so`, `libwhisper.so`, `libparakeet.so` and `libomp.so`.
EdgeLLM's own `libllama-android.so` is separate and statically links its own
`llama.cpp` checkout, so the two engines do not share state.

Release builds keep `com.llamatik.**` (see `app/proguard-rules.pro`) because the
JNI layer looks up callbacks such as `GenStream` by literal name and the Ktor
server loads classes reflectively.

---

## Compute Backends

The shipped APK is a **single variant**. There are no Gradle product flavors.

| Backend | How it is enabled | When it is used |
|---|---|---|
| **ARM NEON (CPU)** | Always on (default) | Every ARM64 / x86_64 device. GGUF decodes on CPU. |
| **NNAPI** | Automatic where the device provides delegates | ONNX / TFLite / MediaPipe paths when the OEM exposes NNAPI. |
| **Vulkan (ggml)** | Opt-in: `EDGELLM_GPU_VULKAN=true ./gradlew assembleRelease` (Gradle forwards it to CMake and sets `BuildConfig.GGML_VULKAN_COMPILED` from the same value) | Requires Vulkan SDK (`glslc`) + SPIRV-Headers on the *build host*. Falls back to CPU at runtime if the device has no usable Vulkan driver. |
| **OpenCL** | Opt-in: `EDGELLM_GPU_OPENCL=true` | Requires an OpenCL ICD for the target GPU (not in the NDK). |
| **Hexagon HTP** | Opt-in: `EDGELLM_NPU_HEXAGON=true` | Requires a licensed Hexagon SDK — **not shipped**. |

**Not shipped by default (and why):**
- **Hexagon HTP** — licensed Hexagon SDK + signing certificate.
- **MNN-LLM** — no Maven artifact; see `scripts/setup-mnn.md` for a manual path.
- **AICore / Gemini Nano** — wired via the Google Generative AI client. Works only on Android 14+ devices that have the AI Core system service and a downloaded model (Pixel 8+, some flagships); otherwise reports `Unavailable`.

Package ID of the single shipped APK: `com.aistudio.edgellm.qvmxrp`.

---

## Building the Project

### Local Development (Android Studio / Gradle)

```bash
# 1. Clone the repository
git clone https://github.com/Jesse-perpC/EdgeLLM-Studio.git
cd EdgeLLM-Studio

# 2. Setup llama.cpp native submodule (REQUIRED for the GGUF build)
# The submodule is pinned to a specific commit; the setup script fetches just
# that commit, so prefer it over a bare submodule update:
./scripts/setup-llama-cpp.sh
# (equivalent manual: git submodule update --init -- llama.cpp)

# 3. Install the SDK 37 preview platform + toolchain
sdkmanager --channel=3 \
  "platforms;android-37.0" "build-tools;37.0.0" \
  "ndk;27.3.13750724" "cmake;3.22.1"

# 4. Build Debug APK (single variant — ARM NEON by default)
./gradlew assembleDebug

# 5. Build Release APK (requires a real keystore, or CI opt-in)
#    KEYSTORE_PATH / STORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD
#    or ALLOW_DEBUG_SIGNED_RELEASE=true for CI-only debug-signed artifacts
./gradlew assembleRelease

# 6. Unit tests + static analysis
./gradlew testDebugUnitTest lintDebug ktlintCheck

# 7. Confirm both GGUF JNI bridges are packaged
unzip -l app/build/outputs/apk/debug/*.apk | grep -E 'libllama(-android|_jni)\.so'
```

Requirements: JDK 21, Android SDK platform **37.0** (sdkmanager channel 3),
build-tools 37.0.0, NDK `27.3.13750724`, CMake `3.22.1`. Gradle 9.8.2 is
provided by the wrapper; AGP 9.5.2 and Kotlin 2.4.21 are pinned in
`gradle/libs.versions.toml`.

Optional — the Vulkan ggml backend is an opt-in build flag:
`EDGELLM_GPU_VULKAN=true ./gradlew assembleRelease` (Gradle forwards the value
to CMake and computes `BuildConfig.GGML_VULKAN_COMPILED` from the same
boolean). It needs the Vulkan SDK + SPIRV-Headers on the build
host. The default APK runs GGUF on ARM NEON and never claims GPU offload it
cannot deliver.

A missing `llama.cpp` submodule is now a hard build error: `externalNativeBuild`
is always configured, so a build can never silently ship without the GGUF JNI
bridge.

### GitHub Actions (Automated CI/CD)

`.github/workflows/build-apk.yml` runs on every push/PR to `main` and on tags `v*`:

**Verify job** (all pushes/PRs):
- Ubuntu 24.04, JDK 21, Android SDK platform 37.0 (channel 3), build-tools 37.0.0, NDK 27.3.13750724, CMake 3.22.1
- Recursive submodule checkout
- `./gradlew assembleDebug lintDebug ktlintCheck testDebugUnitTest`
- `./gradlew assembleRelease` with `ALLOW_DEBUG_SIGNED_RELEASE=true` (R8 dry run)
- Rejects committed signing material and common hardcoded-secret patterns
- Verifies the debug APK contains `libllama-android.so` and `libllama_jni.so` for `arm64-v8a` and `x86_64`
- Uploads the debug APK and lint reports as artifacts

**Release job** (tags `v*` only):
- Requires repository secrets: `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`
- If those secrets are incomplete, the job skips with a warning instead of failing the tag build
- Builds signed `assembleRelease` and `bundleRelease` artifacts
- Derives `versionName` from the tag (e.g. `v1.1.0` → `1.1.0`) and `versionCode`
  as `major * 10000 + minor * 100 + patch`
- Verifies with `apksigner`, rejects debug certificates, checks the AAB native libraries, and publishes a GitHub Release with APK + AAB + SHA256SUMS

There is no dual-flavor matrix in CI. One APK variant is produced per build.

## Host-Side Verification Without a Device

`llama-android.cpp` can be compiled and exercised on a Linux/macOS build host, so
the JNI bridge and the pinned llama.cpp commit stay honest even when no phone is
plugged in.

```bash
# 1. Build llama.cpp as shared libraries (same pin as the submodule)
cmake -S llama.cpp -B /tmp/llama-build -G Ninja \
  -DCMAKE_BUILD_TYPE=Release -DLLAMA_BUILD_SHARED=ON \
  -DLLAMA_BUILD_TESTS=OFF -DLLAMA_BUILD_EXAMPLES=OFF \
  -DLLAMA_BUILD_SERVER=OFF -DLLAMA_BUILD_COMMON=OFF -DLLAMA_BUILD_APP=OFF
cmake --build /tmp/llama-build -j$(nproc)

# 2. Compile the bridge object against a host <android/log.h> stub
mkdir -p /tmp/host-stub/android
cat > /tmp/host-stub/android/log.h <<'EOF'
#pragma once
#include <cstdio>
#include <cstdarg>
#define ANDROID_LOG_VERBOSE 2
#define ANDROID_LOG_DEBUG 3
#define ANDROID_LOG_INFO 4
#define ANDROID_LOG_WARN 5
#define ANDROID_LOG_ERROR 6
#define ANDROID_LOG_FATAL 7
#define ANDROID_LOG_SILENT 8
#define ANDROID_LOG_ID __android_log_id
inline int __android_log_print(int prio, const char *tag, const char *fmt, ...) {
    va_list ap; va_start(ap, fmt);
    const int n = vfprintf(stderr, fmt, ap);
    va_end(ap);
    return n;
}
EOF

JNI=$(dirname $(find /usr/lib/jvm -name jni.h 2>/dev/null | head -1))/..
g++ -std=c++17 -fPIC -O1 -c app/src/main/cpp/llama-android.cpp \
  -o /tmp/llama-android.o \
  -I /tmp/host-stub -I llama.cpp/include -I llama.cpp/ggml/include \
  -I "$JNI/include" -I "$JNI/include/linux"

# 3. Link the bridge into a host .so (10 Java_com_perpcorp_* exports expected)
g++ -shared /tmp/llama-android.o -o /tmp/libllama-android-host.so \
  /tmp/llama-build/bin/libllama.so /tmp/llama-build/bin/libggml.so \
  /tmp/llama-build/bin/libggml-base.so -Wl,-rpath,/tmp/llama-build/bin
nm -D /tmp/libllama-android-host.so | grep -c 'Java_com_perpcorp'
```

A separate smoke binary (load GGUF → apply the model's chat template →
prefill with the ext-batch API → run a sampler chain → decode N tokens) is
the same code path `nativeCompletion` uses; run it against a small real
model and expect `SMOKE-TEST OK` plus generated text.
