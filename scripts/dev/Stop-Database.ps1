. (Join-Path $PSScriptRoot 'Use-DevTools.ps1')
$listen = Get-NetTCPConnection -State Listen -LocalPort $SenzhiDevTools.DatabasePort -ErrorAction SilentlyContinue
if (-not $listen) { Write-Output 'Development MySQL is already stopped.'; exit 0 }
$serverProcess = Get-CimInstance Win32_Process -Filter ('ProcessId=' + ($listen | Select-Object -First 1).OwningProcess)
if (-not (Test-SenzhiDatabaseProcess $serverProcess)) {
    throw 'Refusing to stop a process that does not match this development instance.'
}
& (Join-Path $SenzhiDevTools.MySqlBase 'bin/mysqladmin.exe') ('--defaults-extra-file=' + $SenzhiDevTools.MySqlClientConfig) shutdown
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$deadline = (Get-Date).AddSeconds(20)
while (Get-NetTCPConnection -State Listen -LocalPort $SenzhiDevTools.DatabasePort -ErrorAction SilentlyContinue) {
    if ((Get-Date) -ge $deadline) { throw 'Development MySQL did not stop within 20 seconds.' }
    Start-Sleep -Milliseconds 200
}
Write-Output 'Development MySQL stopped.'
