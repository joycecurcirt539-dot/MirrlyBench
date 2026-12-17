package com.mirrly.bench.core

enum class AppLang(val code: String) {
    RU("ru"),
    EN("en");

    companion object {
        fun fromCode(code: String?): AppLang =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: RU
    }
}

class BenchStrings(val lang: AppLang) {
    private val ru = lang == AppLang.RU

    val tabBench get() = if (ru) "Тест" else "Bench"
    val tabEngines get() = if (ru) "Движки" else "Engines"
    val tabReport get() = if (ru) "Итоги" else "Results"
    val tabHistory get() = if (ru) "История" else "History"

    val themeLightWord get() = if (ru) "Светлая" else "Light"
    val themeAmoledWord get() = "AMOLED"

    val modeSingle get() = if (ru) "Один движок" else "Single"
    val modeDuel get() = if (ru) "Сравнение · 2–5" else "Compare · 2–5"

    val step1Engines get() = if (ru) "1 · Движки" else "1 · Engines"
    val step1ModeAndEngines get() = if (ru) "1 · Режим и движки" else "1 · Mode & engines"
    val step2Scenario get() = if (ru) "2 · Сценарий проверки" else "2 · Test scenario"
    val step2LabTitle get() = if (ru) "2 · Область и факторы OFAT" else "2 · OFAT domain & factors"
    val step3Duration get() = if (ru) "3 · Длительность и запуск" else "3 · Duration & start"

    val modeSingleShort get() = if (ru) "Один" else "Single"
    val modeCompareShort get() = if (ru) "Сравнение" else "Compare"
    val modeLabShort get() = if (ru) "Лаборатория" else "Lab"

    val groupTarget get() = step1ModeAndEngines
    val groupProfile get() = step2Scenario

    val modeInternalChip get() = if (ru) "Полный" else "Full core"
    val modeExternalChip get() = if (ru) "Через сеть" else "Network"

    val protocolWord get() = if (ru) "Протокол" else "Protocol"
    val attachReadyWord get() = if (ru) "готов" else "ready"
    val attachClosedWord get() = if (ru) "порт закрыт" else "port closed"
    val removeUnreachableChip get() = if (ru) "Убрать" else "Remove"
    val mixedDisciplineWarning get() = if (ru) {
        "Сравниваются тесты из разных режимов — их баллы напрямую несопоставимы."
    } else {
        "Comparing runs from different test modes — scores are not directly comparable."
    }

    fun scenarioLabel(s: LaunchScenario): String = when (s) {
        LaunchScenario.TELEGRAM_AUTO -> if (ru) "Серверы Telegram" else "Telegram Servers"
        LaunchScenario.TELEGRAM_LIVE -> if (ru) "Живой Telegram" else "Live Telegram"
        LaunchScenario.OFFLINE_SPEED -> if (ru) "Офлайн скорость" else "Offline Speed"
        LaunchScenario.MIRRLY_CORE -> if (ru) "Ядро Mirrly" else "Mirrly Core"
    }

    fun scenarioGuide(s: LaunchScenario): String = when (s) {
        LaunchScenario.TELEGRAM_AUTO -> if (ru) {
            "Сам шлёт реальные запросы к серверам Telegram — открывать клиент не нужно."
        } else {
            "Sends real probes to Telegram DCs automatically — no Telegram app needed."
        }
        LaunchScenario.TELEGRAM_LIVE -> if (ru) {
            "Поднимет прокси — нажми «Открыть в Telegram», полистай чаты и жми «Завершить и итог»."
        } else {
            "Starts local proxy — tap Open in Telegram, browse chats, then tap Finish & report."
        }
        LaunchScenario.OFFLINE_SPEED -> if (ru) {
            "Локальный прогон без интернета: чистые Мбит/с, CPU и нагрев через SOCKS5."
        } else {
            "Local offline loopback run: raw Mbps, CPU, and thermals via SOCKS5."
        }
        LaunchScenario.MIRRLY_CORE -> if (ru) {
            "4 домена Flowseal, сон экрана OFF/ON и адаптивный QoS 0/1/2 для ядра Mirrly."
        } else {
            "4 Flowseal domains, screen OFF/ON wake, and adaptive QoS 0/1/2 for Mirrly Core."
        }
    }

    fun disciplineLabel(key: String): String = when (key) {
        "telegram_dc" -> if (ru) "Серверы Telegram" else "Telegram DC"
        "live_telegram" -> if (ru) "Живой Telegram" else "Live Telegram"
        "offline_socks5" -> if (ru) "Офлайн SOCKS5" else "Offline SOCKS5"
        else -> if (ru) "Ядро Mirrly" else "Mirrly Core"
    }

    val slotALabel get() = if (ru) "Движок A" else "Engine A"
    val slotBLabel get() = if (ru) "Движок B" else "Engine B"
    fun selectedEnginesLabel(n: Int): String = if (ru) "Выбрано движков: $n/5" else "Selected engines: $n/5"
    val pickMultiHint get() = if (ru) "Отметьте от 2 до 5 движков" else "Select 2 to 5 engines"
    val jniAttachOnlyTag get() = if (ru) "только Attach" else "Attach only"

