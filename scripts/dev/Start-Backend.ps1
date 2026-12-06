param([ValidateSet('local', 'scaffold')][string]$Profile = 'local', [switch]$Member6Demo, [switch]$Lan, [switch]$Debug)
. (Join-Path $PSScriptRoot 'Use-DevTools.ps1')
if ($Lan) { $env:SERVER_ADDRESS = '0.0.0.0' }
$effectiveProfile = if ($Member6Demo) { 'local,member6-demo' } else { $Profile }
$mavenArgs = $SenzhiMavenOptions + @('-pl', 'backend', 'spring-boot:run', ('-Dspring-boot.run.profiles=' + $effectiveProfile))
if ($Debug) {
    $mavenArgs += '-Dspring-boot.run.jvmArguments=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5005'
}
Push-Location $SenzhiProjectRoot
try { & $SenzhiDevTools.MavenCommand @mavenArgs; exit $LASTEXITCODE } finally { Pop-Location }
