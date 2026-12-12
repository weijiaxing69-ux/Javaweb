param(
    [string]$StorageRoot
)

$ErrorActionPreference = 'Stop'

# 脚本在 Platform/database/seeds 下；媒体目录放在 Platform 的同级课设目录里。
$projectRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$mediaRoot = [System.IO.Path]::GetFullPath((Join-Path $projectRoot '..\..\测试媒体文件'))
$mediaNames = @(
    'deer-in-forest.jpg',
    'flower-plant.jpg',
    'chiffchaff-song.mp3',
    'bird-call-baerum.mp3'
)

foreach ($name in $mediaNames) {
    $source = Join-Path $mediaRoot $name
    if (-not (Test-Path -LiteralPath $source -PathType Leaf)) {
        throw "缺少测试媒体文件：$source"
    }
}

if ($StorageRoot) {
    if ([System.IO.Path]::IsPathRooted($StorageRoot)) {
        $storageRoots = @([System.IO.Path]::GetFullPath($StorageRoot))
    } else {
        $storageRoots = @([System.IO.Path]::GetFullPath((Join-Path $projectRoot $StorageRoot)))
    }
} else {
    # 后端从 backend 或项目根目录启动时，默认相对存储目录会分别落在这两个位置。
    $storageRoots = @(
        [System.IO.Path]::GetFullPath((Join-Path $projectRoot 'backend\runtime\uploads')),
        [System.IO.Path]::GetFullPath((Join-Path $projectRoot 'runtime\uploads'))
    )
}

foreach ($root in $storageRoots) {
    $targetDirectory = Join-Path $root 'demo\test'
    New-Item -ItemType Directory -Path $targetDirectory -Force | Out-Null

    foreach ($name in $mediaNames) {
        Copy-Item -LiteralPath (Join-Path $mediaRoot $name) `
            -Destination (Join-Path $targetDirectory $name) -Force
    }

    Write-Output "测试媒体已复制到：$targetDirectory"
}