    val paramsCollapsedTitle get() = if (ru) "Тонкие настройки" else "Tuning"
    val runBtn get() = if (ru) "Запустить проверку" else "Run test"
    fun runBatchBtn(n: Int, totalLabel: String): String =
        if (ru) "Запустить · $n дв. · ~$totalLabel" else "Run · $n eng · ~$totalLabel"
    val stopBtn get() = if (ru) "Остановить" else "Stop"
    val idlePhase get() = if (ru) "Готов" else "Ready"

    val concShort get() = if (ru) "пот." else "conc"
    val copiedWord get() = if (ru) "Скопировано" else "Copied"
    val durLabel get() = if (ru) "Длительность" else "Duration"
    val concLabel get() = if (ru) "Нагрузка · потоки" else "Concurrency"
    val thrLabel get() = if (ru) "Потоки движка" else "Worker threads"
    val rttLabel get() = if (ru) "Задержка RTT" else "Network RTT"
    val secretLabel get() = if (ru) "Секрет MTProto" else "MTProto secret"
    val socksAuthLabel get() = if (ru) "Логин и пароль SOCKS5" else "SOCKS5 user:pass"
    val socksAuthPlaceholder get() = if (ru) "user:pass · необязательно" else "user:pass · optional"
    val domainLabel get() = if (ru) "Домен для пробы" else "Probe domain"
    val offlineSwitch get() = if (ru) "Тест без интернета" else "Offline test"
    val microSwitch get() = if (ru) "Тест шифрования" else "Crypto speed micro"
    val liveSwitch get() = if (ru) "Проба реальной сети" else "Live network probe"

    val importSoElf get() = if (ru) "Из файла" else "From file"
    val importApk get() = if (ru) "Из APK" else "From APK"
    val importInstalledApp get() = if (ru) "Из приложений" else "From apps"
    val duplicatesAuditBtn get() = if (ru) "Дубликаты" else "Duplicates"
    val exportDownloadsBtn get() = if (ru) "В Загрузки" else "To Downloads"
    val addAttach get() = if (ru) "Свой прокси" else "Local proxy"
    fun goToBenchCount(n: Int): String = if (ru) "К тесту · $n" else "To test · $n"
    val probeBtn get() = if (ru) "Проверить запуск" else "Probe CLI"
    val attachFromJniBtn get() = if (ru) "Подключить Attach" else "Create Attach"
    val apkPickerTitle get() = if (ru) "Найденные модули в APK" else "Extracted APK binaries"
    val importSelectedBtn get() = if (ru) "Импортировать" else "Import selected"
    val installedAppsTitle get() = if (ru) "Установленные приложения" else "Installed apps"
    val filterProxyAppsOnly get() = if (ru) "Только прокси и VPN" else "Proxy & VPN apps only"
    val scanningAppsText get() = if (ru) "Поиск приложений..." else "Scanning apps..."
    val auditingText get() = if (ru) "Поиск дубликатов и авторов ядер..." else "Scanning apps for duplicates and origins..."
    val auditTitle get() = if (ru) "Дубликаты и происхождение" else "Duplicates & core origins"
    val mirrlyDevBadge get() = "MirrlyDev"
    val mirrlyFriendBadge get() = if (ru) "Друзья MirrlyDev" else "MirrlyDev Friend"
    val foreignOriginBadge get() = if (ru) "Чужой движок" else "3rd-party core"
    val exactDuplicatesTitle get() = if (ru) "Одинаковые файлы (SHA-256)" else "Identical binaries (SHA-256)"
    val sharedCoreTitle get() = if (ru) "Общее ядро и пересборки" else "Shared core / recompiles"
    val mirrlyVerifiedTitle get() = if (ru) "Приложения MirrlyDev (подпись ОК)" else "MirrlyDev apps (signature verified)"
    val mirrlyFriendsTitle get() = if (ru) "Друзья MirrlyDev (партнёры)" else "MirrlyDev Friends (partners)"
    val foreignAppsTitle get() = if (ru) "Сторонние сборки с чужими ядрами" else "Apps embedding third-party cores"
    val noDuplicatesMsg get() = if (ru) "Одинаковых бинарников и скрытых форков не найдено" else "No duplicate binaries or shared forks found"
    val provenanceAuthorLabel get() = if (ru) "Автор" else "Author"
    val provenanceUpstreamLabel get() = if (ru) "База" else "Upstream"
    val provenanceCompilerLabel get() = if (ru) "Сборка" else "Compiler"
    val libraryTag get() = if (ru) "Библиотека" else "Library"
    fun exportSuccessMsg(folder: String, count: Int): String =
        if (ru) "Сохранено в $folder ($count файл.)" else "Saved to $folder ($count file(s))"
    fun auditSummaryText(apps: Int, bins: Int, exact: Int, shared: Int): String =
        if (ru) "Приложений: $apps · бинарников: $bins · дублей SHA: $exact · общих ядер: $shared"
        else "Apps: $apps · binaries: $bins · SHA matches: $exact · shared cores: $shared"
    val enginesHeader get() = if (ru) "Ваши движки" else "Your engines"
    val noEngines get() = if (ru) "Добавьте файл .so, APK или бинарник" else "Import a .so, APK, or ELF binary"
    val deleteWord get() = if (ru) "Удалить" else "Remove"
    val deleteConfirmWord get() = if (ru) "Точно?" else "Confirm?"
    val cliTemplateLabel get() = if (ru) "Параметры запуска" else "Launch command"
    val saveWord get() = if (ru) "Сохранить" else "Save"
    val exportsWord get() = if (ru) "Найденные функции C-FFI" else "Exported C-FFI symbols"

