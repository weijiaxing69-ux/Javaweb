param([switch]$Build, [switch]$Install, [switch]$Lan)
. (Join-Path $PSScriptRoot 'Use-DevTools.ps1')
Push-Location (Join-Path $SenzhiProjectRoot 'web')
try {
    if ($Install -or -not (Test-Path -LiteralPath 'node_modules/vite/bin/vite.js')) {
        & $SenzhiDevTools.NpmCommand ci
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    }
    if ($Build) {
        & $SenzhiDevTools.NodeExecutable 'node_modules/vite/bin/vite.js' build
    } else {
        $listenAddress = '127.0.0.1'
        if ($Lan) { $listenAddress = '0.0.0.0' }
        & $SenzhiDevTools.NodeExecutable 'node_modules/vite/bin/vite.js' --host $listenAddress
    }
    exit $LASTEXITCODE
} finally { Pop-Location }
