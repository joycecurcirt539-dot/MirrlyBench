# Contributing to MirrlyBench

## Prerequisites
- For Android unit tests (`testDebugUnitTest`): JDK 17 and Android SDK.
- For full native builds (`build_native.ps1`) and PC CLI (`desktop/`): sibling clone of `mirrlyengine` at `../mirrlyengine`, Rust stable toolchain, and Android NDK (`arm64-v8a`).

## Before Opening a PR
1. Run Android unit tests:
   ```bash
   ./gradlew testDebugUnitTest --no-daemon
   ```
2. Verify `desktop/` builds if you modified `desktop/src/main.rs` or `desktop/viewer/bench_viewer.html`.
3. Do not commit `*.apk`, `*.exe`, `*.so`, `keystore.properties`, `*.jks`, or local user paths in test fixtures.

## License
All contributions are licensed under GNU GPLv3 (see `LICENSE`).