    fun engineTypeLabel(type: EngineType): String = when (type) {
        EngineType.BUILTIN -> if (ru) "Встроенный" else "Built-in"
        EngineType.MIRRLY_INTERNAL -> if (ru) "Ядро Mirrly" else "Mirrly Core"
        EngineType.MIRRLY_CFFI -> "Mirrly C-FFI"
        EngineType.EXTERNAL_CFFI -> "C-FFI .so"
        EngineType.CLI_ELF -> if (ru) "Консольный" else "CLI Binary"
        EngineType.JNI_ONLY -> if (ru) "JNI-модуль (Attach)" else "JNI lib (Attach)"
        EngineType.ATTACH -> if (ru) "Локальный" else "Local"
    }

    val attachTitle get() = if (ru) "Подключить работающий прокси" else "Connect running proxy"
    val attachNameLabel get() = if (ru) "Как назвать в списке" else "Profile name"
    val attachAddrLabel get() = if (ru) "Адрес и порт (host:port)" else "Address (host:port)"
    val attachProcLabel get() = if (ru) "PID или имя процесса (необязательно)" else "PID or process name (optional)"
    val networkOnlyWord get() = if (ru) "только по сети" else "network-only"
    val addWord get() = if (ru) "Добавить" else "Add"
    val cancelWord get() = if (ru) "Отмена" else "Cancel"

    val winnerBadge get() = if (ru) "Победитель" else "Winner"
    val loserLabel get() = if (ru) "Проиграл" else "Behind"
    val tieWord get() = if (ru) "Ничья" else "Tie"
    val ptsSuffix get() = if (ru) "б." else "pts"
    val singleBadge get() = if (ru) "Один" else "Single"
    val duelBadge get() = "A / B"
    val msUnit get() = if (ru) "мс" else "ms"
    val mbpsUnit get() = if (ru) "Мбит/с" else "Mbps"

    fun importedEngineMsg(name: String, tag: String): String =
        if (ru) "Добавлен движок: $name ($tag)" else "Imported: $name ($tag)"

    fun apkExtractedMsg(count: Int): String =
        if (ru) "Достали движков из APK: $count" else "Extracted $count engine(s) from APK"

    fun attachAddedMsg(name: String): String =
        if (ru) "Профиль добавлен: $name" else "Profile added: $name"

    val cliTemplateSavedMsg get() = if (ru) "Параметры запуска сохранены" else "Launch parameters saved"
    val importFailedMsg get() = if (ru) "Не удалось загрузить файл" else "Import failed"

    val reportEmpty get() = if (ru) "Запустите проверку или откройте прошлый тест в Истории" else "Run a test or open a past run from History"
    val subSummary get() = if (ru) "Итог" else "Overview"
    val subCharts get() = if (ru) "Графики" else "Charts"
    val subMatrix get() = if (ru) "Сравнение" else "Compare"
    val subScenarios get() = if (ru) "Этапы" else "Stages"
    val subLog get() = if (ru) "Лог" else "Log"

    val radarCard get() = if (ru) "Профиль по 6 осям (радар)" else "6-Axis Engine Radar"
    val pillarsCard get() = if (ru) "Разбивка баллов по подсистемам" else "Subsystem Score Breakdown"
    val podiumCard get() = if (ru) "Рейтинг участников" else "Leaderboard"
    val strengthsWeakCard get() = if (ru) "Сильные и слабые стороны" else "Strengths & Weak Spots"
    val strengthsWord get() = if (ru) "Сильные стороны" else "Strengths"
    val weaknessesWord get() = if (ru) "Слабые места" else "Weak spots"
    val conclusionsCard get() = if (ru) "Подробный вывод по тесту" else "Detailed Conclusions"
    val fullRunSummaryCard get() = if (ru) "Сводка длинного и полного прогона" else "Full & Long-Run Digest"
    val chartTimelineTitle get() = if (ru) "Таймлайн скорости и нагрузки CPU" else "Throughput & CPU Timeline"
    val chartStabilityTitle get() = if (ru) "Динамика отклика p99 и памяти RAM" else "p99 Latency & RAM Over Time"
    val chartLatencyTitle get() = if (ru) "Разброс задержки p50 → p99 по этапам" else "Latency Profile p50 → p99"
    val chartScenarioSpeedTitle get() = if (ru) "Скорость этапов и цена CPU" else "Stage Speed vs CPU Cost"
    val chartDomainsTitle get() = if (ru) "Распределение по 4 доменам Flowseal" else "4-Domain Flowseal Routing"
    val chartMicroTitle get() = if (ru) "Производительность криптоядра (ops/s)" else "Zero-I/O Crypto Ops/sec"
    val chartHeadroomTitle get() = if (ru) "Запас прочности до порога отказа" else "Safety Margin vs Thresholds"
    val abDuelsCard get() = if (ru) "A/B влияние протоколов и обхода ТСПУ" else "Protocol & DPI Overhead Duels"
    val liveProbesCard get() = if (ru) "Живые пробы реальной сети" else "Live WAN Probes"
    val noChartsYet get() = if (ru) "В этом отчёте нет временных точек — доступны графики сводки" else "No timeline points in this run"

