$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$pidFile = Join-Path $projectRoot 'runtime\mobile-backend\backend.pid'
if (!(Test-Path -LiteralPath $pidFile)) { Write-Host 'No mobile backend PID recorded.'; return }
$backendPid = [int](Get-Content -LiteralPath $pidFile)
$process = Get-CimInstance Win32_Process -Filter "ProcessId = $backendPid"
if (!$process) { Remove-Item -LiteralPath $pidFile; Write-Host 'Mobile backend is already stopped.'; return }
$expectedWar = Join-Path $projectRoot 'desktop\resources\backend\backend.war'
if ($process.Name -ne 'java.exe' -or !$process.CommandLine.Contains($expectedWar) -or !$process.CommandLine.Contains('--server.address=0.0.0.0')) { throw 'Recorded PID belongs to a different process. Refusing to stop it.' }
Stop-Process -Id $backendPid
Remove-Item -LiteralPath $pidFile
Write-Host 'Mobile backend stopped.'
