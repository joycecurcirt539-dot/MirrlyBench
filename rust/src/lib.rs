use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use serde::Serialize;
use sha2::{Digest, Sha256};
use std::fs::File;
use std::io::{Cursor, Read, Seek, Write};
use std::path::{Component, Path, PathBuf};
use std::process::{Command, Stdio};
use std::time::{Duration, Instant};

#[derive(Debug, Clone, Serialize)]
struct ElfInspection {
    ok: bool,
    error: Option<String>,
    path: String,
    size_bytes: u64,
    sha256: String,
    is_valid_elf: bool,
    elf_arch: String,
    elf_kind: String,
    engine_kind: String,
    exported_count: usize,
    cffi_exports: Vec<String>,
    detected_family: String,
    runnable: bool,
    hint: String,
    cli_template_hint: String,
    origin_author: String,
    origin_project: String,
    origin_version: String,
    compiler_info: String,
    upstream_heritage: String,
    lineage_signature: String,
    origin_evidence: Vec<String>,
    all_settings_exports: Vec<String>,
    supports_settings_json: bool,
    supports_autopilot: bool,
}

#[derive(Debug, Clone, Serialize)]
struct ApkExtractResult {
    ok: bool,
    error: Option<String>,
    extracted: Vec<ApkExtractedEntry>,
}

#[derive(Debug, Clone, Serialize)]
struct ApkExtractedEntry {
    archive_entry: String,
    output_path: String,
    is_recommended: bool,
    inspection: ElfInspection,
}

#[derive(Debug, Clone, Serialize)]
struct HardwareSnapshotJson {
    soc_temp_c: f64,
    modem_temp_c: f64,
    pmic_temp_c: f64,
    battery_temp_c: f64,
    avg_cpu_freq_mhz: f64,
    charge_counter_uah: i64,
    battery_voltage_mv: i32,
    battery_level_pct: i32,
    is_charging: bool,
}

#[derive(Debug, Clone, Serialize)]
struct CoreInfoJson {
    version: String,
    os: String,
    arch: String,
    cpu_cores: usize,
    supported_modes: Vec<&'static str>,
    supported_protos: Vec<&'static str>,
}

const KNOWN_CFFI_SYMBOLS: &[&str] = &[
    "StartEngineBenchmark",
    "GetEngineBenchmarkStatusJson",
    "GetBenchmarkStatusJson",
    "StopEngineBenchmark",
    "FreeString",
    "FreeEngineString",
    "StartProxy",
    "StopProxy",
    "StartSocks5Proxy",
    "StopSocks5Proxy",
    "GetMtprotoListenPort",
    "GetSocks5ListenPort",
    "SetFakeTlsDomain",
    "SetCfProxyConfig",
    "SetCfProxyCacheDir",
    "SetCfH2Media",
    "SetCellularNetwork",
    "SetProxyProtocol",
    "SetFlowsealPerDcEnabled",
    "SetTlsEnabled",
    "IsTlsEnabled",
    "SetTlsClientHelloSplitEnabled",
    "SetTlsSplitAllDomainsEnabled",
    "SetTlsRecordPaddingEnabled",
    "SetTlsSplitOptions",
    "SetTlsFingerprintProfile",
    "SetWsHttpFallbackEnabled",
    "SetMediaGatewayMode",
    "SetSocks5SafeMediaHandshakeEnabled",
    "SetMediaCdnStripeEnabled",
    "SetSocks5Optimistic",
    "SetSocks5UplinkMode",
    "SetTcpNoDelay",
    "SetTcpMss",
    "GetTcpMss",
    "SetDohMode",
    "GetDohMode",
    "SetZombiePoolMaxAgeSecs",
    "SetSecret",
    "GetSecretWithPrefix",
    "SetPoolSize",
    "SetSocketBufferSizes",
    "SetMaxSocketBufferCeiling",
    "SetRuntimeWorkerThreads",
    "SetNetworkGeneration",
    "SetNetworkProfileJson",
    "SetBatteryQoSLevel",
    "GetBatteryQoSLevel",
    "SetScreenState",
    "SetDevicePowerTelemetry",
    "SetAutoPilotEnabled",
    "IsAutoPilotEnabled",
    "SetAutoPilotMode",
    "GetAutoPilotMode",
    "StartAutoCalibration",
    "CancelAutoCalibration",
    "GetAutoCalibrationStatusJson",
    "ResetAutoCalibrationCache",
    "GetEngineSettingsSchemaJson",
    "GetEngineSettingsJson",
    "ApplyEngineSettingsJson",
    "GetUsefulRxSliJson",
    "GetStats",
    "GetStatsJson",
    "GetAutoPilotJson",
    "GetBadHandshakes",
    "GetGoodConnections",
];

fn u16_le(bytes: &[u8], off: usize) -> Option<u16> {
    bytes
        .get(off..off + 2)
        .map(|b| u16::from_le_bytes([b[0], b[1]]))
}

fn u32_le(bytes: &[u8], off: usize) -> Option<u32> {
    bytes
        .get(off..off + 4)
        .map(|b| u32::from_le_bytes([b[0], b[1], b[2], b[3]]))
}

fn u64_le(bytes: &[u8], off: usize) -> Option<u64> {
    bytes.get(off..off + 8).map(|b| {
        u64::from_le_bytes([b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7]])
    })
}

fn read_cstr(strtab: &[u8], offset: usize) -> Option<&str> {
    if offset >= strtab.len() {
        return None;
    }
    let slice = &strtab[offset..];
    let end = slice.iter().position(|&b| b == 0).unwrap_or(slice.len());
    std::str::from_utf8(&slice[..end]).ok()
}

struct MarkerScan {
    family: String,
    has_go_runtime: bool,
    has_proxy_markers: bool,
}

fn scan_binary_markers(bytes: &[u8], file_name_lower: &str) -> MarkerScan {
    // Limit scan window for huge debug binaries while still scanning header/rodata/buildinfo.
    let probe = if bytes.len() > 16 * 1024 * 1024 {
        &bytes[..16 * 1024 * 1024]
    } else {
        bytes
    };
    let contains_ci = |needle: &[u8]| -> bool {
        if needle.is_empty() || probe.len() < needle.len() {
            return false;
        }
        probe.windows(needle.len()).any(|w| w.eq_ignore_ascii_case(needle))
    };

    let has_go_runtime = contains_ci(b"Go buildinf:")
        || contains_ci(b"runtime.rt0_go")
        || contains_ci(b"runtime.gopanic");

    let family = if contains_ci(b"StartEngineBenchmark") || contains_ci(b"mirrlyengine") {
        "mirrlyengine"
    } else if contains_ci(b"tg-ws-proxy") || contains_ci(b"tg_ws_proxy") || contains_ci(b"tgwsproxy-rt") || file_name_lower.contains("tgws") {
        "tg-ws-proxy-rs"
    } else if contains_ci(b"telemt") || file_name_lower.contains("telemt") {
        "telemt"
    } else if contains_ci(b"d0mhate") || file_name_lower.contains("d0m") {
        "d0mhate"
    } else if contains_ci(b"sing-box") || file_name_lower.contains("singbox") || file_name_lower.contains("sing-box") {
        "sing-box"
    } else if contains_ci(b"Xray-core") || contains_ci(b"xtls/xray") || file_name_lower.contains("xray") {
        "xray"
    } else if contains_ci(b"v2ray-core") || file_name_lower.contains("v2ray") {
        "v2ray"
    } else if contains_ci(b"mihomo") || file_name_lower.contains("mihomo") || file_name_lower.contains("clash") {
        "clash"
    } else if contains_ci(b"tun2socks") || contains_ci(b"hev-socks5") || file_name_lower.contains("tun2socks") || file_name_lower.contains("hev-socks5") {
        "tun2socks"
    } else if contains_ci(b"byedpi") || contains_ci(b"ciadpi") || file_name_lower.contains("byedpi") || file_name_lower.contains("ciadpi") {
        "byedpi"
    } else if contains_ci(b"shadowsocks") || file_name_lower.contains("shadowsocks") || file_name_lower.contains("sslocal") {
        "shadowsocks"
    } else if contains_ci(b"hysteria") || file_name_lower.contains("hysteria") {
        "hysteria"
    } else if contains_ci(b"9seconds/mtg") || (contains_ci(b"simple-run") && has_go_runtime) || file_name_lower.contains("mtg") {
        "mtg"
    } else if contains_ci(b"amneziawg") || contains_ci(b"wireguard") || contains_ci(b"boringtun") || file_name_lower.contains("wireguard") || file_name_lower.contains("masque") {
        "wireguard"
    } else if has_go_runtime && (contains_ci(b"obfuscated2") || file_name_lower.contains("proxy") || file_name_lower.contains("socks")) {
        "go-proxy"
    } else {
        ""
    };

    let has_proxy_markers = !family.is_empty()
        || contains_ci(b"StartProxy")
        || contains_ci(b"StartSocks5Proxy")
        || contains_ci(b"GetMtprotoListenPort")
        || contains_ci(b"GetSocks5ListenPort")
        || contains_ci(b"--listen-faketls-domain")
        || contains_ci(b"obfuscated2")
        || contains_ci(b"hev-socks5")
        || contains_ci(b"tg-ws-proxy")
        || contains_ci(b"mtproxy")
        || contains_ci(b"ciadpi")
        || contains_ci(b"byedpi")
        || file_name_lower.contains("socks")
        || file_name_lower.contains("mtproto")
        || file_name_lower.contains("mtproxy");

    MarkerScan {
        family: family.to_string(),
        has_go_runtime,
        has_proxy_markers,
    }
}

