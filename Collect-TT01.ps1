# TT01 WebTRX Gateway v0.0.1 - read-only device diagnostics
# Compatible target: Windows PowerShell 5.1 / PowerShell 7
param(
    [string]$Serial,
    [string]$Adb = 'adb',
    [ValidateSet('baseline','radio')][string]$Stage = 'baseline'
)
$ErrorActionPreference = 'Stop'
$adbCommand = Get-Command $Adb -CommandType Application -ErrorAction Stop
$adbExe = $adbCommand.Source
$devices = @(& $adbExe devices)
if ($LASTEXITCODE -ne 0) { throw 'adb devices failed.' }
$ready = @($devices | ForEach-Object { if ($_ -match '^([^\s]+)\s+device\s*$') { $Matches[1] } })
if (-not $Serial) {
    if ($ready.Count -ne 1) { throw 'Connect/authorize exactly one device or specify -Serial. Run adb devices first.' }
    $Serial = $ready[0]
}
if ($ready -notcontains $Serial) { throw 'Selected device is not authorized or not connected.' }
$stamp = Get-Date -Format 'yyyyMMdd_HHmmss_fff'
$dir = Join-Path $PSScriptRoot 'logs'
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$log = Join-Path $dir "TT01_${Stage}_${stamp}.txt"
$encoding = New-Object System.Text.UTF8Encoding($true)
$writer = New-Object System.IO.StreamWriter($log,$false,$encoding)
function Collect([string]$Command) {
    $writer.WriteLine("`r`n===== adb shell $Command =====")
    Write-Host "Collecting: $Command"
    # Preserve stderr and exit codes without aborting on permission errors.
    $ErrorActionPreference = 'Continue'
    $output = @(& $adbExe -s $Serial shell $Command 2>&1)
    $code = $LASTEXITCODE
    foreach ($line in $output) { $writer.WriteLine([string]$line) }
    $writer.WriteLine("[exit=$code]")
    $writer.Flush()
}
try {
    $writer.WriteLine("TT01 WebTRX Gateway v0.0.1 | $Stage | $(Get-Date -Format o)")
    $writer.WriteLine(((& $adbExe version) -join "`r`n"))
    $commands = @(
        'getprop ro.product.model', 'getprop ro.product.manufacturer',
        'getprop ro.board.platform', 'getprop ro.build.version.release',
        'getprop ro.build.version.sdk', 'getprop ro.build.version.security_patch',
        'getprop ro.build.fingerprint', 'getprop ro.product.cpu.abi',
        'getprop ro.product.cpu.abilist', 'getprop ro.product.cpu.abilist32',
        'getprop ro.product.cpu.abilist64', 'getprop ro.zygote',
        'uname -a', 'uname -m', 'cat /proc/cpuinfo', 'cat /proc/version',
        'cat /proc/meminfo', 'df -h /data', 'id', 'getenforce',
        'pm list features', 'dumpsys usb', 'dumpsys audio',
        'dumpsys media.audio_policy', 'dumpsys media.audio_flinger',
        'ls -l /dev/bus/usb', 'ls -l /dev/snd', 'ls -l /dev/ttyUSB* /dev/ttyACM*',
        'cat /proc/asound/cards', 'cat /proc/asound/pcm',
        'ls -l /sys/bus/usb/devices',
        'for d in /sys/bus/usb/devices/*; do if [ -r "$d/idVendor" ]; then echo "$d"; cat "$d/idVendor" "$d/idProduct"; fi; done'
    )
    foreach ($cmd in $commands) { Collect $cmd }
} finally { $writer.Dispose() }
Write-Host "Saved: $log"
Write-Host 'Review logs for private identifiers before sharing. No radio commands were sent.'
