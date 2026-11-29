# Changelog

All notable changes to EdgeLLM Studio are documented here. Versions follow
`MAJOR.MINOR.PATCH`; `versionCode = major * 10000 + minor * 100 + patch`.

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
