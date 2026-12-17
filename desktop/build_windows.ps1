$ErrorActionPreference = "Stop"

& "C:\Program Files (x86)\Microsoft Visual Studio\2022\BuildTools\Common7\Tools\Launch-VsDevShell.ps1" -Arch amd64 -SkipAutomaticLocation

$desktopDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Push-Location $desktopDir
try {
    cargo build --release --bin mirrlybench
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    $exePath = Join-Path $desktopDir "target\release\mirrlybench.exe"
    if (-not (Test-Path $exePath)) {
        throw "Expected binary not found at $exePath"
    }
    $size = (Get-Item $exePath).Length
    $sha = (Get-FileHash -Algorithm SHA256 $exePath).Hash.ToLowerInvariant()
    Write-Host ("Built mirrlybench.exe: {0} bytes | SHA-256: {1}" -f $size, $sha)
} finally {
    Pop-Location
}
