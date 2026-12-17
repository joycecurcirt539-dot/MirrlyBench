<div align="center">

<img src="docs/assets/logo.png" alt="MirrlyBench Logo" width="220" />

# MirrlyBench

**Telegram proxy engine benchmark for Android (`arm64-v8a`) and PC (`Windows`, `Linux`, `macOS`): throughput, `p50`/`p95`/`p99` latency, OS CPU and RSS, thermal and battery sensors, network drop resilience, A/B duels, and `Config Lab`**

<br/>

**[ Русский ](README.md)** &nbsp;|&nbsp; **[ English ](README_EN.md)**

<br/>

[![CI](https://github.com/joycecurcirt539-dot/MirrlyBench/actions/workflows/ci.yml/badge.svg)](https://github.com/joycecurcirt539-dot/MirrlyBench/actions/workflows/ci.yml)
[![Release](https://img.shields.io/badge/Release-v1.0.0-1E293B?logo=github&logoColor=00E676)](https://github.com/joycecurcirt539-dot/MirrlyBench/releases)
[![Downloads](https://img.shields.io/github/downloads/joycecurcirt539-dot/MirrlyBench/total?color=1E293B&logo=github&logoColor=0088CC)](https://github.com/joycecurcirt539-dot/MirrlyBench/releases)
[![Stars](https://img.shields.io/github/stars/joycecurcirt539-dot/MirrlyBench?color=1E293B&logo=github&logoColor=F5A623)](https://github.com/joycecurcirt539-dot/MirrlyBench/stargazers)
<br/>
[![Android](https://img.shields.io/badge/Android-8.0%2B_(API_26%2B)-1E293B?logo=android&logoColor=3DDC84)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin_%26_Compose-Jetpack_UI-1E293B?logo=kotlin&logoColor=7F52FF)](app/src/main/java/com/mirrly/bench)
[![Rust](https://img.shields.io/badge/Rust-JNI_%26_CLI-1E293B?logo=rust&logoColor=DEA584)](desktop/Cargo.toml)
[![Telegram](https://img.shields.io/badge/Telegram-@WhyOKyHb-1E293B?logo=telegram&logoColor=26A5E4)](https://t.me/WhyOKyHb)
[![Engine](https://img.shields.io/badge/Core-mirrlyengine-1E293B?logo=rust&logoColor=DEA584)](https://github.com/joycecurcirt539-dot/mirrlyengine)
[![License](https://img.shields.io/badge/GPLv3-1E293B)](LICENSE)

*Utility for local benchmarking and side-by-side comparison of proxy libraries and binaries in the same environment. Spawns each target engine in an isolated child OS process, captures OS CPU time and peak RSS, tracks packet delivery errors, and tests individual config flags.*

---

<h3>Support Development</h3>

MirrlyBench is free and open-source. You can support ongoing development via bank card, SBP, Mir Pay, or Yandex Pay:

<br/>

[![CloudTips](https://img.shields.io/badge/CloudTips-SBP_%C2%B7_Mir_Pay-1E293B?style=for-the-badge&labelColor=0F172A&logo=contactlesspayment&logoColor=00E676)](https://pay.cloudtips.ru/p/e8c24aee)
&nbsp;
[![Yandex Tips](https://img.shields.io/badge/Yandex_Tips-SBP_%C2%B7_Yandex_Pay-1E293B?style=for-the-badge&labelColor=0F172A&logo=lightning&logoColor=FFCC00)](https://tips.yandex.ru/guest/payment/3754149)
&nbsp;
[![DaLink](https://img.shields.io/badge/DaLink-Cards_%C2%B7_Wallets-1E293B?style=for-the-badge&labelColor=0F172A&logo=githubsponsors&logoColor=26A5E4)](https://dalink.to/cartneyzix)

---

</div>

## Table of Contents

1. [Why MirrlyBench Exists](#1-why-mirrlybench-exists)
2. [Measured Metrics and Real Limitations](#2-measured-metrics-and-real-limitations)
3. [Architecture (Android + PC CLI)](#3-architecture-android--pc-cli)
4. [Mobile App (Android)](#4-mobile-app-android)
5. [PC CLI (`desktop/`, `mirrlybench`, and HTML Reports)](#5-pc-cli-desktop-mirrlybench-and-html-reports)
6. [Building from Source](#6-building-from-source)
7. [Security, Privacy, and License](#7-security-privacy-and-license)
8. [Ecosystem and Links](#8-ecosystem-and-links)

---

## 1. Why MirrlyBench Exists

When modifying a proxy core (socket buffers, TLS split logic, connection pooling, or AutoPilot rules), subjective impressions are often wrong. Furthermore, comparing two builds of the same native library (`libmirrlyengine.so` / `mirrlyengine.dll`) or different proxy binaries (`mirrlyengine`, `tg-ws-proxy`, `mtg`, `telemt`) inside a single process causes global-state and port collisions.

**MirrlyBench addresses three practical tasks:**
1. **Process isolation**: runs each engine sequentially in a fresh child OS process, cleans up state between runs, and measures real OS CPU time (`GetProcessTimes` on Windows, `getrusage` / `/proc/<pid>/stat` on Linux and Android) and peak RSS.
2. **Fair comparison (1 to 5 engines and OFAT Config Lab)**: benchmarks up to 5 binaries or proxies under identical workloads, or tests individual `mirrlyengine` flags One-Factor-At-a-Time (OFAT).
3. **Pre-release regression checks**: measures packet delivery, sleep/offline wakeup behavior, HTTP 429 and link-drop recovery, and thermal/power scaling under sustained load.

---

## 2. Measured Metrics and Real Limitations

### Measured Metrics
* **Throughput & latency**: peak and sustained `throughput_mbps`, `chat_rps`, `p50`/`p95`/`p99`/`p99.9`/max latency (`ms`), error counts, and recovery TTR (`recovery_ttr_ms`).
* **OS resources**: `os_cpu_user_ms`, `os_cpu_kernel_ms`, `cpu_ms_per_mb`, `cpu_ms_per_1k_rpc`, `peak_rss_mb`, `rss_delta_mb`, context switches, and wakeups.
* **Thermal & power (when hardware sensors are exposed)**: SoC, modem, PMIC, and battery temperatures, CPU frequency, `charge_counter`, and discharge current. `energy_survival` also computes modeled energy estimates (`3.85 V` Li-Ion envelope) across `BatteryQoS` `0`/`1`/`2`.

### Real Limitations
* **Minimum run duration is `60` seconds**: shorter presets (5–15s) were removed because they do not capture warm pool stabilization or thermal drift.
* **Synthetic suites and the RU carrier simulator (`ru_carriers`) do not replace live cellular networks**: profiles (`ru_mts`, `ru_megafon`, `ru_yota`, `ru_beeline`, `ru_t2`, `ru_metro_edge`) model RTT, bufferbloat, CGNAT idle timeouts, 16 KB throttling, and SNI RST locally or over a Wi-Fi relay; real regional DPI behavior must be verified using `socks5-live`, `mtproto-live`, `live-socks5`, or `live-mtproto`.
* **Battery and temperature sensors vary by device and root status**: without root, some `/sys/class/thermal` or `charge_counter` nodes may be absent or coarse. **Do not keep the phone plugged into USB charging during thermal/battery benchmarks**, as charging current distorts both drain and temperature.
* **Android `arm64-v8a` and `targetSdk 28`**: the Android APK targets `arm64-v8a` and intentionally sets `targetSdk 28` so imported `.so` and ELF binaries in app storage can be opened via `dlopen()` / `execve()` on Android 10–14 without root.
* **`Attach` mode (`attach:<host:port>`)**: without root on Android, `/proc/<pid>/stat` of another app's process is restricted, so external CPU/RSS metrics may be unavailable.

---

## 3. Architecture (Android + PC CLI)

Both platforms share the `mirrlyengine::bench` crate module (`feature = "bench-cli"`) from [mirrlyengine](https://github.com/joycecurcirt539-dot/mirrlyengine) and emit the same JSON schema (`schema_version = 3`):

```mermaid
flowchart TD
    subgraph AndroidApp ["Android App (com.mirrly.bench)"]
        UI["Jetpack Compose UI\nBenchScreen • EnginesScreen • ReportScreen • HistoryScreen"]
        Store["EngineStore & APK/App Extractor\n(.so / ELF / APK / attach)"]
        Advice["BenchAdviceEngine (23 rules) + NativeCharts"]
        JNI["rust/ (libmirrlybench_jni.so)\nELF/C-FFI Inspector + APK Extractor"]
        Runner["BenchmarkRunner + BenchForegroundService"]
        UI --> Store
        UI --> Runner
        Runner --> JNI
        Runner --> Advice
    end

    subgraph DesktopAndCli ["Shared CLI Runner (desktop/ -> mirrlybench / libmirrlybench_cli.so)"]
        CLI["desktop/src/main.rs\nCLI flags • --compare • --viewer • --serve"]
        Viewer["desktop/viewer/bench_viewer.html\nStandalone HTML Report Viewer"]
        CLI --> Viewer
    end

    subgraph EngineBench ["Benchmark Core (mirrlyengine::bench, feature = bench-cli)"]
        Scenarios["Suites: energy_survival • ru_carriers • quick • ab_compare • gauntlet • full"]
        Harness["Isolated Child PIDs\nmirrly-so • tg-ws-proxy • mtg • telemt • cmd • attach"]
        Metrics["OS CPU / RSS • LatencyRecorder • Thermal/Power"]
    end

    Runner -->|"execve libmirrlybench_cli.so"| CLI
    CLI --> Scenarios
    CLI --> Harness
    Scenarios --> Metrics
    Harness --> Metrics
```

---

## 4. Mobile App (Android)

Android app (`com.mirrly.bench`, `Android 8.0+` / `minSdk 26`, `arm64-v8a`) built with Jetpack Compose (`Light` and `AMOLED #000000` themes, `RU` and `EN` languages):
* **Bench (`BenchScreen`)**: Single run, Compare (2–5 engines), and OFAT `Config Lab` (1–6 factors); 4 scenarios (`Telegram Auto`, `Telegram Live`, `Offline Speed`, `Mirrly Core`); duration presets `1m`..`60m` (`60s` min).
* **Engines (`EnginesScreen`)**: built-in canonical `libmirrlyengine.so`, `.so`/ELF import, APK/installed-app extraction filtered to proxy/tunnel engines, duplicate/origin audit (`LineageAuditResult`), C-FFI/settings inspection via `libmirrlybench_jni.so`, and `attach` targets.
* **Report & History (`ReportScreen`, `HistoryScreen`)**: winner/loser card, KPI tables, time-series and 6-axis radar charts, `WeakSpotDiagnostic`, 23-rule `BenchAdviceEngine`, local history, and JSON export.

---

## 5. PC CLI (`desktop/`, `mirrlybench`, and HTML Reports)

[desktop/](desktop) builds both the desktop CLI (`mirrlybench.exe` / `mirrlybench`) and Android's `libmirrlybench_cli.so`. Supported `--engine` formats: `mirrly-so:<path>`, `tg-ws-proxy:<path>`, `mtg:<path>`, `telemt:<path>`, `cmd:"<template>"`, `attach:<host:port>[@pid|@proc:<name>]`.

```bash
mirrlybench --help
mirrlybench --mode ru_carriers --carrier all --duration 60 --out report.json --viewer report.html
mirrlybench --carrier-relay ru_mts --upstream cloudflare.com:443
mirrlybench --bin-a baseline.dll --bin-b candidate.dll --mode energy_survival --out-a a.json --out-b b.json --viewer compare.html
mirrlybench --compare a.json b.json --serve 8099
```

---

## 6. Building from Source

Requires a sibling clone of [`mirrlyengine`](https://github.com/joycecurcirt539-dot/mirrlyengine) at `../mirrlyengine`.

```powershell
# 1. Build PC CLI (Windows x64 -> desktop/target/release/mirrlybench.exe)
.\desktop\build_windows.ps1

# 2. Build Android arm64-v8a native libraries (jni + cli + engine)
.\build_native.ps1

# 3. Run Android unit tests and build APK
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

---

## 7. Security, Privacy, and License

* `BenchSanitizer` strips host user paths before saving or exporting JSON reports.
* All history and imported binaries stay local on the device; no external telemetry is sent.
* Licensed under GNU General Public License v3.0 ([LICENSE](LICENSE)).

---

## 8. Ecosystem and Links

* **[mirrlyengine](https://github.com/joycecurcirt539-dot/mirrlyengine)**: cross-platform Rust proxy core used by `MirrlyBench`.
* **[Mirrly TG Proxy](https://github.com/joycecurcirt539-dot/Mirrly-TG-Proxy)**: Android local proxy client (`MTProto` / `SOCKS5`).
* **[MirrlyGram](https://github.com/joycecurcirt539-dot/MirrlyGram)**: Android Telegram client with embedded `libmirrlyengine.so`.
* **Telegram**: [@WhyOKyHb](https://t.me/WhyOKyHb)
