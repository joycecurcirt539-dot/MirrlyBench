# Changelog

## v1.0.0

First public release of `MirrlyBench` combining the Android Compose app and the PC CLI runner (`desktop/`).

### Android (`com.mirrly.bench`, `arm64-v8a`)
- 4-tab Jetpack Compose UI (`BenchScreen`, `EnginesScreen`, `ReportScreen`, `HistoryScreen`) with `Light` and `AMOLED #000000` themes and `RU`/`EN` localization.
- 3 launch modes (Single, 2–5 Engine Comparison, 1–6 Factor OFAT Config Lab) and 4 scenarios (`Telegram Auto`, `Telegram Live`, `Offline Speed`, `Mirrly Core`).
- ELF/C-FFI/APK inspector (`rust/libmirrlybench_jni.so`), `LineageAuditResult`, `BenchSanitizer`, 23-rule `BenchAdviceEngine`, and `NativeCharts`/`MultiNativeCharts`.
- `23` unit tests (`BenchmarkJsonParserTest`, `BenchAdviceEngineTest`).

### PC CLI (`desktop/` -> `mirrlybench`)
- Standalone Rust CLI (`desktop/src/main.rs`) and embedded offline HTML report viewer (`desktop/viewer/bench_viewer.html`).
- Isolated child-process benchmarking for `mirrly-so`, `tg-ws-proxy`, `mtg`, `telemt`, `cmd`, and `attach`.
- Supports `energy_survival`, `ru_carriers`, `ru_carriers_live`, `--carrier-relay`, `ab_compare`, `energy_soak`, `gauntlet`, `offline_battery`, `quick`, `full`, `--compare`, and `--serve`.
