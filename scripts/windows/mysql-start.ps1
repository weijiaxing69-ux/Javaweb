$ErrorActionPreference = 'Stop'

$mysqlHome = if ($env:SENZHI_MYSQL_HOME) {
    $env:SENZHI_MYSQL_HOME
} else {
    'D:\senzhi-tools\mysql-8\dist\mysql-8.0.45-winx64'
}
$mysqlRoot = Split-Path (Split-Path $mysqlHome -Parent) -Parent
$runtime = Join-Path $mysqlRoot 'runtime'
$dataDir = Join-Path $mysqlRoot 'data'
$mysqld = Join-Path $mysqlHome 'bin\mysqld.exe'

if (-not (Test-Path -LiteralPath $mysqld)) {
    throw "mysqld not found: $mysqld"
}
if (Get-NetTCPConnection -LocalPort 3306 -State Listen -ErrorAction SilentlyContinue) {
    Write-Host 'MySQL is already running on port 3306.'
    exit 0
}

New-Item -ItemType Directory -Path $runtime -Force | Out-Null
$arguments = @(
    '--no-defaults',
    "--basedir=$mysqlHome",
    "--datadir=$dataDir",
    '--port=3306',
    '--bind-address=127.0.0.1',
    '--mysqlx=0',
    '--character-set-server=utf8mb4',
    '--collation-server=utf8mb4_unicode_ci',
    "--pid-file=$runtime\mysql.pid",
    "--log-error=$runtime\mysql-error.log"
)
$process = Start-Process -FilePath $mysqld -ArgumentList $arguments `
    -WorkingDirectory $mysqlHome -WindowStyle Hidden -PassThru
[System.IO.File]::WriteAllText("$runtime\launcher.pid", [string]$process.Id)

for ($attempt = 0; $attempt -lt 20; $attempt++) {
    Start-Sleep -Milliseconds 500
    if (Get-NetTCPConnection -LocalPort 3306 -State Listen -ErrorAction SilentlyContinue) {
        Write-Host "MySQL started. PID=$($process.Id), port=3306."
        exit 0
    }
    if ($process.HasExited) {
        throw "MySQL failed to start. See $runtime\mysql-error.log"
    }
}
throw 'MySQL startup timed out. See runtime/mysql-error.log'