struct ProvenanceInfo {
    origin_author: String,
    origin_project: String,
    origin_version: String,
    compiler_info: String,
    upstream_heritage: String,
    lineage_signature: String,
    origin_evidence: Vec<String>,
}

fn find_bytes_ci(haystack: &[u8], needle: &[u8]) -> Option<usize> {
    if needle.is_empty() || haystack.len() < needle.len() {
        return None;
    }
    haystack
        .windows(needle.len())
        .position(|w| w.eq_ignore_ascii_case(needle))
}

fn contains_bytes_ci(haystack: &[u8], needle: &[u8]) -> bool {
    find_bytes_ci(haystack, needle).is_some()
}

fn extract_rustc_version(probe: &[u8]) -> Option<String> {
    let needle = b"rustc version ";
    let pos = find_bytes_ci(probe, needle)?;
    let tail = &probe[pos + needle.len()..];
    let ver: Vec<u8> = tail
        .iter()
        .take(24)
        .copied()
        .take_while(|&b| b.is_ascii_digit() || b == b'.' || b == b'-' || b.is_ascii_lowercase())
        .collect();
    if ver.is_empty() || !ver[0].is_ascii_digit() {
        return None;
    }
    let s = String::from_utf8_lossy(&ver).into_owned();
    Some(format!("rustc {s}"))
}

fn extract_go_version(probe: &[u8]) -> Option<String> {
    let mut start = 0usize;
    while start + 5 < probe.len() {
        let rel = find_bytes_ci(&probe[start..], b"go1.")?;
        let idx = start + rel;
        let tail = &probe[idx + 4..];
        if let Some(&first_digit) = tail.first() {
            if first_digit.is_ascii_digit() {
                let ver: Vec<u8> = probe[idx..]
                    .iter()
                    .take(14)
                    .copied()
                    .take_while(|&b| b.is_ascii_digit() || b == b'.' || b == b'g' || b == b'o')
                    .collect();
                if let Ok(s) = std::str::from_utf8(&ver) {
                    if s.starts_with("go1.") && s.len() >= 5 {
                        return Some(s.to_string());
                    }
                }
            }
        }
        start = idx + 4;
    }
    None
}

fn extract_version_after(probe: &[u8], prefix: &[u8]) -> Option<String> {
    let pos = find_bytes_ci(probe, prefix)?;
    let tail = &probe[pos + prefix.len()..];
    let ver: Vec<u8> = tail
        .iter()
        .take(18)
        .copied()
        .take_while(|&b| b.is_ascii_digit() || b == b'.' || b == b'-')
        .collect();
    if ver.len() >= 3 && ver.iter().any(|&b| b == b'.') {
        Some(String::from_utf8_lossy(&ver).into_owned())
    } else {
        None
    }
}

fn detect_provenance(
    bytes: &[u8],
    exports: &[String],
    markers: &MarkerScan,
    engine_kind: &str,
    fname_lower: &str,
) -> ProvenanceInfo {
    let probe = if bytes.len() > 16 * 1024 * 1024 {
        &bytes[..16 * 1024 * 1024]
    } else {
        bytes
    };
    let has_export = |name: &str| exports.iter().any(|s| s == name);

    let compiler_info = if let Some(rustc) = extract_rustc_version(probe) {
        rustc
    } else if let Some(go_ver) = extract_go_version(probe) {
        go_ver
    } else if markers.has_go_runtime {
        "Go".to_string()
    } else if !exports.is_empty() && (contains_bytes_ci(probe, b"core::") || contains_bytes_ci(probe, b"tokio")) {
        "Rust".to_string()
    } else {
        String::new()
    };

    let compiler_family = if compiler_info.starts_with("rustc") || compiler_info == "Rust" {
        "rust"
    } else if compiler_info.starts_with("go") || compiler_info == "Go" {
        "go"
    } else {
        ""
    };

    let has_flowseal_domains = contains_bytes_ci(probe, b"Flowseal/tg-ws-proxy")
        || contains_bytes_ci(probe, b"cfproxy-domains.txt");
    let mut upstream_heritage = if has_flowseal_domains {
        "Flowseal/tg-ws-proxy".to_string()
    } else {
        String::new()
    };

    let mut evidence: Vec<String> = Vec::new();
    let is_mirrly = contains_bytes_ci(probe, b"mirrlyengine")
        || has_export("StartEngineBenchmark")
        || has_export("GetEngineBenchmarkStatusJson")
        || has_export("SetFlowsealPerDcEnabled")
        || has_export("SetBatteryQoSLevel")
        || has_export("GetAutoPilotJson")
        || markers.family == "mirrlyengine";

    let is_alexingin = !is_mirrly
        && (has_export("SetCfH2Media")
            || has_export("SetCellularNetwork")
            || has_export("SetProxyProtocol")
            || has_export("GetBadHandshakes")
            || contains_bytes_ci(probe, b"tg-ws-proxy CF: "));

    let is_amurcanov = !is_mirrly
        && !is_alexingin
        && ((has_export("StartProxy") && has_export("SetCfProxyCacheDir"))
            || contains_bytes_ci(probe, b"tgwsproxy-rt")
            || contains_bytes_ci(probe, b"tg-ws-proxy-android")
            || (has_export("StartProxy") && has_flowseal_domains));

    let (origin_author, origin_project, mut origin_version) = if is_mirrly {
        for sym in [
            "StartEngineBenchmark",
            "GetEngineBenchmarkStatusJson",
            "SetBatteryQoSLevel",
            "SetFlowsealPerDcEnabled",
            "GetAutoPilotJson",
        ] {
            if has_export(sym) {
                evidence.push(format!("export:{sym}"));
            }
        }
        if contains_bytes_ci(probe, b"mirrlyengine") {
            evidence.push("string:mirrlyengine".to_string());
        }
        let ver = extract_version_after(probe, b"mirrlyengine v")
            .or_else(|| extract_version_after(probe, b"mirrlyengine/"))
            .unwrap_or_default();
        ("MirrlyDev".to_string(), "mirrlyengine".to_string(), ver)
    } else if is_alexingin {
        for sym in ["SetCfH2Media", "SetCellularNetwork", "SetProxyProtocol", "GetBadHandshakes", "SetFakeTlsDomain"] {
            if has_export(sym) {
                evidence.push(format!("export:{sym}"));
            }
        }
        if contains_bytes_ci(probe, b"tg-ws-proxy CF: ") {
            evidence.push("string:tg-ws-proxy CF:".to_string());
        }
        ("alexingin".to_string(), "tg-ws-proxy (Android C-FFI)".to_string(), String::new())
    } else if is_amurcanov {
        for sym in ["StartProxy", "SetCfProxyCacheDir", "SetCfProxyConfig", "GetSecretWithPrefix"] {
            if has_export(sym) {
                evidence.push(format!("export:{sym}"));
            }
        }
        if contains_bytes_ci(probe, b"tgwsproxy-rt") {
            evidence.push("string:tgwsproxy-rt".to_string());
        }
        if contains_bytes_ci(probe, b"tg-ws-proxy-android") {
            evidence.push("string:tg-ws-proxy-android".to_string());
        }
        ("amurcanov".to_string(), "tg-ws-proxy-android".to_string(), String::new())
    } else if contains_bytes_ci(probe, b"tg-ws-proxy-rs") || contains_bytes_ci(probe, b"tg_ws_proxy_rs") {
        if contains_bytes_ci(probe, b"tg_ws_proxy_rs") {
            evidence.push("string:tg_ws_proxy_rs".to_string());
        }
        let ver = extract_version_after(probe, b"tg-ws-proxy-rs v")
            .or_else(|| extract_version_after(probe, b"tg-ws-proxy-rs/"))
            .unwrap_or_default();
        if upstream_heritage.is_empty() {
            upstream_heritage = "Flowseal/tg-ws-proxy".to_string();
        }
        ("valnesfjord".to_string(), "tg-ws-proxy-rs".to_string(), ver)
    } else if contains_bytes_ci(probe, b"tg-ws-proxy/internal/") || contains_bytes_ci(probe, b"tg-ws-proxy multipath") {
        evidence.push("string:tg-ws-proxy/internal".to_string());
        if upstream_heritage.is_empty() {
            upstream_heritage = "Flowseal/tg-ws-proxy".to_string();
        }
        ("tg-ws-proxy-go".to_string(), "tg-ws-proxy (Go)".to_string(), String::new())
    } else if markers.family == "telemt" || contains_bytes_ci(probe, b"telemt") {
        evidence.push("string:telemt".to_string());
        let ver = extract_version_after(probe, b"telemt v")
            .or_else(|| extract_version_after(probe, b"telemt/"))
            .unwrap_or_default();
        ("telemt".to_string(), "telemt".to_string(), ver)
    } else if markers.family == "d0mhate" || contains_bytes_ci(probe, b"d0mhate") {
        evidence.push("string:d0mhate".to_string());
        if upstream_heritage.is_empty() {
            upstream_heritage = "Flowseal/tg-ws-proxy".to_string();
        }
        ("d0mhate".to_string(), "tg-ws-proxy (Go CLI)".to_string(), String::new())
    } else if markers.family == "mtg" || contains_bytes_ci(probe, b"9seconds/mtg") {
        evidence.push("string:9seconds/mtg".to_string());
        let ver = extract_version_after(probe, b"mtg v").unwrap_or_default();
        ("9seconds".to_string(), "mtg".to_string(), ver)
    } else if markers.family == "byedpi" || contains_bytes_ci(probe, b"byedpi") || contains_bytes_ci(probe, b"ciadpi") {
        evidence.push("string:byedpi/ciadpi".to_string());
        ("hufrea".to_string(), "ByeDPI (ciadpi)".to_string(), String::new())
    } else if markers.family == "tun2socks" || contains_bytes_ci(probe, b"hev-socks5") {
        evidence.push("string:hev-socks5".to_string());
        ("heiher".to_string(), "hev-socks5-tunnel".to_string(), String::new())
    } else if markers.family == "xray" {
        evidence.push("string:Xray-core".to_string());
        ("XTLS".to_string(), "Xray-core".to_string(), String::new())
    } else if markers.family == "sing-box" {
        evidence.push("string:sing-box".to_string());
        ("SagerNet".to_string(), "sing-box".to_string(), String::new())
    } else if markers.family == "clash" {
        evidence.push("string:mihomo".to_string());
        ("MetaCubeX".to_string(), "mihomo".to_string(), String::new())
    } else if markers.family == "v2ray" {
        evidence.push("string:v2ray-core".to_string());
        ("V2Fly".to_string(), "v2ray-core".to_string(), String::new())
    } else if markers.family == "wireguard" {
        if contains_bytes_ci(probe, b"amneziawg") {
            evidence.push("string:amneziawg".to_string());
            ("Amnezia".to_string(), "AmneziaWG".to_string(), String::new())
        } else {
            evidence.push("string:wireguard".to_string());
            ("WireGuard".to_string(), "WireGuard / BoringTun".to_string(), String::new())
        }
    } else if markers.family == "shadowsocks" {
        evidence.push("string:shadowsocks".to_string());
        ("Shadowsocks".to_string(), "shadowsocks".to_string(), String::new())
    } else if markers.family == "hysteria" {
        evidence.push("string:hysteria".to_string());
        ("apernet".to_string(), "Hysteria".to_string(), String::new())
    } else {
        (String::new(), markers.family.clone(), String::new())
    };

    if origin_version.is_empty() {
        // Fallback filename version hint like _v1.2.3 or -v2.8.2
        if let Some(pos) = fname_lower.find("_v").or_else(|| fname_lower.find("-v")) {
            let candidate: String = fname_lower[pos + 2..]
                .chars()
                .take_while(|c| c.is_ascii_digit() || *c == '.')
                .collect();
            let trimmed = candidate.trim_end_matches('.');
            if trimmed.len() >= 2 && trimmed.chars().any(|c| c.is_ascii_digit()) {
                origin_version = trimmed.to_string();
            }
        }
    }

    if has_flowseal_domains {
        evidence.push("upstream:Flowseal/cfproxy-domains".to_string());
    }
    if !compiler_info.is_empty() {
        evidence.push(format!("compiler:{compiler_info}"));
    }

    // Build stable cross-recompile lineage signature when strong core identity is present.
    let lineage_signature = if !origin_author.is_empty() || !exports.is_empty() || !markers.family.is_empty() {
        let mut sorted_exports = exports.to_vec();
        sorted_exports.sort();
        let effective_family = if origin_author.is_empty() {
            markers.family.as_str()
        } else {
            ""
        };
        let raw = format!(
            "{origin_author}|{origin_project}|{upstream_heritage}|{effective_family}|{engine_kind}|{compiler_family}|{}",
            sorted_exports.join(",")
        );
        let mut hasher = Sha256::new();
        hasher.update(raw.as_bytes());
        let full = hex::encode(hasher.finalize());
        full[..16].to_string()
    } else {
        String::new()
    };

    ProvenanceInfo {
        origin_author,
        origin_project,
        origin_version,
        compiler_info,
        upstream_heritage,
        lineage_signature,
        origin_evidence: evidence,
    }
}

