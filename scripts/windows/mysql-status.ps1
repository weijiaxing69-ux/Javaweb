$mysqlHome = if ($env:SENZHI_MYSQL_HOME) {
    $env:SENZHI_MYSQL_HOME
} else {
    'D:\senzhi-tools\mysql-8\dist\mysql-8.0.45-winx64'
}
$mysqlAdmin = Join-Path $mysqlHome 'bin\mysqladmin.exe'
$listener = Get-NetTCPConnection -LocalPort 3306 -State Listen -ErrorAction SilentlyContinue

if (-not $listener) {
    Write-Host 'MySQL is not running: no listener on port 3306.'
    exit 1
}

$oldPassword = $env:MYSQL_PWD
try {
    $env:MYSQL_PWD = if ($env:SENZHI_DB_PASSWORD) { $env:SENZHI_DB_PASSWORD } else { '123456' }
    & $mysqlAdmin --protocol=TCP --host=127.0.0.1 --port=3306 --user=root ping
    if ($LASTEXITCODE -ne 0) {
        throw 'MySQL is listening, but the database connection failed.'
    }
    Write-Host "MySQL is running. PID=$($listener.OwningProcess), port=3306."
} finally {
    $env:MYSQL_PWD = $oldPassword
}
