$ErrorActionPreference = "Stop"

& "C:\Program Files (x86)\Microsoft Visual Studio\2022\BuildTools\Common7\Tools\Launch-VsDevShell.ps1" -Arch amd64 -SkipAutomaticLocation

# Clear RUSTFLAGS / CARGO_ENCODED_RUSTFLAGS so .cargo/config.toml (16 KiB align + build-id) takes effect.
Remove-Item Env:RUSTFLAGS -ErrorAction SilentlyContinue
Remove-Item Env:CARGO_ENCODED_RUSTFLAGS -ErrorAction SilentlyContinue

if (-not $env:ANDROID_NDK_HOME -or -not (Test-Path $env:ANDROID_NDK_HOME)) {
    $preferredNdk = Join-Path $env:LOCALAPPDATA "Android\Sdk\ndk\28.2.13676358"
    if (Test-Path $preferredNdk) {
        $env:ANDROID_NDK_HOME = $preferredNdk
    } else {
        $latestNdk = Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk\ndk" -Directory | Sort-Object Name | Select-Object -Last 1
        if ($latestNdk) { $env:ANDROID_NDK_HOME = $latestNdk.FullName }
    }
}

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$engineDir = Resolve-Path (Join-Path $root "..\mirrlyengine")
$desktopDir = Join-Path $root "desktop"
$jniOut = Join-Path $root "app\src\main\jniLibs\arm64-v8a"
New-Item -ItemType Directory -Force -Path $jniOut | Out-Null

$ndkBin = Join-Path $env:ANDROID_NDK_HOME "toolchains\llvm\prebuilt\windows-x86_64\bin"
$llvmStrip = Join-Path $ndkBin "llvm-strip.exe"
$llvmReadelf = Join-Path $ndkBin "llvm-readelf.exe"

Write-Host "=== [1/3] Building mirrlybench_jni (arm64-v8a) ==="
Push-Location (Join-Path $root "rust")
cargo ndk -t arm64-v8a -P 26 build --release
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$jniSo = "target\aarch64-linux-android\release\libmirrlybench_jni.so"
Copy-Item $jniSo (Join-Path $jniOut "libmirrlybench_jni.so") -Force
Pop-Location

Write-Host "=== [2/3] Building mirrlybench CLI runner from desktop/ (arm64-v8a) ==="
Push-Location $desktopDir
cargo ndk -t arm64-v8a -P 26 build --release --bin mirrlybench
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$cliBin = "target\aarch64-linux-android\release\mirrlybench"
Copy-Item $cliBin (Join-Path $jniOut "libmirrlybench_cli.so") -Force
Pop-Location

Write-Host "=== [2.5/3] Building canonical libmirrlyengine.so (arm64-v8a) ==="
Push-Location $engineDir
cargo ndk -t arm64-v8a -P 26 build --locked --release --no-default-features --lib
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$engSo = "target\aarch64-linux-android\release\libmirrlyengine.so"
Copy-Item $engSo (Join-Path $jniOut "libmirrlyengine.so") -Force
Pop-Location

if (Test-Path $llvmStrip) {
    & $llvmStrip --strip-unneeded (Join-Path $jniOut "libmirrlybench_jni.so")
    & $llvmStrip --strip-unneeded (Join-Path $jniOut "libmirrlybench_cli.so")
    & $llvmStrip --strip-unneeded (Join-Path $jniOut "libmirrlyengine.so")
}

Write-Host "=== [3/3] Verifying 16 KiB ELF alignment & Build-ID ==="
foreach ($name in @("libmirrlybench_jni.so", "libmirrlybench_cli.so", "libmirrlyengine.so")) {
    $p = Join-Path $jniOut $name
    $sz = (Get-Item $p).Length
    Write-Host ("{0}: {1} bytes" -f $name, $sz)
    if (Test-Path $llvmReadelf) {
        $phdrs = & $llvmReadelf -lW $p
        $alignLines = $phdrs | Select-String "LOAD" -Context 0,1
        $alignLines | ForEach-Object { Write-Host $_.ToString() }
        $notes = & $llvmReadelf -n $p | Select-String "Build ID"
        Write-Host ($notes -join "; ")
    }
}
