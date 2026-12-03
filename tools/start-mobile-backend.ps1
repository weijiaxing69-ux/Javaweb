param([int]$Port = 18080)
$ErrorActionPreference = 'Stop'
if ($Port -lt 1024 -or $Port -gt 65535) { throw 'Port must be 1024..65535' }
$projectRoot = Split-Path $PSScriptRoot -Parent
$javaExe = Join-Path $projectRoot 'desktop\resources\jre\bin\java.exe'
$backendWar = Join-Path $projectRoot 'desktop\resources\backend\backend.war'
if (!(Test-Path -LiteralPath $javaExe) -or !(Test-Path -LiteralPath $backendWar)) { throw 'Missing desktop backend resources. Run npm run prepare:resources in desktop first.' }
$listener = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue
if ($listener) { throw "Port $Port is already occupied. Verify the existing service before starting another." }
$logDir = Join-Path $projectRoot 'runtime\mobile-backend'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$arguments = @('-jar', ('"' + $backendWar + '"'), '--spring.profiles.active=desktop', '--server.address=0.0.0.0', "--server.port=$Port")
$process = Start-Process -FilePath $javaExe -ArgumentList $arguments -WorkingDirectory $projectRoot -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $logDir 'stdout.log') -RedirectStandardError (Join-Path $logDir 'stderr.log')
$process.Id | Set-Content (Join-Path $logDir 'backend.pid')
Write-Host "Mobile backend started (PID $($process.Id)); logs: $logDir"
Write-Host "Local: http://127.0.0.1:$Port/api/fieldwork/status"
Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -ne '127.0.0.1' -and $_.AddressState -eq 'Preferred' } | ForEach-Object { Write-Host "Phone server address: http://$($_.IPAddress):$Port (choose the adapter on the same network as the phone)" }