fn suggest_cli_template(family: &str, file_name_lower: &str) -> String {
    match family {
        "d0mhate" => "{path} -mode mtproto -host {host} -port {port} -secret {raw_secret}",
        "mtg" => "{path} simple-run {host}:{port} {secret}",
        "telemt" => "{path} --listen {host}:{port} --secret {secret}",
        "tg-ws-proxy-rs" => "{path} --host {host} --port {port} --secret {raw_secret} -q",
        "go-proxy" if file_name_lower.contains("socks") => "{path} -host {host} -port {port}",
        _ if file_name_lower.contains("mtg") => "{path} simple-run {host}:{port} {secret}",
        _ if file_name_lower.contains("telemt") => "{path} --listen {host}:{port} --secret {secret}",
        _ if file_name_lower.contains("d0m") => "{path} -mode mtproto -host {host} -port {port} -secret {raw_secret}",
        _ => "{path} --host {host} --port {port} --secret {raw_secret} -q",
    }
    .to_string()
}

struct ParsedElf {
    valid: bool,
    arch: String,
    kind: String,
    cffi_exports: Vec<String>,
    all_settings_exports: Vec<String>,
    has_jni: bool,
    has_interp: bool,
}

fn collect_symtab_exports(
    bytes: &[u8],
    sym_offset: usize,
    sym_size: usize,
    sym_entsize: usize,
    str_offset: usize,
    str_size: usize,
    is_64: bool,
    exports: &mut Vec<String>,
) {
    let Some(strtab) = bytes.get(str_offset..str_offset.saturating_add(str_size)) else {
        return;
    };
    let Some(symtab) = bytes.get(sym_offset..sym_offset.saturating_add(sym_size)) else {
        return;
    };
    for chunk in symtab.chunks_exact(sym_entsize) {
        let st_name = u32_le(chunk, 0).unwrap_or(0) as usize;
        let (st_info, st_shndx) = if is_64 {
            (chunk[4], u16_le(chunk, 6).unwrap_or(0))
        } else {
            (chunk[12], u16_le(chunk, 14).unwrap_or(0))
        };
        let bind = st_info >> 4;
        let stype = st_info & 0x0f;
        if st_shndx != 0 && (bind == 1 || bind == 2) && (stype == 2 || stype == 0) {
            if let Some(name) = read_cstr(strtab, st_name) {
                if !name.is_empty() {
                    exports.push(name.to_string());
                }
            }
        }
    }
}

