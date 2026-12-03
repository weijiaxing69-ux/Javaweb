$ErrorActionPreference = 'Stop'
$SenzhiProjectRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$localToolsFile = Join-Path $SenzhiProjectRoot 'runtime/dev-tools.local.json'
if (-not (Test-Path -LiteralPath $localToolsFile)) {
    throw 'Missing runtime/dev-tools.local.json. See docs/execution/stage-1.md.'
}
$SenzhiDevTools = Get-Content -LiteralPath $localToolsFile -Raw -Encoding UTF8 | ConvertFrom-Json
$SenzhiMavenOptions = @()
if ($SenzhiDevTools.MavenSettings -and (Test-Path -LiteralPath $SenzhiDevTools.MavenSettings)) {
    $SenzhiMavenOptions = @('-s', $SenzhiDevTools.MavenSettings)
}
foreach ($file in @((Join-Path $SenzhiDevTools.JavaHome 'bin/java.exe'),
        $SenzhiDevTools.MavenCommand, $SenzhiDevTools.NodeExecutable)) {
    if (-not (Test-Path -LiteralPath $file)) { throw ('Tool does not exist: ' + $file) }
}
$env:JAVA_HOME = $SenzhiDevTools.JavaHome
$env:Path = (Join-Path $SenzhiDevTools.JavaHome 'bin') + ';' +
    (Split-Path $SenzhiDevTools.MavenCommand) + ';' +
    (Split-Path $SenzhiDevTools.NodeExecutable) + ';' + $env:Path

function Test-SenzhiDatabaseProcess($process) {
    if ($null -eq $process -or [string]::IsNullOrEmpty($process.CommandLine)) { return $false }
    $command = $process.CommandLine.Replace('\', '/')
    $config = $SenzhiDevTools.MySqlConfig.Replace('\', '/')
    $expectedBinary = (Join-Path $SenzhiDevTools.MySqlBase 'bin/mysqld.exe').Replace('\', '/')
    return $command.IndexOf($config, [StringComparison]::OrdinalIgnoreCase) -ge 0 -and
        [string]::Equals($process.ExecutablePath.Replace('\', '/'), $expectedBinary, [StringComparison]::OrdinalIgnoreCase)
}
