<div align="center">

<img src="docs/assets/logo.png" alt="MirrlyBench Logo" width="220" />

# MirrlyBench

**Инструмент замера и сравнения прокси-движков Telegram для Android и ПК (`Windows`, `Linux`, `macOS`): пропускная способность, задержки `p50`/`p95`/`p99`, загрузка CPU и памяти, датчики нагрева и батареи, устойчивость при смене/обрыве сети, A/B-дуэли и `Config Lab`**

<br/>

**[ Русский ](README.md)** &nbsp;|&nbsp; **[ English ](README_EN.md)**

<br/>

[![CI](https://github.com/joycecurcirt539-dot/MirrlyBench/actions/workflows/ci.yml/badge.svg)](https://github.com/joycecurcirt539-dot/MirrlyBench/actions/workflows/ci.yml)
[![Release](https://img.shields.io/badge/Релиз-v1.0.0-1E293B?logo=github&logoColor=00E676)](https://github.com/joycecurcirt539-dot/MirrlyBench/releases)
[![Downloads](https://img.shields.io/github/downloads/joycecurcirt539-dot/MirrlyBench/total?color=1E293B&logo=github&logoColor=0088CC)](https://github.com/joycecurcirt539-dot/MirrlyBench/releases)
[![Stars](https://img.shields.io/github/stars/joycecurcirt539-dot/MirrlyBench?color=1E293B&logo=github&logoColor=F5A623)](https://github.com/joycecurcirt539-dot/MirrlyBench/stargazers)
<br/>
[![Android](https://img.shields.io/badge/Android-8.0%2B_(API_26%2B)-1E293B?logo=android&logoColor=3DDC84)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin_%26_Compose-Jetpack_UI-1E293B?logo=kotlin&logoColor=7F52FF)](app/src/main/java/com/mirrly/bench)
[![Rust](https://img.shields.io/badge/Rust-JNI_%26_CLI-1E293B?logo=rust&logoColor=DEA584)](desktop/Cargo.toml)
[![Desktop](https://img.shields.io/badge/Desktop-Windows_%7C_Linux_%7C_macOS-1E293B?logo=windows&logoColor=0078D6)](desktop/src/main.rs)
<br/>
[![ABI](https://img.shields.io/badge/Android_ABI-arm64--v8a-1E293B?logo=cplusplus&logoColor=00599C)](#4-мобильная-версия-android)
[![Language](https://img.shields.io/badge/Язык-RU_%7C_EN-1E293B?logo=translate&logoColor=26A5E4)](#4-мобильная-версия-android)
[![Telegram](https://img.shields.io/badge/Telegram-@WhyOKyHb-1E293B?logo=telegram&logoColor=26A5E4)](https://t.me/WhyOKyHb)
[![Engine](https://img.shields.io/badge/Ядро-mirrlyengine-1E293B?logo=rust&logoColor=DEA584)](https://github.com/joycecurcirt539-dot/mirrlyengine)
[![License](https://img.shields.io/badge/GPLv3-1E293B)](LICENSE)

*Утилита для локальной проверки и честного сравнения прокси-библиотек и бинарников в одном и том же окружении. Запускает каждый тестируемый движок в отдельном процессе ОС, снимает системное время CPU и пиковую память, фиксирует ошибки доставки и позволяет проверять влияние отдельных флагов конфигурации.*

---

<h3>Поддержать разработку</h3>

MirrlyBench — бесплатный проект с открытым исходным кодом. Поддержать дальнейшее развитие инструментов и прокси-ядра можно банковской картой, через СБП, Mir Pay или Яндекс Пэй:

<br/>

[![CloudTips](https://img.shields.io/badge/CloudTips-СБП_%C2%B7_Mir_Pay-1E293B?style=for-the-badge&labelColor=0F172A&logo=contactlesspayment&logoColor=00E676)](https://pay.cloudtips.ru/p/e8c24aee)
&nbsp;
[![Яндекс Чаевые](https://img.shields.io/badge/Яндекс_Чаевые-СБП_%C2%B7_Яндекс_Пэй-1E293B?style=for-the-badge&labelColor=0F172A&logo=lightning&logoColor=FFCC00)](https://tips.yandex.ru/guest/payment/3754149)
&nbsp;
[![DaLink](https://img.shields.io/badge/DaLink-Карты_%C2%B7_Кошельки-1E293B?style=for-the-badge&labelColor=0F172A&logo=githubsponsors&logoColor=26A5E4)](https://dalink.to/cartneyzix)

---

</div>

## Оглавление

1. [Для чего нужен MirrlyBench](#1-для-чего-нужен-mirrlybench)
2. [Что измеряется и реальные ограничения](#2-что-измеряется-и-реальные-ограничения)
3. [Архитектура (Android + ПК CLI)](#3-архитектура-android--пк-cli)
4. [Мобильная версия (Android)](#4-мобильная-версия-android)
5. [ПК-версия (`desktop/`, `mirrlybench` CLI и HTML-отчёты)](#5-пк-версия-desktop-mirrlybench-cli-и-html-отчёты)
6. [Структура репозитория и сборка из исходников](#6-структура-репозитория-и-сборка-из-исходников)
7. [Безопасность, приватность и лицензия](#7-безопасность-приватность-и-лицензия)
8. [Экосистема и ссылки](#8-экосистема-и-ссылки)

---

## 1. Для чего нужен MirrlyBench

При доработке прокси-движка (смена буферов, логики TLS-сплита, пула соединений или параметров `AutoPilot`) субъективные ощущения «стало быстрее» или «меньше греется» часто ошибочны. Кроме того, при сравнении разных версий одной библиотеки (`libmirrlyengine.so` / `mirrlyengine.dll`) или разных прокси-решений (`mirrlyengine`, `tg-ws-proxy`, `mtg`, `telemt`, сторонние CLI-бинарники) их нельзя загружать в один процесс из-за общих глобальных состояний, кэшей и портов.

**MirrlyBench решает три прикладные задачи:**
1. **Изолированный замер**: запускает каждый тестируемый движок в отдельном дочернем процессе ОС, принудительно чистит окружение между замерами и снимает реальное время CPU (`GetProcessTimes` на Windows / `getrusage` и `/proc/<pid>/stat` на Linux и Android) и пиковый RSS.
2. **Честное сравнение (1 до 5 движков и OFAT Config Lab)**: позволяет последовательно прогнать от 1 до 5 сборок или сторонних прокси на одном сценарии, либо сравнить влияние отдельных флагов настроек по одному фактору за прогон (OFAT — One-Factor-At-a-Time) для `mirrlyengine`.
3. **Поиск регрессий до релиза**: проверяет доставку пакетов, поведение при «спящем» экране и оффлайне, реакции на обрывы и HTTP 429, а также температурный/энергетический профиль под нагрузкой.

---

## 2. Что измеряется и реальные ограничения

### Какие метрики снимаются
* **Скорость и задержки**: `throughput_mbps` (пиковая и установившаяся), запросы в секунду (`chat_rps`), квантили задержки `p50`, `p95`, `p99`, `p99.9` и максимум (`ms`), счётчик ошибок и время восстановления после сбоя (`recovery_ttr_ms`).
* **Ресурсы ОС**: пользовательское и ядерное время CPU (`os_cpu_user_ms`, `os_cpu_kernel_ms`, `cpu_ms_per_mb`, `cpu_ms_per_1k_rpc`), пиковая память (`peak_rss_mb`, прирост `rss_delta_mb`), переключения контекста и количество пробуждений (`wakeups`).
* **Питание и нагрев (при наличии датчиков)**: температура SoC, модема, PMIC и батареи (начало / конец / дельта), частота CPU, `charge_counter` и ток разряда. В синтетическом профиле `energy_survival` дополнительно считается расчётная оценка энергопотребления (модель с константами для 3.85 V Li-Ion) и масштабирование нагрузки на уровнях `BatteryQoS` `0`/`1`/`2`.
* **Итоговая оценка и диагностика**: индекс относительно эталона (0–1000+), процент доставки пакетов и разбор узких мест (`WeakSpotDiagnostic`, 23 правила подсказок в Android-клиенте).

### Реальные ограничения (важно учитывать при чтении цифр)
* **Минимальная длительность прогона — `60` секунд**: короткие замеры по 5–15 секунд убраны, так как не отражают прогрев пулов, стабилизацию CPU и тепловой режим.
* **Стендовые сценарии и симулятор операторов (`ru_carriers`) не заменяют реальную сотовую сеть**: профили `ru_mts`, `ru_megafon`, `ru_yota`, `ru_beeline`, `ru_t2`, `ru_metro_edge` воспроизводят типовые параметры RTT, буферблота, таймаутов CGNAT, 16 КБ троттлинга и SNI RST на локальном эмуляторе или Wi-Fi-релее, но фактическое поведение DPI конкретного регионального узла связи нужно проверять режимами `socks5-live`, `mtproto-live`, `live-socks5` / `live-mtproto`.
* **Показания батареи и температуры зависят от устройства и root/sysfs**: на некоторых Android-устройствах без root часть узлов `/sys/class/thermal` или `charge_counter` недоступна или обновляется с дискретностью 10–50 мАч. При замере нагрева и расхода батареи **нельзя держать телефон на USB-зарядке**, иначе ток заряда и нагрев контроллера питания исказят результат.
* **Android только `arm64-v8a` и `targetSdk 28`**: мобильный APK собирается под `arm64-v8a` и намеренно использует `targetSdk 28`, чтобы на Android 10–14 без root-прав можно было вызывать `dlopen()` и `execve()` для импортированных из каталога приложения `.so`-библиотек и ELF-бинарников.
* **Профили `Attach`**: режим подключения к уже запущенному локальному прокси (`attach:<host:port>[@pid|@proc:<name>]`) на Android без root не всегда может прочитать `/proc/<pid>/stat` чужого процесса — в этом случае метрики CPU/RSS внешнего процесса будут недоступны.

---

## 3. Архитектура (Android + ПК CLI)

Обе платформы используют общую библиотечную основу `mirrlyengine::bench` из репозитория [mirrlyengine](https://github.com/joycecurcirt539-dot/mirrlyengine) и одинаковый JSON-формат отчётов (`schema_version = 3`):

```mermaid
flowchart TD
    subgraph AndroidApp ["Android-приложение (com.mirrly.bench)"]
        UI["Jetpack Compose UI\nBenchScreen • EnginesScreen • ReportScreen • HistoryScreen"]
        Store["EngineStore & APK/App Extractor\n(импорт .so / ELF / APK / attach)"]
        Advice["BenchAdviceEngine (23 правила) + NativeCharts"]
        JNI["rust/ (libmirrlybench_jni.so)\nинспекция ELF/C-FFI + извлечение из APK"]
        Runner["BenchmarkRunner + BenchForegroundService"]
        UI --> Store
        UI --> Runner
        Runner --> JNI
        Runner --> Advice
    end

    subgraph DesktopAndCli ["Общий CLI-раннер (desktop/ -> mirrlybench / libmirrlybench_cli.so)"]
        CLI["desktop/src/main.rs\nпарсер флагов • --compare • --viewer • --serve"]
        Viewer["desktop/viewer/bench_viewer.html\nавтономный HTML-просмотрщик отчётов"]
        CLI --> Viewer
    end

    subgraph EngineBench ["Ядро замеров (mirrlyengine::bench, feature = bench-cli)"]
        Scenarios["Сценарии: energy_survival • ru_carriers • quick • ab_compare • gauntlet • full"]
        Harness["Изолированный запуск дочерних PID\nmirrly-so • tg-ws-proxy • mtg • telemt • cmd • attach"]
        Metrics["Сбор OS CPU / RSS • LatencyRecorder • Thermal/Power"]
    end

    Runner -->|"execve libmirrlybench_cli.so"| CLI
    CLI --> Scenarios
    CLI --> Harness
    Scenarios --> Metrics
    Harness --> Metrics
```

---

## 4. Мобильная версия (Android)

Android-приложение (`com.mirrly.bench`, `Android 8.0+` / `minSdk 26`, `arm64-v8a`) построено на Jetpack Compose с двумя темами (`Light` и `AMOLED #000000`) и поддержкой двух языков (`RU` и `EN`).

### Основные экраны и возможности
* **Запуск (`BenchScreen`)**:
  * **3 режима запуска**: Одиночный прогон, Сравнение (от 2 до 5 движков последовательно), `Config Lab` (проверка влияния до 6 параметров `mirrlyengine` по одному за прогон).
  * **4 сценария**: Автопроверка Telegram, Живая сессия Telegram (`live-socks5` / `live-mtproto` с мониторингом трафика), Офлайн-стенд скорости, Полная проверка ядра (`energy_survival`, `ru_carriers`, `ru_carriers_live`, `energy_soak`, `gauntlet`, `offline_battery`, `ab_compare`, `full`).
  * Пресеты длительности: `1м`, `5м`, `15м`, `30м`, `60м` (минимум `60` секунд), фильтр операторов РФ (`Все 6`, `MTS`, `MegaFon`, `Yota`, `Beeline`, `T2`, `Metro`).
* **Движки (`EnginesScreen`)**:
  * Встроенное каноническое ядро `libmirrlyengine.so` (для тестов без импорта).
  * Импорт `.so` или ELF-бинарников с устройства, извлечение нативных библиотек из `.apk` или уже установленных приложений (фильтрация по известным прокси/туннельным ядрам), аудит дубликатов и происхождения (`LineageAuditResult`), добавление `attach`-целей.
  * Сканирование экспортированных C-FFI символов через `libmirrlybench_jni.so` (`goblin` ELF-парсер), определение поддерживаемых протоколов (`MTProto Live`, `SOCKS5 Live`, `SOCKS5`, `MTProto Mock` и др.) и поддержка `GetEngineSettingsSchemaJson`.
* **Отчёты и история (`ReportScreen`, `HistoryScreen`)**:
  * Карточка победителя/проигравшего в сравнениях, таблица KPI, графики скорости/CPU/RSS/p99 во времени, радар по 6 осям (`NativeCharts`, `MultiNativeCharts`), список слабых мест и 23 правила рекомендаций (`BenchAdviceEngine`).
  * Сохранение истории прогонов на устройстве и экспорт JSON-отчётов.

---

## 5. ПК-версия (`desktop/`, `mirrlybench` CLI и HTML-отчёты)

Каталог [desktop/](desktop) содержит автономный Rust CLI-раннер [desktop/src/main.rs](desktop/src/main.rs) и встроенный офлайн-дашборд [desktop/viewer/bench_viewer.html](desktop/viewer/bench_viewer.html). Этот же код компилируется и как консольный бинарник для ПК (`mirrlybench.exe` на Windows, `mirrlybench` на Linux/macOS), и как `libmirrlybench_cli.so` для Android.

### Поддерживаемые форматы движков (`--engine`, `--engine-a`, `--engine-b`)
* `mirrly-so:<путь>` — скомпилированная библиотека `mirrlyengine` (`.dll` / `.so` / `.dylib`) в чистом дочернем процессе.
* `tg-ws-proxy:<путь>` — бинарник `tg-ws-proxy` (Go или Rust).
* `mtg:<путь>` — Go-бинарник `mtg` v2.
* `telemt:<путь>` — Rust-бинарник `telemt`.
* `cmd:"<шаблон>"` — произвольная команда с подстановкой `{host}`, `{port}`, `{secret}` и т.д.
* `attach:<host:port>[@<pid>|@proc:<name>]` — уже запущенный локальный прокси.

### Основные команды ПК CLI

```bash
# Справка по всем параметрам
mirrlybench --help

# Стендовый прогон профилей операторов РФ с генерацией HTML-отчёта
mirrlybench --mode ru_carriers --carrier all --duration 60 --out report.json --viewer report.html

# Интерактивный локальный релей (Wi-Fi) для симуляции профиля конкретного оператора
mirrlybench --carrier-relay ru_mts --upstream cloudflare.com:443

# A/B-сравнение двух скомпилированных библиотек (.dll / .so / .dylib)
mirrlybench --bin-a baseline.dll --bin-b candidate.dll --label-a "v1.0" --label-b "New" --mode energy_survival --out-a a.json --out-b b.json --viewer compare.html

# Кросс-движковое сравнение по живому Telegram-протоколу
mirrlybench --engine-a mirrly-so:mirrlyengine.dll --engine-b mtg:mtg.exe --proto mtproto-live --secret ee... --duration 60 --viewer duel.html

# Визуальное сравнение двух уже сохранённых JSON-отчётов и локальный веб-дашборд
mirrlybench --compare a.json b.json --viewer compare.html
mirrlybench --compare a.json b.json --serve 8099

# Просмотр схемы и текущих значений настроек скомпилированной библиотеки mirrlyengine
mirrlybench --inspect-settings mirrlyengine.dll
```

---

## 6. Структура репозитория и сборка из исходников

### Дерево файлов

```text
MirrlyBench/
├── app/                                         # Android-приложение (Kotlin + Jetpack Compose)
│   ├── src/main/
│   │   ├── java/com/mirrly/bench/
│   │   │   ├── MainActivity.kt                  # Навигация (BENCH / ENGINES / REPORT / HISTORY) и темы
│   │   │   ├── core/                            # BenchmarkRunner, EngineStore, JsonParser, AdviceEngine (23 правила), Sanitizer
│   │   │   └── ui/                              # Экраны, графики (NativeCharts / MultiNativeCharts), иконки, тактика
│   │   └── res/                                 # Ресурсы, иконки, RU/EN строки
│   ├── src/test/                                # Unit-тесты парсера JSON, санитайзера и правил оценки
│   ├── build.gradle.kts                         # Конфигурация Android-сборки (minSdk 26, targetSdk 28, arm64-v8a)
│   └── proguard-rules.pro                       # Правила R8 для JNI-моста
├── desktop/                                     # ПК и Android CLI-раннер + HTML-просмотрщик
│   ├── .cargo/config.toml                       # Флаги 16 KiB page alignment и SHA-1 Build-ID для Android
│   ├── src/main.rs                              # CLI mirrlybench
│   ├── viewer/bench_viewer.html                 # Автономный HTML-просмотрщик отчётов
│   ├── build_windows.ps1                        # Сборка mirrlybench.exe на Windows (MSVC)
│   └── Cargo.toml                               # Зависимость от ../../mirrlyengine (feature = bench-cli)
├── rust/                                        # JNI-библиотека приложения (libmirrlybench_jni.so)
│   ├── .cargo/config.toml
│   ├── src/lib.rs                               # ELF/APK/C-FFI инспектор (goblin + zip) и проброс вызовов
│   └── Cargo.toml
├── docs/assets/logo.png                         # Логотип проекта
├── build_native.ps1                             # Сборка 3 нативных .so (jni + cli + engine) для Android arm64-v8a
├── DESIGN.md                                    # Спецификация Light / AMOLED UI-токенов
├── LICENSE                                      # GNU GPLv3
└── README.md
```

### Требования для сборки
* Рядом с папкой `MirrlyBench` должен быть клонирован репозиторий ядра [`mirrlyengine`](https://github.com/joycecurcirt539-dot/mirrlyengine) (`../mirrlyengine`).
* **ПК (Windows)**: Rust toolchain, Visual Studio Build Tools 2022 (`vcvars64` / `Launch-VsDevShell.ps1`). На Linux/macOS достаточно `cargo build --release --bin mirrlybench` в каталоге `desktop/`.
* **Android**: Android SDK + NDK (r27/r28), JDK 17, `cargo-ndk` и цель `rustup target add aarch64-linux-android`.

### Команды сборки

```powershell
# 1. Сборка ПК-версии (Windows x64 -> desktop/target/release/mirrlybench.exe)
.\desktop\build_windows.ps1

# 2. Сборка нативных библиотек для Android arm64-v8a (libmirrlybench_jni.so, libmirrlybench_cli.so, libmirrlyengine.so)
.\build_native.ps1

# 3. Прогон unit-тестов Android и сборка APK
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug

# 4. Подписанная релизная сборка Android (через keystore.properties или env RELEASE_KEYSTORE_PATH / RELEASE_STORE_PASSWORD / RELEASE_KEY_ALIAS / RELEASE_KEY_PASSWORD)
.\gradlew.bat assembleRelease
```

---

## 7. Безопасность, приватность и лицензия

* **Автономность отчётов и санитайзер**: `BenchSanitizer` (в Android-клиенте) и санитайзер в `mirrlyengine::bench` вычищают абсолютные пути пользователя на хосте и заменяют пути к библиотекам на имя файла перед сохранением или экспортом JSON.
* **Локальное хранение**: история отчётов и импортированные движки хранятся локально в приватном хранилище приложения (Android) или в выбранных вами файлах на диске (ПК). Приложение не отправляет телеметрию на сторонние серверы.
* **Лицензия**: проект распространяется на условиях `GNU General Public License v3.0` (см. [LICENSE](LICENSE)).

---

## 8. Экосистема и ссылки

* **[mirrlyengine](https://github.com/joycecurcirt539-dot/mirrlyengine)**: нативное прокси-ядро на Rust (`Tokio`, `rustls`, `ring`, `h2`) для 5 ОС, на котором базируется движок замеров `MirrlyBench`.
* **[Mirrly TG Proxy](https://github.com/joycecurcirt539-dot/Mirrly-TG-Proxy)**: Android-клиент локального прокси (`MTProto` / `SOCKS5`) на базе `libmirrlyengine.so`.
* **[MirrlyGram](https://github.com/joycecurcirt539-dot/MirrlyGram)**: клиент Telegram для Android со встроенным `libmirrlyengine.so`.
* **Официальный Telegram-канал**: [@WhyOKyHb](https://t.me/WhyOKyHb) (новости разработки и релизы).

---

## Динамика звёзд

<a href="https://www.star-history.com/?repos=joycecurcirt539-dot%2FMirrlyBench&type=timeline&logscale=&releases=&legend=top-right">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=joycecurcirt539-dot/MirrlyBench&type=timeline&theme=dark&logscale&legend=top-left" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=joycecurcirt539-dot/MirrlyBench&type=timeline&theme=light&logscale&legend=top-left" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=joycecurcirt539-dot/MirrlyBench&type=timeline&logscale&legend=top-left" />
 </picture>
</a>