    val scoreTitle get() = if (ru) "Результат" else "Result"
    val adviceCardDuel get() = if (ru) "Советы для проигравшего" else "How the runner-up can improve"
    val adviceCardSingle get() = if (ru) "На что обратить внимание" else "What can be improved"
    val adviceCardTie get() = if (ru) "Советы по улучшению" else "Optimization tips"
    fun showMoreAdvice(count: Int): String = if (ru) "Показать ещё ($count)" else "Show $count more"
    val showLessAdvice get() = if (ru) "Свернуть советы" else "Collapse tips"

    fun severityLabel(s: AdviceSeverity): String = when (s) {
        AdviceSeverity.HIGH -> if (ru) "Важно" else "High"
        AdviceSeverity.MEDIUM -> if (ru) "Улучшить" else "Medium"
        AdviceSeverity.TIP -> if (ru) "Совет" else "Tip"
    }

    val kpiBattery get() = if (ru) "Батарея" else "Battery"
    val kpiMemory get() = if (ru) "Память" else "Memory"
    val kpiSpeed get() = if (ru) "Скорость" else "Speed"
    val kpiLatency get() = if (ru) "Отклик p99" else "Latency p99"
    val kpiHeat get() = if (ru) "Нагрев SoC" else "SoC Heat"

    val energyCard get() = if (ru) "Батарея и энергия" else "Battery & Energy"
    val thermalCard get() = if (ru) "Нагрев устройства" else "Device Thermals"
    val procCard get() = if (ru) "Нагрузка на процессор и память" else "CPU & Memory"
    val netCard get() = if (ru) "Скорость и стабильность" else "Speed & Stability"
    val phaseCard get() = if (ru) "Расход энергии по этапам" else "Energy by Phase"
    val qosChartCard get() = if (ru) "Адаптивное охлаждение (QoS)" else "Adaptive Thermal QoS"
    val diagCard get() = if (ru) "Автопроверка" else "Health Checks"
    val microCard get() = if (ru) "Скорость шифрования" else "Crypto Speed"

    val metricModeHarness get() = if (ru) "Режим теста" else "Test mode"
    val metricEnergySurvival get() = if (ru) "Оценка: энергия / связь" else "Score: energy / link"
    val metricDelivery get() = if (ru) "Доставка сообщений" else "Message delivery"
    val metricEnergyPerMb get() = if (ru) "Энергия на 1 МБ" else "Energy per MB"
    val metricMahPer100Mb get() = if (ru) "Расход на 100 МБ" else "Drain per 100 MB"
    val metricEnergyPer1kRpc get() = if (ru) "Энергия на 1000 запросов" else "Energy per 1k RPC"
    val metricActiveSleepPower get() = if (ru) "Мощность: работа / сон" else "Power: active / sleep"
    val metricSleepWakeups get() = if (ru) "Просыпания во сне" else "Sleep wakeups / s"
    val metricQosCut get() = if (ru) "Экономия QoS (CPU / заряд)" else "QoS savings (CPU / power)"
    val metricHeatHeadroom get() = if (ru) "Нагрев / запас прочности" else "Heat index / headroom"
    val metricSocTemp get() = if (ru) "Температура процессора" else "Processor temp"
    val metricModemPmic get() = if (ru) "Модем и питание Δ°C" else "Modem & PMIC Δ°C"
    val metricBattVoltage get() = if (ru) "Батарея" else "Battery"
    val metricCpuFreqCharge get() = if (ru) "Частота процессора" else "CPU frequency"
    val metricCpuPerMb get() = if (ru) "Процессор на 1 МБ" else "CPU per MB"
    val metricOsCpu get() = if (ru) "Время CPU (код / ОС)" else "OS CPU (user / kernel)"
    val metricPeakRss get() = if (ru) "Память в пике, МБ" else "Peak RAM, MB"
    val metricCtxtSwitches get() = if (ru) "Переключения потоков" else "Thread switches"
    val metricSustainedMbps get() = if (ru) "Средняя скорость" else "Sustained speed"
    val metricChatRps get() = if (ru) "Сообщений в секунду" else "Messages per sec"
    val metricLatencyP50P99 get() = if (ru) "Задержка (обычная / пик)" else "Latency (median / p99)"
    val metricScreenWakeTtr get() = if (ru) "Связь после сна / отклик" else "Wake survival / TTR"
    val metricBalanceZombies get() = if (ru) "Баланс 4 доменов / зомби" else "4-domain balance / stale"

