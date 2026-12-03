param([ValidateSet('local', 'scaffold')][string]$Profile = 'local', [switch]$Lan, [switch]$Debug)
. (Join-Path $PSScriptRoot 'Use-DevTools.ps1')
if ($Lan) { $env:SERVER_ADDRESS = '0.0.0.0' }
$mavenArgs = $SenzhiMavenOptions + @('-pl', 'backend', 'spring-boot:run', ('-Dspring-boot.run.profiles=' + $Profile))
if ($Debug) {
    $mavenArgs += '-Dspring-boot.run.jvmArguments=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5005'
}
Push-Location $SenzhiProjectRoot
try { & $SenzhiDevTools.MavenCommand @mavenArgs; exit $LASTEXITCODE } finally { Pop-Location }
