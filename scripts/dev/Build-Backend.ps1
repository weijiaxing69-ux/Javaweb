param([switch]$SkipTests, [switch]$DatabaseChecks)
. (Join-Path $PSScriptRoot 'Use-DevTools.ps1')
$mavenArgs = $SenzhiMavenOptions + @('-B', '-ntp', 'package')
if ($SkipTests) { $mavenArgs += '-DskipTests' }
if ($DatabaseChecks) { $env:SENZHI_DB_TESTS = '1' }
Push-Location $SenzhiProjectRoot
try { & $SenzhiDevTools.MavenCommand @mavenArgs; exit $LASTEXITCODE } finally { Pop-Location }