    val colMetric get() = if (ru) "Показатель" else "Metric"
    val colDelta get() = if (ru) "Разница" else "Diff"

    val mxScore get() = if (ru) "Общий балл" else "Overall Score"
    val mxEnergyScore get() = if (ru) "Балл батареи" else "Energy Score"
    val mxSurvivalScore get() = if (ru) "Балл связи" else "Link Score"
    val mxActivePower get() = if (ru) "Мощность в работе, мВт" else "Active power, mW"
    val mxSleepPower get() = if (ru) "Мощность во сне, мВт" else "Sleep power, mW"
    val mxScreenWake get() = if (ru) "Связь после сна, %" else "Wake survival, %"
    val mxWakeTtr get() = if (ru) "Отклик после сна, мс" else "Wake TTR p99, ms"
    val mxHeatIndex get() = if (ru) "Индекс нагрева" else "Heat index"
    val mxSustainedMbps get() = if (ru) "Скорость, Мбит/с" else "Speed, Mbps"
    val mxLatencyP99 get() = if (ru) "Пик задержки p99, мс" else "Tail p99, ms"
    val mxOsCpuTotal get() = if (ru) "Время CPU всего, мс" else "Total CPU, ms"
    val mxOsKernel get() = if (ru) "Системные вызовы, мс" else "Kernel CPU, ms"
    val mxCtxtSwitches get() = if (ru) "Перекл. потоков" else "Thread switches"

    val bdCryptoIo get() = if (ru) "Шифрование и сеть" else "Crypto & Network"
    val bdWakeups get() = if (ru) "Пробуждения CPU" else "CPU Wakeups"
    val bdHandshakes get() = if (ru) "Подключения" else "Handshakes"
    val bdSleep get() = if (ru) "Ожидание во сне" else "Idle Sleep"
    val bdTotal get() = if (ru) "Всего за тест, мДж" else "Session Total, mJ"

    val exportJson get() = if (ru) "Сохранить JSON" else "Export JSON"
    val copySummary get() = if (ru) "Скопировать" else "Copy"

    fun protoLabel(p: ExternalProto): String = when (p) {
        ExternalProto.SOCKS5 -> "SOCKS5"
        ExternalProto.SOCKS5_LIVE -> "SOCKS5 Live"
        ExternalProto.MTPROTO_LIVE -> "MTProto Live"
        ExternalProto.LIVE_SOCKS5 -> if (ru) "Живой SOCKS5" else "Live SOCKS5"
        ExternalProto.LIVE_MTPROTO -> if (ru) "Живой MTProto" else "Live MTProto"
        ExternalProto.MTPROTO -> "MTProto Mock"
        ExternalProto.MTPROTO_FAKETLS -> "FakeTLS Mock"
    }

    val liveProxyActiveTitle get() = if (ru) "Живой прокси для Telegram" else "Live Telegram proxy"
    val openInTelegramBtn get() = if (ru) "Открыть в Telegram" else "Open in Telegram"
    val finishAndReportBtn get() = if (ru) "Завершить и итог" else "Finish & report"
    val liveConnsLabel get() = if (ru) "Соед." else "Conns"
    val noTelegramClientMsg get() = if (ru) "Telegram не найден — адрес скопирован" else "No Telegram app — link copied"
    val etaLeftPrefix get() = if (ru) "ост. ~" else "left ~"
    val skippedEnginesTitle get() = if (ru) "Пропущенные движки" else "Skipped engines"