fn parse_elf_metadata(bytes: &[u8], path: &Path) -> ParsedElf {
    if bytes.len() < 52 || &bytes[0..4] != b"\x7fELF" {
        return ParsedElf {
            valid: false,
            arch: "unknown".to_string(),
            kind: "other".to_string(),
            cffi_exports: Vec::new(),
            all_settings_exports: Vec::new(),
            has_jni: false,
            has_interp: false,
        };
    }

    let class = bytes[4];
    let data_enc = bytes[5];
    if data_enc != 1 {
        return ParsedElf {
            valid: false,
            arch: "big_endian".to_string(),
            kind: "other".to_string(),
            cffi_exports: Vec::new(),
            all_settings_exports: Vec::new(),
            has_jni: false,
            has_interp: false,
        };
    }

    let e_type = u16_le(bytes, 16).unwrap_or(0);
    let e_machine = u16_le(bytes, 18).unwrap_or(0);
    let elf_arch = match e_machine {
        183 => "arm64-v8a",
        40 => "armeabi-v7a",
        62 => "x86_64",
        3 => "x86",
        _ => "unknown",
    }
    .to_string();

    let mut has_pt_interp = false;
    let mut exports: Vec<String> = Vec::new();

    if class == 2 && bytes.len() >= 64 {
        let e_phoff = u64_le(bytes, 32).unwrap_or(0) as usize;
        let e_shoff = u64_le(bytes, 40).unwrap_or(0) as usize;
        let e_phentsize = u16_le(bytes, 54).unwrap_or(0) as usize;
        let e_phnum = u16_le(bytes, 56).unwrap_or(0) as usize;
        let e_shentsize = u16_le(bytes, 58).unwrap_or(0) as usize;
        let e_shnum = u16_le(bytes, 60).unwrap_or(0) as usize;

        if e_phoff > 0 && e_phentsize >= 56 && e_phnum <= 256 {
            for i in 0..e_phnum {
                let off = e_phoff.saturating_add(i.saturating_mul(e_phentsize));
                if off.saturating_add(4) > bytes.len() {
                    break;
                }
                if u32_le(bytes, off) == Some(3) {
                    has_pt_interp = true;
                    break;
                }
            }
        }

        if e_shoff > 0 && e_shentsize >= 64 && e_shnum <= 512 {
            for i in 0..e_shnum {
                let sh_off = e_shoff.saturating_add(i.saturating_mul(e_shentsize));
                if sh_off.saturating_add(64) > bytes.len() {
                    break;
                }
                let sh_type = u32_le(bytes, sh_off + 4).unwrap_or(0);
                // SHT_DYNSYM (11) or SHT_SYMTAB (2)
                if sh_type != 11 && sh_type != 2 {
                    continue;
                }
                let sym_offset = u64_le(bytes, sh_off + 24).unwrap_or(0) as usize;
                let sym_size = u64_le(bytes, sh_off + 32).unwrap_or(0) as usize;
                let sh_link = u32_le(bytes, sh_off + 40).unwrap_or(0) as usize;
                let sym_entsize = (u64_le(bytes, sh_off + 56).unwrap_or(24) as usize).max(24);
                if sh_link >= e_shnum {
                    continue;
                }
                let str_sh_off = e_shoff.saturating_add(sh_link.saturating_mul(e_shentsize));
                if str_sh_off.saturating_add(40) > bytes.len() {
                    continue;
                }
                let str_offset = u64_le(bytes, str_sh_off + 24).unwrap_or(0) as usize;
                let str_size = u64_le(bytes, str_sh_off + 32).unwrap_or(0) as usize;
                collect_symtab_exports(
                    bytes,
                    sym_offset,
                    sym_size,
                    sym_entsize,
                    str_offset,
                    str_size,
                    true,
                    &mut exports,
                );
            }
        }
    } else if class == 1 && bytes.len() >= 52 {
        let e_phoff = u32_le(bytes, 28).unwrap_or(0) as usize;
        let e_shoff = u32_le(bytes, 32).unwrap_or(0) as usize;
        let e_phentsize = u16_le(bytes, 42).unwrap_or(0) as usize;
        let e_phnum = u16_le(bytes, 44).unwrap_or(0) as usize;
        let e_shentsize = u16_le(bytes, 46).unwrap_or(0) as usize;
        let e_shnum = u16_le(bytes, 48).unwrap_or(0) as usize;

        if e_phoff > 0 && e_phentsize >= 32 && e_phnum <= 256 {
            for i in 0..e_phnum {
                let off = e_phoff.saturating_add(i.saturating_mul(e_phentsize));
                if off.saturating_add(4) > bytes.len() {
                    break;
                }
                if u32_le(bytes, off) == Some(3) {
                    has_pt_interp = true;
                    break;
                }
            }
        }

        if e_shoff > 0 && e_shentsize >= 40 && e_shnum <= 512 {
            for i in 0..e_shnum {
                let sh_off = e_shoff.saturating_add(i.saturating_mul(e_shentsize));
                if sh_off.saturating_add(40) > bytes.len() {
                    break;
                }
                let sh_type = u32_le(bytes, sh_off + 4).unwrap_or(0);
                if sh_type != 11 && sh_type != 2 {
                    continue;
                }
                let sym_offset = u32_le(bytes, sh_off + 16).unwrap_or(0) as usize;
                let sym_size = u32_le(bytes, sh_off + 20).unwrap_or(0) as usize;
                let sh_link = u32_le(bytes, sh_off + 24).unwrap_or(0) as usize;
                let sym_entsize = (u32_le(bytes, sh_off + 36).unwrap_or(16) as usize).max(16);
                if sh_link >= e_shnum {
                    continue;
                }
                let str_sh_off = e_shoff.saturating_add(sh_link.saturating_mul(e_shentsize));
                if str_sh_off.saturating_add(24) > bytes.len() {
                    continue;
                }
                let str_offset = u32_le(bytes, str_sh_off + 16).unwrap_or(0) as usize;
                let str_size = u32_le(bytes, str_sh_off + 20).unwrap_or(0) as usize;
                collect_symtab_exports(
                    bytes,
                    sym_offset,
                    sym_size,
                    sym_entsize,
                    str_offset,
                    str_size,
                    false,
                    &mut exports,
                );
            }
        }
    }

    let mut cffi_exports = Vec::new();
    for &sym in KNOWN_CFFI_SYMBOLS {
        if exports.iter().any(|e| e == sym) {
            cffi_exports.push(sym.to_string());
        }
    }
    let mut all_settings_exports: Vec<String> = exports
        .iter()
        .filter(|sym| {
            let s = sym.as_str();
            s.len() >= 4
                && s.is_ascii()
                && !s.starts_with('_')
                && !s.starts_with("Java_")
                && !s.starts_with("JNI_")
                && !s.contains('.')
                && s.chars().all(|c| c.is_ascii_alphanumeric() || c == '_')
                && [
                    "Set", "Get", "Is", "Apply", "Enable", "Disable", "Reset", "Clear", "Promote",
                ]
                .iter()
                .any(|p| s.starts_with(p))
        })
        .cloned()
        .collect();
    all_settings_exports.sort();
    all_settings_exports.dedup();
    if all_settings_exports.len() > 120 {
        all_settings_exports.truncate(120);
    }

    let has_jni = exports
        .iter()
        .any(|e| e == "JNI_OnLoad" || e.starts_with("Java_"));

    let has_cffi = !cffi_exports.is_empty();
    let is_so_ext = path
        .extension()
        .and_then(|s| s.to_str())
        .is_some_and(|e| e.eq_ignore_ascii_case("so"));

    let elf_kind = if e_type == 2 || has_pt_interp || (!is_so_ext && !has_cffi && !has_jni) {
        "executable"
    } else if e_type == 3 {
        "shared_lib"
    } else {
        "other"
    }
    .to_string();

    ParsedElf {
        valid: true,
        arch: elf_arch,
        kind: elf_kind,
        cffi_exports,
        all_settings_exports,
        has_jni,
        has_interp: has_pt_interp,
    }
}

fn inspect_elf_bytes(data: &[u8], path: &Path) -> ElfInspection {
    let path_str = path.to_string_lossy().into_owned();
    let size_bytes = data.len() as u64;
    let mut hasher = Sha256::new();
    hasher.update(data);
    let sha256 = hex::encode(hasher.finalize());

    let parsed = parse_elf_metadata(data, path);
    let fname_lower = path
        .file_name()
        .and_then(|s| s.to_str())
        .unwrap_or("")
        .to_ascii_lowercase();
    let markers = if parsed.valid {
        scan_binary_markers(data, &fname_lower)
    } else {
        MarkerScan {
            family: String::new(),
            has_go_runtime: false,
            has_proxy_markers: false,
        }
    };

    let is_so_ext = fname_lower.ends_with(".so");
    let has = |name: &str| parsed.cffi_exports.iter().any(|s| s == name);
    let supports_settings_json =
        has("GetEngineSettingsSchemaJson") && has("ApplyEngineSettingsJson");
    let supports_autopilot = has("SetAutoPilotMode") || has("SetAutoPilotEnabled");
    let small_so_stub = is_so_ext && size_bytes < 128 * 1024 && markers.family.is_empty() && !markers.has_go_runtime;
    let is_go_or_cli_pkg = !parsed.has_jni
        && parsed.cffi_exports.is_empty()
        && !small_so_stub
        && (parsed.kind == "executable"
            || parsed.has_interp
            || !markers.family.is_empty()
            || markers.has_go_runtime);

    let (engine_kind, runnable, hint) = if !parsed.valid {
        ("unknown", false, "Not a valid ARM64/ARM/x86 ELF binary".to_string())
    } else if has("StartEngineBenchmark") && (has("GetEngineBenchmarkStatusJson") || has("GetBenchmarkStatusJson")) {
        ("mirrly_internal", true, String::new())
    } else if has("StartProxy") && (has("GetMtprotoListenPort") || has("StartSocks5Proxy")) {
        ("mirrly_cffi", true, String::new())
    } else if has("StartProxy") || has("StartSocks5Proxy") {
        ("external_cffi", true, String::new())
    } else if is_go_or_cli_pkg && (!is_so_ext || markers.has_proxy_markers || !markers.family.is_empty()) {
        (
            "cli_elf",
            true,
            "Executable CLI proxy binary; verify flags via Probe".to_string(),
        )
    } else if parsed.has_jni && markers.has_proxy_markers {
        (
            "jni_proxy",
            false,
            "JNI library without StartProxy/CLI entrypoint: run host app and benchmark via Attach"
                .to_string(),
        )
    } else if parsed.has_jni {
        (
            "other_so",
            false,
            "JNI app module without standalone C-FFI proxy exports".to_string(),
        )
    } else {
        (
            "other_so",
            false,
            "Shared library without StartProxy/CLI entrypoint".to_string(),
        )
    };

    let cli_template_hint = if engine_kind == "cli_elf" {
        suggest_cli_template(&markers.family, &fname_lower)
    } else {
        String::new()
    };

    let provenance = if parsed.valid {
        detect_provenance(data, &parsed.cffi_exports, &markers, engine_kind, &fname_lower)
    } else {
        ProvenanceInfo {
            origin_author: String::new(),
            origin_project: String::new(),
            origin_version: String::new(),
            compiler_info: String::new(),
            upstream_heritage: String::new(),
            lineage_signature: String::new(),
            origin_evidence: Vec::new(),
        }
    };

    ElfInspection {
        ok: true,
        error: None,
        path: path_str,
        size_bytes,
        sha256,
        is_valid_elf: parsed.valid,
        elf_arch: parsed.arch,
        elf_kind: if is_go_or_cli_pkg {
            "executable".to_string()
        } else {
            parsed.kind
        },
        engine_kind: engine_kind.to_string(),
        exported_count: parsed.cffi_exports.len(),
        cffi_exports: parsed.cffi_exports,
        detected_family: markers.family,
        runnable,
        hint,
        cli_template_hint,
        origin_author: provenance.origin_author,
        origin_project: provenance.origin_project,
        origin_version: provenance.origin_version,
        compiler_info: provenance.compiler_info,
        upstream_heritage: provenance.upstream_heritage,
        lineage_signature: provenance.lineage_signature,
        origin_evidence: provenance.origin_evidence,
        all_settings_exports: parsed.all_settings_exports,
        supports_settings_json,
        supports_autopilot,
    }
}

