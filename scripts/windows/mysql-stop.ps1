$ErrorActionPreference = 'Stop'

$mysqlHome = if ($env:SENZHI_MYSQL_HOME) {
    $env:SENZHI_MYSQL_HOME
} else {
    'D:\senzhi-tools\mysql-8\dist\mysql-8.0.45-winx64'
}
$mysqlAdmin = Join-Path $mysqlHome 'bin\mysqladmin.exe'
$oldPassword = $env:MYSQL_PWD
try {
    $env:MYSQL_PWD = if ($env:SENZHI_DB_PASSWORD) { $env:SENZHI_DB_PASSWORD } else { '123456' }
    & $mysqlAdmin --protocol=TCP --host=127.0.0.1 --port=3306 --user=root shutdown
    if ($LASTEXITCODE -ne 0) {
        throw 'Failed to stop MySQL.'
    }
    Write-Host 'MySQL stopped.'
} finally {
    $env:MYSQL_PWD = $oldPassword
}