    fun formatClockMmSs(ms: Long): String {
        val totalSecs = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSecs / 3600L
        val mins = (totalSecs % 3600L) / 60L
        val secs = totalSecs % 60L
        return if (hours > 0L) {
            String.format(java.util.Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }
    }

    val refScaleLabel get() = if (ru) "эталон 1000" else "ref 1000"
    fun overRefLabel(extra: Int): String = if (ru) "+$extra сверх" else "+$extra over"
    val scoreSystemHint get() = if (ru) {
        "Открытая шкала без потолка (эталон = 1000): до 300 за энергоцену (мДж/МБ или мДж/1k RPC), 250 за тихий сон (мВт и пробуждения), 200 за тепловой запас QoS, 250 за 100% доставку и выживаемость после сна. Выше 1000 начисляются бонусы за сверхнизкий расход (<10 мДж/МБ), высокую скорость, малую задержку (<200 мс) и ноль фоновых тиков."
    } else {
        "Open-ended Reference-1000 scale (no artificial cap): up to 300 for energy cost (mJ/MB or mJ/1k RPC), 250 for idle sleep quiescence, 200 for thermal QoS headroom, and 250 for 100% delivery & wake survival. Scores above 1000 reflect overdrive bonuses for sub-10 mJ/MB efficiency, high throughput, low latency (<200 ms), and zero background wakeups."
    }

    val historyHeader get() = if (ru) "Прошлые тесты" else "Past runs"
    val historyEmpty get() = if (ru) "Пока нет сохранённых тестов" else "No saved tests yet"
    val importJson get() = if (ru) "Открыть JSON" else "Import JSON"
    val compareSelected get() = if (ru) "Сравнить" else "Compare"

    fun formatDurationLabel(secs: Int): String = when {
        secs >= 3600 && secs % 3600 == 0 -> if (ru) "${secs / 3600} ч" else "${secs / 3600}h"
        secs >= 60 && secs % 60 == 0 -> if (ru) "${secs / 60} мин" else "${secs / 60}m"
        else -> if (ru) "${secs}с" else "${secs}s"
    }

    fun hintText(key: String): String = when (key) {
        "target" -> if (ru) {
            "Каждый движок запускается в отдельном процессе ОС с паузой охлаждения между ними, чтобы сравнение от 2 до 5 движков было честным."
        } else {
            "Each engine runs in an isolated OS process with a cooldown pause in between for fair comparison across 2 to 5 engines."
        }
        "profile" -> if (ru) {
            "«Серверы Telegram» сам проверяет реальные датацентры; «Живой Telegram» меряет ваши реальные чаты; «Офлайн скорость» гоняет локальный поток; «Ядро Mirrly» — глубокий тест ядра от 1 до 60 минут."
        } else {
            "Telegram Servers probes live DCs automatically; Live Telegram measures your real chats; Offline Speed tests raw local throughput; Mirrly Core runs 1m–60m internal suites."
        }
        "engines" -> if (ru) {
            "Сюда можно загрузить готовую библиотеку .so, достать движок прямо из APK (MirrlyGram, Alexingin, amurcanov) или подключиться к уже работающему прокси."
        } else {
            "Import .so / ELF binaries, auto-extract native engines directly from an APK, or attach to an already running local proxy."
        }
        "attach" -> if (ru) {
            "Проверяет уже запущенный на устройстве прокси. Если указать PID или имя процесса, отчёт покажет также нагрузку на CPU и память."
        } else {
            "Benchmarks an already running proxy by address. Optional PID or process name enables CPU and memory tracking."
        }
        "lab" -> if (ru) {
            "Поочерёдно меняет один параметр от базового прогона и показывает, что реально даёт прирост или ухудшение."
        } else {
            "Sweeps one setting at a time against a baseline run to isolate exact speed, CPU, RAM, and delivery deltas."
        }
        else -> ""
    }

    private fun ruPlural(n: Int, one: String, few: String, many: String): String {
        val m100 = kotlin.math.abs(n) % 100
        val m10 = kotlin.math.abs(n) % 10
        return when {
            m100 in 11..14 -> many
            m10 == 1 -> one
            m10 in 2..4 -> few
            else -> many
        }
    }

    fun overridesActiveBadge(count: Int): String =
        if (ru) "$count ${ruPlural(count, "правка", "правки", "правок")}" else "$count edits"

    val compareNeedTwoMsg: String
        get() = if (ru) "Для сравнения нужно минимум 2 запускаемых движка." else "Compare mode requires at least 2 runnable engines."

    val compareImportMoreBtn: String
        get() = if (ru) "Добавить движки" else "Add engines"

    val compareLiveSequentialNote: String
        get() = if (ru) "Каждый движок будет запускаться по очереди — подключайтесь в Telegram на каждом шаге." else "Engines run sequentially — reconnect Telegram for each step."

    val scenarioDisabledMirrlyOnly: String
        get() = if (ru) "Сценарий «Ядро Mirrly» доступен только для встроенного ядра Mirrly." else "Mirrly Core suite works only with Mirrly native cores."

    val scenarioDisabledSocks5Only: String
        get() = if (ru) "Офлайн скорость требует поддержки SOCKS5 у всех выбранных движков." else "Offline Speed requires SOCKS5 support on all selected engines."

    val labOfflineNeedsSocks5: String
        get() = if (ru) "Выбранный движок не поддерживает SOCKS5 — переключено на «Серверы Telegram»." else "Engine has no SOCKS5 support — switched to Telegram Servers."

    val labUnsupportedEngineMsg: String
        get() = if (ru) "Для выбранного движка нет доступных параметров для OFAT-перебора." else "Selected engine has no configurable OFAT knobs."

    val labNoFactorsMsg: String
        get() = if (ru) "У этого движка не обнаружено настраиваемых факторов." else "No tunable factors found for this engine."

    val labBaseNoteOffline: String
        get() = if (ru) "База: Автопилот Выкл · ручные правки сброшены ради чистого сравнения." else "Baseline: AutoPilot Off · manual overrides cleared for clean OFAT."

    val labBaseNoteLive: String
        get() = if (ru) "База: Автопилот Авто · сравнивается чистый эффект каждого флага." else "Baseline: AutoPilot Auto · compares clean single-factor deltas."

    val labBaseNoteGeneric: String
        get() = if (ru) "База: стандартный профиль движка без дополнительных факторов." else "Baseline: clean engine defaults without extra factor flags."

    fun labFactorsHeader(selected: Int, max: Int): String =
        if (ru) "Факторы OFAT · $selected/$max" else "OFAT factors · $selected/$max"

    fun labLimitNote(max: Int): String =
        if (ru) "Максимум $max факторов за одну серию" else "Up to $max factors per sweep"

    val runBlockedAttach: String
        get() = if (ru) "Уберите недоступный прокси с закрытым портом перед стартом." else "Remove unreachable closed-port proxy before starting."

    val runBlockedCompare: String
        get() = if (ru) "Отметьте от 2 до 5 движков для запуска сравнения." else "Select 2 to 5 engines to start comparison."

    val runBlockedLab: String
        get() = if (ru) "Выберите поддерживаемый движок и хотя бы 1 фактор OFAT." else "Select a supported engine and at least 1 OFAT factor."

    fun threadsOverriddenNote(n: Int): String =
        if (ru) "Приоритет теста · $n потоков перекроют настройку движка" else "Run override · $n threads replaces engine JSON setting"

    val engineSettingsTitle: String
        get() = if (ru) "Настройки движка" else "Engine Settings"

    val engineSettingsBtn: String
        get() = if (ru) "Настройки" else "Settings"

    val autopilotModeLabel: String
        get() = if (ru) "Автопилот" else "AutoPilot"

    val autopilotOff: String
        get() = if (ru) "Выкл" else "Off"

    val autopilotAuto: String
        get() = if (ru) "Авто" else "Auto"

    val autopilotRescue: String
        get() = if (ru) "Аварийный" else "Rescue"

    val autopilotSingleAuthorityHint: String
        get() = if (ru) {
            "Автопилот сам управляет обходом DPI, TLS, DoH и размером пула."
        } else {
            "AutoPilot manages DPI evasion, TLS, DoH, and pool sizing."
        }

    val workerThreadsLabel: String
        get() = if (ru) "Потоки" else "Threads"

    val qosLevelLabel: String
        get() = if (ru) "QoS батареи" else "Battery QoS"

    val dohModeLabel: String
        get() = if (ru) "Режим DoH" else "DoH Mode"

    val poolSizeLabel: String
        get() = if (ru) "Размер пула" else "Pool Size"

    val tlsSplitLabel: String
        get() = if (ru) "Фрагментация ClientHello" else "ClientHello Split"

    val tlsSplitAllLabel: String
        get() = if (ru) "Фрагментация всех доменов" else "Split All Domains"

    val tlsPadLabel: String
        get() = if (ru) "TLS Record Padding" else "TLS Record Padding"

    val wsFallbackLabel: String
        get() = if (ru) "Резервный HTTP/80" else "HTTP/80 Fallback"

    val flowsealDcLabel: String
        get() = if (ru) "Балансировка Flowseal DC" else "Flowseal Per-DC"

    val fineTuningSummary: String
        get() = if (ru) "Тонкая настройка · TLS · DoH · IP · Пул" else "Fine tuning · TLS · DoH · IP · Pool"

    val tlsEnabledLabel: String
        get() = if (ru) "TLS-туннель" else "TLS Tunnel"

    val tlsSplitModeLabel: String
        get() = if (ru) "Режим Split" else "Split Mode"

    val ipFamilyLabel: String
        get() = if (ru) "Семейство IP" else "IP Family"

    val keepAliveLabel: String
        get() = if (ru) "Keep-Alive с" else "Keep-Alive s"

    val mediaGatewayLabel: String
        get() = if (ru) "Шлюз медиа" else "Media Gateway"

    val inspectSoBtn: String
        get() = if (ru) "Считать с .so" else "Read from .so"

    val resetSettingsBtn: String
        get() = if (ru) "Сброс" else "Reset"

    val exportedSettersLabel: String
        get() = if (ru) "Экспорты настроек" else "Settings Exports"

    val extraCliFlagsLabel: String
        get() = if (ru) "Доп. флаги CLI" else "Extra CLI Flags"

    val discoveredCliFlagsLabel: String
        get() = if (ru) "Найденные флаги --help" else "Discovered --help Flags"

    val attachExternalManagedNote: String
        get() = if (ru) {
            "Настройки подключаемого процесса управляются внутри стороннего приложения."
        } else {
            "Settings for this attached process are controlled inside its host app."
        }

    val configLabTitle: String
        get() = if (ru) "Лаборатория настроек" else "Config Impact Lab"

    val labDomainOffline: String
        get() = if (ru) "Офлайн SOCKS5" else "Offline SOCKS5"

    val labDomainLive: String
        get() = if (ru) "Серверы Telegram" else "Telegram Servers"

    fun labStartBtn(count: Int, totalEst: String): String =
        if (ru) "Запустить · $count ${ruPlural(count, "прогон", "прогона", "прогонов")} · ~$totalEst"
        else "Run · $count ${if (count == 1) "sweep" else "sweeps"} · ~$totalEst"

    val effectiveSettingsCard: String
        get() = if (ru) "Эффективные настройки и Автопилот" else "Effective Settings & AutoPilot"

    val emergencyRescueBanner: String
        get() = if (ru) "Сработал аварийный фикс" else "Emergency Rescue Applied"

    val rescueRecoveredWord: String
        get() = if (ru) "Связь восстановлена" else "Recovered"

    val rescueActiveWord: String
        get() = if (ru) "Ожидание ответа" else "Active"

    val escalationAttemptsWord: String
        get() = if (ru) "Эскалация" else "Escalation"

    val planeNetWord: String
        get() = if (ru) "Сеть" else "Net"

    val planeChatsWord: String
        get() = if (ru) "Чаты" else "Chats"

    val planeMediaWord: String
        get() = if (ru) "Медиа" else "Media"

    val labImpactTableTitle: String
        get() = if (ru) "Таблица влияния настроек" else "Config Impact Table"

    val applyBestSettingsBtn: String
        get() = if (ru) "Применить лучшие" else "Apply Best"

    val recommendedWord: String
        get() = if (ru) "Лучше" else "Better"

    val neutralWord: String
        get() = if (ru) "Нейтрально" else "Neutral"

    val speedShort: String get() = if (ru) "Скор." else "Spd"
    val p99Short: String get() = if (ru) "Пик p99" else "p99"
    val ramShort: String get() = if (ru) "RAM" else "RAM"
    val deliveryShort: String get() = if (ru) "Дост." else "Deliv"
    val energyShort: String get() = if (ru) "Энерг." else "Energy"
    val labSummaryHelped: String get() = if (ru) "Ускорили ядро" else "Improved"
    val labSummaryHurt: String get() = if (ru) "Ухудшили" else "Regressed"
    val mirrlyGapMapTitle: String get() = if (ru) "Карта преимуществ и пробелов mirrlyengine" else "mirrlyengine Strength & Gap Map"
    val gapStrengthTag: String get() = if (ru) "Сильная сторона" else "Strength"
    val gapWeaknessTag: String get() = if (ru) "Отставание" else "Gap"

    fun inspectLoadedMsg(count: Int): String =
        if (ru) "Считано $count параметров из .so" else "Loaded $count params from .so"

    val inspectUnavailableMsg: String
        get() = if (ru) "Схема настроек .so недоступна" else "Settings schema unavailable"

    fun formatAutopilotModeName(raw: String): String = when (raw.trim().lowercase()) {
        "full_auto" -> if (ru) "Автопилот: Авто" else "AutoPilot: Auto"
        "emergency_rescue" -> if (ru) "Автопилот: Аварийный" else "AutoPilot: Rescue"
        "off" -> if (ru) "Автопилот: Выкл" else "AutoPilot: Off"
        else -> raw
    }

    fun formatEffectiveSettingChip(key: String, rawVal: String): String {
        val cleanKey = key.removePrefix("effective_")
        val boolRu = when {
            rawVal.equals("true", ignoreCase = true) -> if (ru) "Вкл" else "On"
            rawVal.equals("false", ignoreCase = true) -> if (ru) "Выкл" else "Off"
            else -> rawVal
        }
        return when (cleanKey) {
            "autopilot_mode" -> when (rawVal.trim()) {
                "1" -> if (ru) "Автопилот: Авто" else "AutoPilot: Auto"
                "2" -> if (ru) "Автопилот: Аварийный" else "AutoPilot: Rescue"
                else -> if (ru) "Автопилот: Выкл" else "AutoPilot: Off"
            }
            "worker_threads" -> if (rawVal == "0") {
                if (ru) "Потоки: Авто" else "Threads: Auto"
            } else {
                if (ru) "Потоки: $rawVal" else "Threads: $rawVal"
            }
            "qos_level", "battery_qos_level" -> "QoS: $rawVal"
            "tls_enabled" -> "TLS: $boolRu"
            "tls_client_hello_split" -> "TLS Split: $boolRu"
            "tls_split_all_domains" -> if (ru) "Split доменов: $boolRu" else "Split Domains: $boolRu"
            "tls_split_mode" -> "Split: $rawVal"
            "tls_record_padding" -> "TLS Padding: $boolRu"
            "ws_http_fallback" -> "HTTP/80: $boolRu"
            "flowseal_per_dc_enabled" -> "Flowseal DC: $boolRu"
            "doh_mode" -> "DoH: $rawVal"
            "ip_family_preference" -> when (rawVal.trim().uppercase()) {
                "IPV4_ONLY" -> "IP: v4"
                "IPV6_FIRST" -> "IP: v6+"
                else -> "IP: Dual"
            }
            "websocket_keep_alive_seconds" -> "KA: ${rawVal}s"
            "media_gateway_mode" -> when (rawVal.trim()) {
                "1" -> if (ru) "Шлюз: 220" else "GW: 220"
                "2" -> if (ru) "Шлюз: Прямой" else "GW: Pass"
                else -> if (ru) "Шлюз: Авто" else "GW: Auto"
            }
            "transport_alpn_mode" -> "ALPN: $rawVal"
            "mtproto_pool_size" -> if (ru) "Пул: $rawVal" else "Pool: $rawVal"
            "tcp_nodelay" -> "NoDelay: $boolRu"
            "socket_buffer_ceiling" -> {
                val kb = (rawVal.toLongOrNull() ?: 0L) / 1024L
                if (kb > 0L) {
                    if (ru) "Буфер: $kb КБ" else "Buffer: $kb KB"
                } else {
                    if (ru) "Буфер: $rawVal" else "Buffer: $rawVal"
                }
            }
            else -> "$cleanKey: $boolRu"
        }
    }
}
