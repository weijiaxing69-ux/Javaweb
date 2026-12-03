. (Join-Path $PSScriptRoot 'Use-DevTools.ps1')
$listen = Get-NetTCPConnection -State Listen -LocalPort $SenzhiDevTools.DatabasePort -ErrorAction SilentlyContinue
if ($listen) {
    $serverProcess = Get-CimInstance Win32_Process -Filter ('ProcessId=' + ($listen | Select-Object -First 1).OwningProcess)
    if (-not (Test-SenzhiDatabaseProcess $serverProcess)) {
        throw 'Database port is occupied by a different process.'
    }
    Write-Output ('Development MySQL is already running on port ' + $SenzhiDevTools.DatabasePort)
    exit 0
}
$server = Join-Path $SenzhiDevTools.MySqlBase 'bin/mysqld.exe'
$process = Start-Process -FilePath $server -ArgumentList ('"--defaults-file=' + $SenzhiDevTools.MySqlConfig + '"') -WindowStyle Hidden -PassThru
$deadline = (Get-Date).AddSeconds(20)
do {
    $listen = Get-NetTCPConnection -State Listen -LocalPort $SenzhiDevTools.DatabasePort -ErrorAction SilentlyContinue
    if ($listen) {
        $serverProcess = Get-CimInstance Win32_Process -Filter ('ProcessId=' + ($listen | Select-Object -First 1).OwningProcess)
        if (-not (Test-SenzhiDatabaseProcess $serverProcess)) { throw 'Database port was taken by another process.' }
        Write-Output ('Development MySQL is ready on port ' + $SenzhiDevTools.DatabasePort)
        exit 0
    }
    Start-Sleep -Milliseconds 200
} while ((Get-Date) -lt $deadline)
throw 'Development MySQL did not become ready within 20 seconds. Check its local error log.'
