# Portable Node.js: China mirror first, checksum verified, nothing installed system-wide
$ErrorActionPreference = 'Stop'; $ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$run = Join-Path $PSScriptRoot '.runtime'; New-Item -ItemType Directory -Force $run | Out-Null
$arch = if ($env:PROCESSOR_ARCHITECTURE -eq 'ARM64') { 'arm64' } else { 'x64' }
$bases = if ($env:NODE_URL) { @($env:NODE_URL) } else { @('https://registry.npmmirror.com/-/binary/node/latest-v22.x/', 'https://nodejs.org/dist/latest-v22.x/') }
foreach ($b in $bases) {
  try {
    Write-Host "Downloading Node.js from $b"
    $sums = Join-Path $run 'sums.txt'; Invoke-WebRequest -UseBasicParsing ($b + 'SHASUMS256.txt') -OutFile $sums
    $line = Get-Content $sums | Where-Object { $_ -match "node-v[\d.]+-win-$arch\.zip$" } | Select-Object -First 1
    $sha, $name = $line -split '\s+'; $zip = Join-Path $run $name
    Invoke-WebRequest -UseBasicParsing ($b + $name) -OutFile $zip
    $h = [Security.Cryptography.SHA256]::Create(); $f = [IO.File]::OpenRead($zip)
    try { $got = ([BitConverter]::ToString($h.ComputeHash($f)) -replace '-', '').ToLower() } finally { $f.Close() }
    if ($got -ne $sha) { Remove-Item $zip -Force; throw 'checksum mismatch' }
    & "$env:SystemRoot\System32\tar.exe" -xf $zip -C $run; if ($LASTEXITCODE) { throw 'unzip failed' }
    $dir = Join-Path $run 'node'; if (Test-Path $dir) { Remove-Item $dir -Recurse -Force }
    Rename-Item (Join-Path $run ($name -replace '\.zip$', '')) 'node'; Remove-Item $zip, $sums -Force; exit 0
  } catch { Write-Host "Failed: $($_.Exception.Message)" }
}
Write-Host 'Please install Node.js 18+ yourself: https://nodejs.org or https://npmmirror.com/mirrors/node'; exit 1
