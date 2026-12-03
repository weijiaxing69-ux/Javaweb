# Dot-source this file to prepare an already-open PowerShell terminal:
#   . .\scripts\windows\dev-env.ps1

$env:JAVA_HOME = 'D:\桌面\java web\课设\.tools\jdk-17\jdk-17.0.21.1+2'
$env:MAVEN_HOME = 'D:\桌面\java web\课设\.tools\maven-3.9.11\apache-maven-3.9.11'
$env:SENZHI_MYSQL_HOME = 'D:\senzhi-tools\mysql-8\dist\mysql-8.0.45-winx64'
$env:HBUILDERX_HOME = 'D:\senzhi-tools\HBuilderX\dist\HBuilderX'

$requiredPaths = @(
    (Join-Path $env:JAVA_HOME 'bin'),
    (Join-Path $env:MAVEN_HOME 'bin'),
    (Join-Path $env:SENZHI_MYSQL_HOME 'bin'),
    $env:HBUILDERX_HOME
)
$currentPaths = @($env:Path -split ';' | Where-Object { $_ })
foreach ($path in $requiredPaths) {
    if ($currentPaths -notcontains $path) {
        $currentPaths += $path
    }
}
$env:Path = $currentPaths -join ';'

Write-Host 'Development environment loaded: JDK 17, Maven 3.9, MySQL 8, HBuilderX.'