fn inspect_binary_file(path: &Path) -> ElfInspection {
    let path_str = path.to_string_lossy().into_owned();
    let make_err = |msg: String| ElfInspection {
        ok: false,
        error: Some(msg),
        path: path_str.clone(),
        size_bytes: 0,
        sha256: String::new(),
        is_valid_elf: false,
        elf_arch: "unknown".to_string(),
        elf_kind: "other".to_string(),
        engine_kind: "unknown".to_string(),
        exported_count: 0,
        cffi_exports: Vec::new(),
        detected_family: String::new(),
        runnable: false,
        hint: String::new(),
        cli_template_hint: String::new(),
        origin_author: String::new(),
        origin_project: String::new(),
        origin_version: String::new(),
        compiler_info: String::new(),
        upstream_heritage: String::new(),
        lineage_signature: String::new(),
        origin_evidence: Vec::new(),
        all_settings_exports: Vec::new(),
        supports_settings_json: false,
        supports_autopilot: false,
    };

    let mut file = match File::open(path) {
        Ok(f) => f,
        Err(e) => return make_err(format!("open failed: {e}")),
    };
    let mut data = Vec::new();
    if let Err(e) = file.read_to_end(&mut data) {
        return make_err(format!("read failed: {e}"));
    }
    inspect_elf_bytes(&data, path)
}

fn is_safe_archive_relpath(rel: &Path) -> bool {
    !rel.is_absolute()
        && rel.components().all(|c| matches!(c, Component::Normal(_)))
}

fn is_auxiliary_android_so(file_name: &str) -> bool {
    let lower = file_name.to_ascii_lowercase();
    let exact = [
        "libjnidispatch.so",
        "libc++_shared.so",
        "libfbjni.so",
        "libyoga.so",
        "libmmkv.so",
        "libconscrypt_jni.so",
        "libconscrypt_gmscore_jni.so",
        "libcronet.so",
        "libflutter.so",
        "libhermes.so",
        "libskia.so",
        "chaquopy.so",
    ];
    if exact.iter().any(|&s| lower == s) || lower.contains(".cpython-") {
        return true;
    }
    let prefixes = [
        "libandroidx.",
        "libdatastore_",
        "libffmpeg",
        "libtgvoip",
        "libwebrtc",
        "libv8",
        "libreact",
        "libopus",
        "libvpx",
        "libdav1d",
        "libwebp",
        "libsqlite",
        "libsqlcipher",
        "libwcdb",
        "librealm",
        "libboringssl",
        "libcrypto",
        "libssl",
        "libz.",
        "libpng",
        "libjpeg",
        "libfolly",
        "libcrashlytics",
        "libfirebase",
        "libpenguin",
        "libshadowhook",
        "libdobby",
        "libbytehook",
        "libxhook",
        "libpine",
        "liblsplant",
        "libsentry",
        "libbugly",
        "libmaps",
        "libmapbox",
        "libtmessages",
        "libtwidget",
        "libextera",
        "libetg",
        "libtgnet",
        "libtdjson",
        "libtdjni",
        "libpython",
        "_lzma",
        "_ssl",
        "_ctypes",
        "_hashlib",
        "liblanguage_id",
        "libtflite",
        "libtensorflow",
        "libmlkit",
        "libonnx",
        "libncnn",
        "libmediapipe",
        "librlottie",
        "liblottie",
        "libskottie",
        "libyuv",
        "libopencv",
        "libunity",
        "libil2cpp",
        "libunreal",
        "libgodot",
        "libfmod",
        "liboboe",
        "libtrampoline",
        "libimagepipeline",
        "libfresco",
        "libgif",
        "libmedia3",
        "libexoplayer",
        "libcurl",
        "libcares",
        "libnghttp2",
        "libbrotli",
        "libzstd",
        "liblz4",
        "libsnappy",
        "libexpat",
        "libicu",
        "libharfbuzz",
        "libfreetype",
        "libfontconfig",
        "libjsc",
        "libquickjs",
    ];
    prefixes.iter().any(|&p| lower.starts_with(p))
}

fn unique_out_path(out_dir: &Path, raw_name: &str) -> PathBuf {
    let candidate = out_dir.join(raw_name);
    if !candidate.exists() {
        return candidate;
    }
    let stem = Path::new(raw_name)
        .file_stem()
        .and_then(|s| s.to_str())
        .unwrap_or("engine");
    let ext = Path::new(raw_name)
        .extension()
        .and_then(|s| s.to_str())
        .map(|e| format!(".{e}"))
        .unwrap_or_default();
    for idx in 2..100 {
        let p = out_dir.join(format!("{stem}_{idx}{ext}"));
        if !p.exists() {
            return p;
        }
    }
    out_dir.join(format!("{stem}_extra{ext}"))
}

fn scan_zip_reader<R: Read + Seek>(
    reader: R,
    out_dir: &Path,
    abi: &str,
    depth: u8,
    source_prefix: &str,
    collected: &mut Vec<ApkExtractedEntry>,
) -> Result<(), String> {
    let mut archive = zip::ZipArchive::new(reader).map_err(|e| format!("invalid archive: {e}"))?;
    let primary_prefix = format!("lib/{abi}/");
    let fallback_prefix = "lib/armeabi-v7a/";

    for idx in 0..archive.len() {
        let mut entry = match archive.by_index(idx) {
            Ok(e) => e,
            Err(_) => continue,
        };
        let name = entry.name().to_string();
        if entry.is_dir() {
            continue;
        }
        let rel = Path::new(&name);
        if !is_safe_archive_relpath(rel) {
            continue;
        }

        // Nested APK inside .apks / .xapk / .zip bundles (split APKs)
        if depth < 2 && name.to_ascii_lowercase().ends_with(".apk") {
            let mut nested_buf = Vec::new();
            if entry.read_to_end(&mut nested_buf).is_ok() && !nested_buf.is_empty() {
                let next_prefix = if source_prefix.is_empty() {
                    name.clone()
                } else {
                    format!("{source_prefix}::{name}")
                };
                let _ = scan_zip_reader(
                    Cursor::new(nested_buf),
                    out_dir,
                    abi,
                    depth + 1,
                    &next_prefix,
                    collected,
                );
            }
            continue;
        }

        let is_primary_lib = name.starts_with(&primary_prefix) && name.ends_with(".so");
        let is_fallback_lib = name.starts_with(fallback_prefix) && name.ends_with(".so");
        let lower_name = name.to_ascii_lowercase();
        let skip_asset_exts = [
            ".txt", ".json", ".png", ".xml", ".ttf", ".otf", ".mp3", ".ogg", ".wav", ".mp4",
            ".webm", ".tgs", ".lottie", ".zip", ".gz", ".db", ".sqlite", ".dex", ".jar", ".html",
            ".css", ".js", ".svg", ".jpg", ".jpeg", ".webp", ".pem", ".crt", ".py", ".pyc",
            ".model", ".tflite", ".onnx", ".pak", ".dat",
        ];
        let is_asset_bin = (name.starts_with("assets/") || name.starts_with("res/raw/"))
            && !skip_asset_exts.iter().any(|&ext| lower_name.ends_with(ext));

        if !is_primary_lib && !is_fallback_lib && !is_asset_bin {
            continue;
        }
        let Some(fname) = rel.file_name().and_then(|s| s.to_str()) else {
            continue;
        };
        if (is_primary_lib || is_fallback_lib) && is_auxiliary_android_so(fname) {
            continue;
        }
        if entry.size() < 1024 {
            continue;
        }

        let mut buf = Vec::new();
        if entry.read_to_end(&mut buf).is_err() || buf.len() < 64 {
            continue;
        }
        if &buf[0..4] != b"\x7fELF" {
            continue;
        }

        let out_path = unique_out_path(out_dir, fname);
        let inspection = inspect_elf_bytes(&buf, &out_path);
        let is_so_file = fname.to_ascii_lowercase().ends_with(".so");
        let is_proxy_candidate = matches!(
            inspection.engine_kind.as_str(),
            "mirrly_internal" | "mirrly_cffi" | "external_cffi" | "jni_proxy"
        ) || (inspection.engine_kind == "cli_elf"
            && (!inspection.detected_family.is_empty() || !is_so_file));
        if !is_proxy_candidate {
            continue;
        }

        let Ok(mut out_f) = File::create(&out_path) else {
            continue;
        };
        if out_f.write_all(&buf).is_err() {
            let _ = std::fs::remove_file(&out_path);
            continue;
        }
        drop(out_f);

        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            let _ = std::fs::set_permissions(&out_path, std::fs::Permissions::from_mode(0o755));
        }

        let is_recommended = inspection.runnable;
        let entry_label = if source_prefix.is_empty() {
            name
        } else {
            format!("{source_prefix}::{name}")
        };
        collected.push(ApkExtractedEntry {
            archive_entry: entry_label,
            output_path: out_path.to_string_lossy().into_owned(),
            is_recommended,
            inspection,
        });
    }
    Ok(())
}

fn kind_priority(kind: &str) -> u8 {
    match kind {
        "mirrly_internal" => 0,
        "mirrly_cffi" => 1,
        "external_cffi" => 2,
        "cli_elf" => 3,
        "jni_proxy" => 4,
        _ => 5,
    }
}

