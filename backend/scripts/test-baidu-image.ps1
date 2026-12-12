param(
    [string]$ImagePath,
    [ValidateSet('animal', 'plant', 'count')]
    [string]$Scene = 'animal',
    [switch]$ConfigureForCurrentUser
)

$ErrorActionPreference = 'Stop'

function ConvertFrom-SecureInput([Security.SecureString]$Value) {
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Value)
    try {
        return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    }
    finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    }
}

$apiKeySecure = Read-Host '百度图像 API Key（输入时不回显）' -AsSecureString
$secretKeySecure = Read-Host '百度图像 Secret Key（输入时不回显）' -AsSecureString
$apiKey = ConvertFrom-SecureInput $apiKeySecure
$secretKey = ConvertFrom-SecureInput $secretKeySecure
$bytes = $null
$base64 = $null
$accessToken = $null
$stage = '本机图片'

try {
    if ([string]::IsNullOrWhiteSpace($ImagePath)) {
        $samplePath = Join-Path $PSScriptRoot '..\..\runtime\baidu-sample.jpg'
        if (Test-Path -LiteralPath $samplePath) {
            $ImagePath = (Resolve-Path -LiteralPath $samplePath).Path
        }
        else {
            $ImagePath = Read-Host '请输入本机动植物图片的完整路径'
        }
    }
    $resolvedPath = (Resolve-Path -LiteralPath $ImagePath).Path
    $extension = [IO.Path]::GetExtension($resolvedPath).ToLowerInvariant()
    if ($extension -notin @('.jpg', '.jpeg', '.png', '.bmp')) {
        throw '图片扩展名必须是 .jpg、.jpeg、.png 或 .bmp。'
    }

    $file = Get-Item -LiteralPath $resolvedPath
    if ($file.Length -le 0 -or $file.Length -gt 4MB) {
        throw '图片大小必须大于 0 且不超过 4 MB。'
    }
    $bytes = [IO.File]::ReadAllBytes($resolvedPath)

    $tokenUri = 'https://aip.baidubce.com/oauth/2.0/token?grant_type=client_credentials&client_id=' +
        [Uri]::EscapeDataString($apiKey) + '&client_secret=' + [Uri]::EscapeDataString($secretKey)
    $stage = '百度 access token'
    $tokenResponse = Invoke-RestMethod -Method Get -Uri $tokenUri -TimeoutSec 20
    if (-not $tokenResponse.access_token) {
        throw '百度认证未返回 access_token，请检查应用权限和本机输入的凭证。'
    }
    $accessToken = [string]$tokenResponse.access_token

    $base64 = [Convert]::ToBase64String($bytes)
    $providerScene = if ($Scene -eq 'count') { 'multi_object_detect' } else { $Scene }
    $payload = @{
        image = $base64
        scenes = @($providerScene)
    } | ConvertTo-Json -Depth 8 -Compress
    $uri = 'https://aip.baidubce.com/api/v1/solution/direct/imagerecognition/combination?access_token=' +
        [Uri]::EscapeDataString($accessToken)
    $stage = '百度图像组合识别'
    $result = Invoke-RestMethod -Method Post -Uri $uri -ContentType 'application/json;charset=utf-8' `
        -Body ([Text.Encoding]::UTF8.GetBytes($payload)) -TimeoutSec 30
    if ($null -ne $result.error_code) {
        throw '百度图像识别服务返回了错误，请检查应用接口权限和图片内容。'
    }

    $result | ConvertTo-Json -Depth 30
    if ($ConfigureForCurrentUser) {
        [Environment]::SetEnvironmentVariable('BAIDU_IMAGE_API_KEY', $apiKey, 'User')
        [Environment]::SetEnvironmentVariable('BAIDU_IMAGE_SECRET_KEY', $secretKey, 'User')
        $env:BAIDU_IMAGE_API_KEY = $apiKey
        $env:BAIDU_IMAGE_SECRET_KEY = $secretKey
        Write-Output 'API 测试通过；环境变量已保存到当前 Windows 用户。请重启开发工具以便它们读取。'
    }
}
catch {
    $status = $null
    try { $status = [int]$_.Exception.Response.StatusCode } catch { }
    if ($stage -eq '本机图片') {
        Write-Error $_.Exception.Message
    }
    elseif ($status) {
        Write-Error "${stage}请求失败（HTTP $status）。请检查本机新凭证、服务权限和网络；请求凭证不会显示。"
    }
    else {
        Write-Error "${stage}请求失败。请检查本机新凭证、服务权限和网络；请求凭证不会显示。"
    }
    exit 1
}
finally {
    $apiKey = $null
    $secretKey = $null
    $accessToken = $null
    $base64 = $null
    if ($bytes) { [Array]::Clear($bytes, 0, $bytes.Length) }
    if ($apiKeySecure) { $apiKeySecure.Dispose() }
    if ($secretKeySecure) { $secretKeySecure.Dispose() }
}
