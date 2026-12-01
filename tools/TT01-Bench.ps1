param(
    [ValidateSet('Install','Collect')][string]$Mode='Install',
    [string]$Serial=''
)
$ErrorActionPreference='Stop'
$adb=(Get-Command adb.exe -ErrorAction Stop).Source
& $adb devices -l
if($LASTEXITCODE -ne 0){throw 'adb devices failed'}
if(!$Serial){$Serial=Read-Host 'Enter the exact TT01 serial from the list'}
if($Serial -notmatch '^[A-Za-z0-9_.:\-\[\]]+$'){throw 'Invalid serial'}
$state=(& $adb -s $Serial get-state 2>&1 | Out-String).Trim()
if($LASTEXITCODE -ne 0 -or $state -ne 'device'){throw 'TT01 not authorized/connected'}
if($Mode -eq 'Install'){
    $apk=Join-Path $PSScriptRoot 'TT01_Base_v0.3.7.apk'
    $expected='e564217f4242e3645bea44f668f9f0f108278f285be5944cec306f181bb9c1aa'
    if((Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash -ne $expected){throw 'APK SHA256 mismatch'}
    & $adb -s $Serial shell getprop ro.build.version.sdk
    & $adb -s $Serial shell getprop ro.product.cpu.abilist
    if((Read-Host 'Disconnect radio, inhibit TX. Type INSTALL to install/replace') -cne 'INSTALL'){return}
    & $adb -s $Serial install -r $apk
    if($LASTEXITCODE -ne 0){throw 'Install failed. Do NOT uninstall or erase data. Check signature and version.'}
    & $adb -s $Serial shell am start -n jp.tlab.tt01/.DashboardActivity
    if($LASTEXITCODE -ne 0){throw 'Launch failed; inspect device'}
    Write-Host 'Install command completed. Verify GUI and automatic logs on device.'
}else{
    $dir=Join-Path $PSScriptRoot ('TT01_Journal_'+(Get-Date -Format 'yyyyMMdd_HHmmss_fff'))
    New-Item -ItemType Directory -Path $dir | Out-Null
    $count=0
    foreach($n in 3,2,1,0){
        $file=Join-Path $dir "journal-$n.txt"
        $psi=New-Object System.Diagnostics.ProcessStartInfo
        $psi.FileName=$adb
        $psi.Arguments="-s $Serial exec-out run-as jp.tlab.tt01 cat files/dev-journal/journal-$n.txt"
        $psi.UseShellExecute=$false
        $psi.RedirectStandardOutput=$true
        $psi.RedirectStandardError=$true
        $p=[System.Diagnostics.Process]::Start($psi)
        try{
            $err=$p.StandardError.ReadToEndAsync()
            $out=[System.IO.File]::Create($file)
            try{$p.StandardOutput.BaseStream.CopyTo($out)}finally{$out.Dispose()}
            $p.WaitForExit()
            if($p.ExitCode -ne 0 -or $err.Result.Trim() -ne '' -or (Get-Item -LiteralPath $file).Length -eq 0){
                Remove-Item -LiteralPath $file -Force
                Write-Host "journal-$n unavailable"
            }else{$count++}
        }finally{$p.Dispose()}
    }
    if($count -eq 0){throw 'No journal recovered. Check debug APK, run-as support, and USB/ADB access.'}
    $zip=$dir+'.zip'
    Compress-Archive -Path (Join-Path $dir 'journal-*.txt') -DestinationPath $zip
    Write-Host "Recovered $count journal files: $zip"
    Write-Host 'Review before sharing. Live rotation may produce gaps/duplicates. No raw logcat or credentials collected.'
}