fn extract_engines_from_apk(apk_path: &Path, out_dir: &Path, abi: &str) -> ApkExtractResult {
    let f = match File::open(apk_path) {
        Ok(f) => f,
        Err(e) => {
            return ApkExtractResult {
                ok: false,
                error: Some(format!("open apk failed: {e}")),
                extracted: Vec::new(),
            };
        }
    };

    if let Err(e) = std::fs::create_dir_all(out_dir) {
        return ApkExtractResult {
            ok: false,
            error: Some(format!("mkdir failed: {e}")),
            extracted: Vec::new(),
        };
    }

    let mut collected = Vec::new();
    if let Err(e) = scan_zip_reader(f, out_dir, abi, 0, "", &mut collected) {
        return ApkExtractResult {
            ok: false,
            error: Some(e),
            extracted: Vec::new(),
        };
    }

    // Prefer target ABI (`arm64-v8a`) or asset binaries whenever any proxy/executable is present there.
    let has_primary_or_runnable = collected.iter().any(|e| {
        e.is_recommended || e.inspection.elf_arch == abi || e.archive_entry.contains("assets/")
    });
    if has_primary_or_runnable && collected.iter().any(|e| e.inspection.elf_arch == abi) {
        let mut kept = Vec::with_capacity(collected.len());
        for item in collected {
            if item.inspection.elf_arch != "armeabi-v7a" || item.is_recommended {
                kept.push(item);
            } else {
                let _ = std::fs::remove_file(&item.output_path);
            }
        }
        collected = kept;
    }

    collected.sort_by(|a, b| {
        b.is_recommended
            .cmp(&a.is_recommended)
            .then_with(|| kind_priority(&a.inspection.engine_kind).cmp(&kind_priority(&b.inspection.engine_kind)))
            .then_with(|| b.inspection.size_bytes.cmp(&a.inspection.size_bytes))
    });

    ApkExtractResult {
        ok: true,
        error: None,
        extracted: collected,
    }
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
struct CliFlagSpec {
    flag: String,
    short_flag: String,
    takes_value: bool,
    description: String,
}

#[derive(Debug, Serialize)]
struct ProbeCliResult {
    ok: bool,
    exit_code: i32,
    output: String,
    parsed_flags: Vec<CliFlagSpec>,
}

fn is_valid_cli_flag_token(tok: &str) -> bool {
    let trimmed = tok.trim();
    if !trimmed.starts_with('-') || trimmed.len() < 2 {
        return false;
    }
    let body = trimmed.trim_start_matches('-');
    !body.is_empty()
        && body
            .chars()
            .all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_')
}

fn parse_cli_help_flags(help_text: &str) -> Vec<CliFlagSpec> {
    let mut out: Vec<CliFlagSpec> = Vec::new();
    let lines: Vec<&str> = help_text.lines().collect();
    let mut i = 0usize;
    while i < lines.len() && out.len() < 48 {
        let trimmed = lines[i].trim();
        if !trimmed.starts_with('-') || trimmed.starts_with("---") {
            i += 1;
            continue;
        }
        let mut short_flag = String::new();
        let mut long_flag = String::new();
        let mut takes_value = false;
        let mut desc_start_idx: Option<usize> = None;

        // Split into flag-head and inline description (2+ spaces or tab separator when present)
        let (head, inline_desc) = if let Some(pos) = trimmed.find("  ") {
            (&trimmed[..pos], trimmed[pos..].trim())
        } else if let Some(pos) = trimmed.find('\t') {
            (&trimmed[..pos], trimmed[pos..].trim())
        } else {
            (trimmed, "")
        };

        for raw_tok in head.split(|c: char| c.is_whitespace() || c == ',') {
            let tok = raw_tok.trim();
            if tok.is_empty() {
                continue;
            }
            let eq_split = tok.split_once('=');
            let clean_tok = eq_split.map(|(l, _)| l).unwrap_or(tok);
            if eq_split.is_some() {
                takes_value = true;
            }
            if is_valid_cli_flag_token(clean_tok) {
                if clean_tok.starts_with("--") {
                    if long_flag.is_empty() {
                        long_flag = clean_tok.to_string();
                    }
                } else if clean_tok.len() == 2 {
                    if short_flag.is_empty() {
                        short_flag = clean_tok.to_string();
                    }
                } else if long_flag.is_empty() {
                    // Go single-dash long flag like -mode or -port
                    long_flag = clean_tok.to_string();
                }
            } else if tok.starts_with('<')
                || tok.starts_with('[')
                || matches!(
                    tok.to_ascii_lowercase().as_str(),
                    "string" | "int" | "uint" | "duration" | "float" | "port" | "path" | "host"
                )
                || (tok.len() >= 2 && tok.chars().all(|c| c.is_ascii_uppercase() || c == '_'))
            {
                takes_value = true;
            }
        }

        let primary = if !long_flag.is_empty() {
            long_flag
        } else {
            short_flag.clone()
        };
        if primary.is_empty() || primary == "-h" || primary == "--help" {
            i += 1;
            continue;
        }

        let mut description = inline_desc.to_string();
        if description.is_empty() {
            if let Some(next_line) = lines.get(i + 1) {
                let next_trimmed = next_line.trim();
                if !next_trimmed.is_empty() && !next_trimmed.starts_with('-') {
                    description = next_trimmed.to_string();
                    desc_start_idx = Some(i + 1);
                }
            }
        }
        if description.len() > 140 {
            description = truncate_utf8(&description, 140);
        }
        if !out.iter().any(|f| f.flag == primary) {
            out.push(CliFlagSpec {
                flag: primary,
                short_flag,
                takes_value,
                description,
            });
        }
        i = desc_start_idx.map(|idx| idx + 1).unwrap_or(i + 1);
    }
    out
}

fn truncate_utf8(s: &str, max_bytes: usize) -> String {
    if s.len() <= max_bytes {
        return s.to_string();
    }
    let mut end = max_bytes;
    while end > 0 && !s.is_char_boundary(end) {
        end -= 1;
    }
    s[..end].to_string()
}

fn run_help_arg(path: &Path, arg: &str) -> Result<(i32, String), String> {
    let mut child = Command::new(path)
        .arg(arg)
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .spawn()
        .map_err(|e| format!("exec failed: {e}"))?;

    let deadline = Instant::now() + Duration::from_secs(2);
    let mut exit_code = -1;
    loop {
        match child.try_wait() {
            Ok(Some(st)) => {
                exit_code = st.code().unwrap_or(-1);
                break;
            }
            Ok(None) => {
                if Instant::now() >= deadline {
                    let _ = child.kill();
                    let _ = child.wait();
                    break;
                }
                std::thread::sleep(Duration::from_millis(30));
            }
            Err(_) => {
                let _ = child.kill();
                break;
            }
        }
    }

    let mut out_text = String::new();
    if let Some(mut s) = child.stdout.take() {
        let mut buf = Vec::new();
        let _ = s.read_to_end(&mut buf);
        out_text.push_str(&String::from_utf8_lossy(&buf));
    }
    if let Some(mut s) = child.stderr.take() {
        let mut buf = Vec::new();
        let _ = s.read_to_end(&mut buf);
        if !buf.is_empty() {
            if !out_text.is_empty() {
                out_text.push('\n');
            }
            out_text.push_str(&String::from_utf8_lossy(&buf));
        }
    }
    Ok((exit_code, out_text))
}

fn probe_cli_help(path: &Path) -> ProbeCliResult {
    let (mut exit_code, mut full_text) = match run_help_arg(path, "--help") {
        Ok(res) => res,
        Err(msg) => {
            return ProbeCliResult {
                ok: false,
                exit_code: -1,
                output: msg,
                parsed_flags: Vec::new(),
            };
        }
    };

    let mut parsed_flags = parse_cli_help_flags(&full_text);
    if parsed_flags.is_empty() && (full_text.trim().is_empty() || exit_code != 0) {
        if let Ok((h_code, h_text)) = run_help_arg(path, "-h") {
            let h_flags = parse_cli_help_flags(&h_text);
            if !h_flags.is_empty() || full_text.trim().is_empty() {
                exit_code = h_code;
                full_text = h_text;
                parsed_flags = h_flags;
            }
        }
    }

    let trimmed_full = full_text.trim();
    let display_output = truncate_utf8(trimmed_full, 2500);
    ProbeCliResult {
        ok: exit_code == 0 || !trimmed_full.is_empty(),
        exit_code,
        output: display_output,
        parsed_flags,
    }
}

fn jstring_out(env: &mut JNIEnv, json: String) -> jstring {
    env.new_string(json)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_mirrly_bench_core_NativeBenchBridge_nativeInspectBinary(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jstring {
    let path_str: String = env
        .get_string(&path)
        .map(|s| s.into())
        .unwrap_or_default();
    let res = inspect_binary_file(Path::new(&path_str));
    let json = serde_json::to_string(&res).unwrap_or_else(|_| "{\"ok\":false}".to_string());
    jstring_out(&mut env, json)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_mirrly_bench_core_NativeBenchBridge_nativeExtractEnginesFromApk(
    mut env: JNIEnv,
    _class: JClass,
    apk_path: JString,
    out_dir: JString,
    abi: JString,
) -> jstring {
    let apk_str: String = env.get_string(&apk_path).map(|s| s.into()).unwrap_or_default();
    let out_str: String = env.get_string(&out_dir).map(|s| s.into()).unwrap_or_default();
    let abi_str: String = env
        .get_string(&abi)
        .map(|s| s.into())
        .unwrap_or_else(|_| "arm64-v8a".to_string());
    let res = extract_engines_from_apk(Path::new(&apk_str), Path::new(&out_str), &abi_str);
    let json = serde_json::to_string(&res).unwrap_or_else(|_| "{\"ok\":false}".to_string());
    jstring_out(&mut env, json)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_mirrly_bench_core_NativeBenchBridge_nativeReadHardwareSnapshot(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let snap = mirrlyengine::bench::metrics::capture_device_hardware_snapshot();
    let dto = HardwareSnapshotJson {
        soc_temp_c: snap.soc_temp_c,
        modem_temp_c: snap.modem_temp_c,
        pmic_temp_c: snap.pmic_temp_c,
        battery_temp_c: snap.battery_temp_c,
        avg_cpu_freq_mhz: snap.avg_cpu_freq_mhz,
        charge_counter_uah: snap.charge_counter_uah,
        battery_voltage_mv: snap.battery_voltage_mv,
        battery_level_pct: snap.battery_level_pct,
        is_charging: snap.is_charging,
    };
    let json = serde_json::to_string(&dto).unwrap_or_else(|_| "{}".to_string());
    jstring_out(&mut env, json)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_mirrly_bench_core_NativeBenchBridge_nativeGetCoreInfo(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let cores = std::thread::available_parallelism()
        .map(|n| n.get())
        .unwrap_or(4);
    let info = CoreInfoJson {
        version: env!("CARGO_PKG_VERSION").to_string(),
        os: std::env::consts::OS.to_string(),
        arch: std::env::consts::ARCH.to_string(),
        cpu_cores: cores,
        supported_modes: vec![
            "energy_survival",
            "quick",
            "ab_compare",
            "energy_soak",
            "gauntlet",
            "offline_battery",
            "full",
        ],
        supported_protos: vec!["socks5", "mtproto-live", "mtproto", "mtproto-faketls"],
    };
    let json = serde_json::to_string(&info).unwrap_or_else(|_| "{}".to_string());
    jstring_out(&mut env, json)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_mirrly_bench_core_NativeBenchBridge_nativeProbeCliHelp(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jstring {
    let path_str: String = env
        .get_string(&path)
        .map(|s| s.into())
        .unwrap_or_default();
    let res = probe_cli_help(Path::new(&path_str));
    let json = serde_json::to_string(&res).unwrap_or_else(|_| "{\"ok\":false,\"exit_code\":-1,\"output\":\"\"}".to_string());
    jstring_out(&mut env, json)
}

#[cfg(test)]
mod tests {
    use super::*;
    use zip::write::SimpleFileOptions;

    fn build_test_elf64_dynsym(symbols: &[&str], extra_rodata: &[u8]) -> Vec<u8> {
        let mut dynstr = vec![0u8];
        let mut offsets = Vec::with_capacity(symbols.len());
        for sym in symbols {
            offsets.push(dynstr.len() as u32);
            dynstr.extend_from_slice(sym.as_bytes());
            dynstr.push(0);
        }
        if !extra_rodata.is_empty() {
            dynstr.extend_from_slice(extra_rodata);
            dynstr.push(0);
        }

        let mut dynsym = vec![0u8; 24 * (1 + symbols.len())];
        for (i, off) in offsets.iter().enumerate() {
            let base = (i + 1) * 24;
            dynsym[base..base + 4].copy_from_slice(&off.to_le_bytes());
            dynsym[base + 4] = (1 << 4) | 2;
            dynsym[base + 6..base + 8].copy_from_slice(&1u16.to_le_bytes());
        }

        let ehdr_size = 64usize;
        let dynsym_off = ehdr_size;
        let dynstr_off = dynsym_off + dynsym.len();
        let shoff = (dynstr_off + dynstr.len()).max(1024);

        let mut elf = vec![0u8; shoff + 64 * 3];
        elf[0..4].copy_from_slice(b"\x7fELF");
        elf[4] = 2;
        elf[5] = 1;
        elf[16..18].copy_from_slice(&3u16.to_le_bytes());
        elf[18..20].copy_from_slice(&183u16.to_le_bytes());
        elf[40..48].copy_from_slice(&(shoff as u64).to_le_bytes());
        elf[58..60].copy_from_slice(&64u16.to_le_bytes());
        elf[60..62].copy_from_slice(&3u16.to_le_bytes());

        elf[dynsym_off..dynsym_off + dynsym.len()].copy_from_slice(&dynsym);
        elf[dynstr_off..dynstr_off + dynstr.len()].copy_from_slice(&dynstr);

        let s1 = shoff + 64;
        elf[s1 + 4..s1 + 8].copy_from_slice(&11u32.to_le_bytes());
        elf[s1 + 24..s1 + 32].copy_from_slice(&(dynsym_off as u64).to_le_bytes());
        elf[s1 + 32..s1 + 40].copy_from_slice(&(dynsym.len() as u64).to_le_bytes());
        elf[s1 + 40..s1 + 44].copy_from_slice(&2u32.to_le_bytes());
        elf[s1 + 56..s1 + 64].copy_from_slice(&24u64.to_le_bytes());

        let s2 = shoff + 128;
        elf[s2 + 4..s2 + 8].copy_from_slice(&3u32.to_le_bytes());
        elf[s2 + 24..s2 + 32].copy_from_slice(&(dynstr_off as u64).to_le_bytes());
        elf[s2 + 32..s2 + 40].copy_from_slice(&(dynstr.len() as u64).to_le_bytes());
        elf
    }

    #[test]
    fn elf64_dynsym_detects_mirrly_and_external_cffi() {
        let elf = build_test_elf64_dynsym(
            &["StartProxy", "StartEngineBenchmark", "GetEngineBenchmarkStatusJson"],
            &[],
        );

        let parsed = parse_elf_metadata(&elf, Path::new("libtest.so"));
        assert!(parsed.valid);
        assert_eq!(parsed.arch, "arm64-v8a");
        assert_eq!(parsed.kind, "shared_lib");
        assert!(parsed.cffi_exports.contains(&"StartProxy".to_string()));
        assert!(parsed.cffi_exports.contains(&"StartEngineBenchmark".to_string()));
        let insp = inspect_elf_bytes(&elf, Path::new("libtest.so"));
        assert_eq!(insp.engine_kind, "mirrly_internal");
    }

    #[test]
    fn apk_extract_blocks_traversal_and_extracts_assets_and_nested_apks() {
        let base = std::env::temp_dir().join(format!("mirrlybench_apk_test_{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&base);
        std::fs::create_dir_all(&base).unwrap();
        let apks_path = base.join("bundle.apks");
        let out_dir = base.join("out");

        // Build inner split APK containing libproxy.so and assets/mtg
        let inner_buf = {
            let mut cur = Cursor::new(Vec::new());
            let mut zip = zip::ZipWriter::new(&mut cur);
            let opts = SimpleFileOptions::default();
            zip.start_file("lib/arm64-v8a/../evil.so", opts).unwrap();
            zip.write_all(&vec![0u8; 2048]).unwrap();
            zip.start_file("lib/arm64-v8a/libffmpeg.so", opts).unwrap();
            zip.write_all(&vec![0x7f, b'E', b'L', b'F']).unwrap();
            zip.start_file("lib/arm64-v8a/libproxy.so", opts).unwrap();
            let proxy_bytes = build_test_elf64_dynsym(&["StartProxy"], &[]);
            zip.write_all(&proxy_bytes).unwrap();
            zip.start_file("assets/mtg", opts).unwrap();
            let mut mtg_bytes = vec![0u8; 2048];
            mtg_bytes[0..4].copy_from_slice(b"\x7fELF");
            mtg_bytes[4] = 2;
            mtg_bytes[5] = 1;
            mtg_bytes[16..18].copy_from_slice(&2u16.to_le_bytes());
            mtg_bytes[18..20].copy_from_slice(&183u16.to_le_bytes());
            mtg_bytes[64..74].copy_from_slice(b"simple-run");
            zip.write_all(&mtg_bytes).unwrap();
            zip.finish().unwrap();
            cur.into_inner()
        };

        {
            let file = File::create(&apks_path).unwrap();
            let mut outer = zip::ZipWriter::new(file);
            let opts = SimpleFileOptions::default();
            outer.start_file("split_config.arm64_v8a.apk", opts).unwrap();
            outer.write_all(&inner_buf).unwrap();
            outer.finish().unwrap();
        }

        let res = extract_engines_from_apk(&apks_path, &out_dir, "arm64-v8a");
        assert!(res.ok);
        assert_eq!(res.extracted.len(), 2);
        assert!(res.extracted.iter().any(|e| e.archive_entry.ends_with("assets/mtg") && e.inspection.engine_kind == "cli_elf" && e.inspection.detected_family == "mtg"));
        assert!(!base.join("evil.so").exists());
        let _ = std::fs::remove_dir_all(&base);
    }

    #[test]
    fn small_so_stub_with_pt_interp_is_not_runnable_cli() {
        let base = std::env::temp_dir().join(format!("mirrlybench_stub_test_{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&base);
        std::fs::create_dir_all(&base).unwrap();
        let stub_so = base.join("libtrampoline.so");
        let mut bytes = vec![0u8; 4096];
        bytes[0..4].copy_from_slice(b"\x7fELF");
        bytes[4] = 2; // ELF64
        bytes[5] = 1; // little endian
        bytes[16..18].copy_from_slice(&2u16.to_le_bytes()); // ET_EXEC
        bytes[18..20].copy_from_slice(&183u16.to_le_bytes()); // EM_AARCH64
        std::fs::write(&stub_so, &bytes).unwrap();
        let insp = inspect_binary_file(&stub_so);
        assert!(insp.ok);
        assert_eq!(insp.engine_kind, "other_so");
        assert!(!insp.runnable);
        let _ = std::fs::remove_dir_all(&base);
    }

    #[test]
    fn apk_extract_filters_non_proxy_libs_like_maps_python_and_uniffi() {
        let base = std::env::temp_dir().join(format!("mirrlybench_filter_test_{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&base);
        std::fs::create_dir_all(&base).unwrap();
        let apk_path = base.join("app.apk");
        let out_dir = base.join("out");

        let make_elf = |is_exec: bool, marker: &[u8]| {
            let mut b = vec![0u8; 4096];
            b[0..4].copy_from_slice(b"\x7fELF");
            b[4] = 2;
            b[5] = 1;
            b[16..18].copy_from_slice(&(if is_exec { 2u16 } else { 3u16 }).to_le_bytes());
            b[18..20].copy_from_slice(&183u16.to_le_bytes());
            let end = 128 + marker.len();
            b[128..end].copy_from_slice(marker);
            b
        };

        {
            let file = File::create(&apk_path).unwrap();
            let mut zip = zip::ZipWriter::new(file);
            let opts = SimpleFileOptions::default();
            // Non-proxy libraries that must be excluded even with "socks5"/"mtproto"/"uniffi" strings:
            zip.start_file("lib/arm64-v8a/libmaps-mobile.so", opts).unwrap();
            zip.write_all(&make_elf(false, b"JNI_OnLoad\0socks5")).unwrap();
            zip.start_file("lib/arm64-v8a/libtmessages.49.so", opts).unwrap();
            zip.write_all(&make_elf(false, b"JNI_OnLoad\0uniffi\0mtproto")).unwrap();
            zip.start_file("lib/arm64-v8a/libpython3.11.so", opts).unwrap();
            zip.write_all(&make_elf(false, b"Py_Initialize")).unwrap();
            zip.start_file("lib/arm64-v8a/libtwidget.so", opts).unwrap();
            zip.write_all(&make_elf(false, b"JNI_OnLoad")).unwrap();
            zip.start_file("lib/arm64-v8a/libotherhelper.so", opts).unwrap();
            zip.write_all(&make_elf(false, b"socks5")).unwrap();
            // Genuine proxy libraries that must be kept:
            zip.start_file("lib/arm64-v8a/libmirrlyengine.so", opts).unwrap();
            zip.write_all(&make_elf(false, b"StartProxy\0GetMtprotoListenPort\0mirrlyengine")).unwrap();
            zip.start_file("lib/arm64-v8a/libbyedpi.so", opts).unwrap();
            zip.write_all(&make_elf(true, b"byedpi\0ciadpi")).unwrap();
            zip.finish().unwrap();
        }

        let res = extract_engines_from_apk(&apk_path, &out_dir, "arm64-v8a");
        assert!(res.ok);
        let names: Vec<&str> = res
            .extracted
            .iter()
            .map(|e| e.archive_entry.as_str())
            .collect();
        assert_eq!(names.len(), 2, "unexpected extracted entries: {names:?}");
        assert!(names.contains(&"lib/arm64-v8a/libmirrlyengine.so"));
        assert!(names.contains(&"lib/arm64-v8a/libbyedpi.so"));
        assert!(!out_dir.join("libmaps-mobile.so").exists());
        assert!(!out_dir.join("libotherhelper.so").exists());
        let _ = std::fs::remove_dir_all(&base);
    }

    #[test]
    fn provenance_identifies_mirrly_amurcanov_alexingin_and_go_rs_origins() {
        let base = std::env::temp_dir().join(format!("mirrlybench_prov_test_{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&base);
        std::fs::create_dir_all(&base).unwrap();

        let make_elf = |marker: &[u8]| {
            let mut b = vec![0u8; 4096];
            b[0..4].copy_from_slice(b"\x7fELF");
            b[4] = 2;
            b[5] = 1;
            b[16..18].copy_from_slice(&3u16.to_le_bytes());
            b[18..20].copy_from_slice(&183u16.to_le_bytes());
            let end = 128 + marker.len();
            b[128..end].copy_from_slice(marker);
            b
        };

        let mirrly_path = base.join("libmirrlyengine.so");
        std::fs::write(
            &mirrly_path,
            make_elf(b"mirrlyengine\0Flowseal/tg-ws-proxy\0rustc version 1.90.0"),
        )
        .unwrap();
        let mirrly_insp = inspect_binary_file(&mirrly_path);
        assert_eq!(mirrly_insp.origin_author, "MirrlyDev");
        assert_eq!(mirrly_insp.origin_project, "mirrlyengine");
        assert_eq!(mirrly_insp.upstream_heritage, "Flowseal/tg-ws-proxy");
        assert_eq!(mirrly_insp.compiler_info, "rustc 1.90.0");
        assert!(!mirrly_insp.lineage_signature.is_empty());

        let amurcanov_path = base.join("libcustom_v123.so");
        std::fs::write(
            &amurcanov_path,
            make_elf(b"tg-ws-proxy-android\0tgwsproxy-rt\0cfproxy-domains.txt\0rustc version 1.95.0"),
        )
        .unwrap();
        let am_insp = inspect_binary_file(&amurcanov_path);
        assert_eq!(am_insp.origin_author, "amurcanov");
        assert_eq!(am_insp.origin_project, "tg-ws-proxy-android");
        assert_eq!(am_insp.origin_version, "123");
        assert_eq!(am_insp.upstream_heritage, "Flowseal/tg-ws-proxy");

        let alex_path = base.join("libalexingin.so");
        std::fs::write(
            &alex_path,
            make_elf(b"tg-ws-proxy CF: \0cfproxy-domains.txt\0rustc version 1.100.0"),
        )
        .unwrap();
        let alex_insp = inspect_binary_file(&alex_path);
        assert_eq!(alex_insp.origin_author, "alexingin");
        assert_eq!(alex_insp.compiler_info, "rustc 1.100.0");

        let rs_path = base.join("tg-ws-proxy-rs");
        std::fs::write(
            &rs_path,
            make_elf(b"Telegram MTProto WS Bridge Proxy (tg-ws-proxy-rs v2.8.2)\0tg_ws_proxy_rs\0Flowseal/tg-ws-proxy"),
        )
        .unwrap();
        let rs_insp = inspect_binary_file(&rs_path);
        assert_eq!(rs_insp.origin_author, "valnesfjord");
        assert_eq!(rs_insp.origin_project, "tg-ws-proxy-rs");
        assert_eq!(rs_insp.origin_version, "2.8.2");

        let go_path = base.join("tg-ws-proxy-go");
        std::fs::write(
            &go_path,
            make_elf(b"go1.24.1\0tg-ws-proxy/internal/socks5\0tg-ws-proxy multipath"),
        )
        .unwrap();
        let go_insp = inspect_binary_file(&go_path);
        assert_eq!(go_insp.origin_author, "tg-ws-proxy-go");
        assert_eq!(go_insp.compiler_info, "go1.24.1");

        // Verify lineage_signature stays identical across recompiled builds with different compiler versions/bytes
        let amurcanov_recomp = base.join("librenamed.so");
        std::fs::write(
            &amurcanov_recomp,
            make_elf(b"tgwsproxy-rt\0cfproxy-domains.txt\0rustc version 1.98.0"),
        )
        .unwrap();
        let am_recomp_insp = inspect_binary_file(&amurcanov_recomp);
        assert_ne!(am_insp.sha256, am_recomp_insp.sha256);
        assert_eq!(am_insp.lineage_signature, am_recomp_insp.lineage_signature);

        let _ = std::fs::remove_dir_all(&base);
    }

    #[test]
    fn elf_inspection_extracts_all_settings_exports_and_capabilities() {
        let elf = build_test_elf64_dynsym(
            &[
                "StartProxy",
                "GetEngineSettingsSchemaJson",
                "ApplyEngineSettingsJson",
                "SetAutoPilotMode",
                "SetCustomWindowSize",
                "Java_com_example_Helper_init",
                "__cxa_finalize",
            ],
            &[],
        );
        let insp = inspect_elf_bytes(&elf, Path::new("libcustom.so"));
        assert!(insp.supports_settings_json);
        assert!(insp.supports_autopilot);
        assert!(insp.all_settings_exports.contains(&"SetCustomWindowSize".to_string()));
        assert!(insp.all_settings_exports.contains(&"SetAutoPilotMode".to_string()));
        assert!(!insp.all_settings_exports.iter().any(|s| s.starts_with("Java_")));
        assert!(!insp.all_settings_exports.iter().any(|s| s.starts_with("__")));
    }

    #[test]
    fn cli_help_parser_handles_rust_clap_and_go_flag_outputs() {
        let help = "\
USAGE: tg-ws-proxy [OPTIONS]
  -h, --help                Print help
  -q, --quiet               Suppress logs
  -p, --port <PORT>         Local listen port
  -w, --workers <NUM>       Worker threads count
  -mode string
    \tProxy mode socks5 or mtproto
  -tls-split                Enable TLS ClientHello split
";
        let flags = parse_cli_help_flags(help);
        assert!(flags.iter().all(|f| f.flag != "--help" && f.flag != "-h"));
        let quiet = flags.iter().find(|f| f.flag == "--quiet").unwrap();
        assert_eq!(quiet.short_flag, "-q");
        assert!(!quiet.takes_value);
        let port = flags.iter().find(|f| f.flag == "--port").unwrap();
        assert!(port.takes_value);
        let mode = flags.iter().find(|f| f.flag == "-mode").unwrap();
        assert!(mode.takes_value);
        assert!(mode.description.contains("Proxy mode"));
        let tls_split = flags.iter().find(|f| f.flag == "-tls-split").unwrap();
        assert!(!tls_split.takes_value);
    }

    #[test]
    fn truncate_utf8_handles_multibyte_boundaries_and_late_flags() {
        let cyrillic = "Потоки ".repeat(450); // ~5400 bytes of 2-byte UTF-8 chars
        let cut = truncate_utf8(&cyrillic, 2500);
        assert!(cut.len() <= 2500);
        assert!(std::str::from_utf8(cut.as_bytes()).is_ok());

        let long_help = format!("{cyrillic}\n  --late-flag <NUM>  Parsed past 2500 bytes\n");
        let late_flags = parse_cli_help_flags(&long_help);
        let late = late_flags.iter().find(|f| f.flag == "--late-flag").expect("flag past 2500 bytes");
        assert!(late.takes_value);
    }
}
