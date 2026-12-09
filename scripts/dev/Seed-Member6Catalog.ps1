$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Use-DevTools.ps1')

$mysql = Join-Path $SenzhiDevTools.MySqlBase 'bin/mysql.exe'
$migrationFile = Join-Path $SenzhiProjectRoot 'database/migrations/2026-12-06-project-member.sql'
$workAreaMigrationFile = Join-Path $SenzhiProjectRoot 'database/migrations/2026-12-07-work-area-coordinate.sql'
$seedFile = Join-Path $SenzhiProjectRoot 'database/seeds/member6-demo-catalog.sql'
if (-not (Test-Path -LiteralPath $mysql)) { throw '本地 MySQL 客户端不存在。' }
if (-not (Test-Path -LiteralPath $migrationFile)) { throw '项目成员关系迁移脚本不存在。' }
if (-not (Test-Path -LiteralPath $workAreaMigrationFile)) { throw '作业区坐标与版本迁移脚本不存在。' }
if (-not (Test-Path -LiteralPath $seedFile)) { throw '演示目录数据脚本不存在。' }

$connectionArguments = @(
    ('--defaults-extra-file=' + $SenzhiDevTools.MySqlClientConfig),
    '--host=127.0.0.1',
    ('--port=' + $SenzhiDevTools.DatabasePort),
    ('--database=' + $SenzhiDevTools.DatabaseName),
    '--default-character-set=utf8mb4',
    '--batch'
)
Push-Location $SenzhiProjectRoot
try {
    & $mysql @connectionArguments '--execute=source database/migrations/2026-12-06-project-member.sql'
    if ($LASTEXITCODE -ne 0) { throw '项目成员关系数据库升级失败。' }
    & $mysql @connectionArguments '--execute=source database/migrations/2026-12-07-work-area-coordinate.sql'
    if ($LASTEXITCODE -ne 0) { throw '作业区坐标与版本数据库升级失败。' }
    & $mysql @connectionArguments '--execute=source database/seeds/member6-demo-catalog.sql'
} finally {
    Pop-Location
}
if ($LASTEXITCODE -ne 0) { throw '演示目录数据写入失败。' }
Write-Output '本地演示目录数据已写入。'
