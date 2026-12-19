# 生成单文件安装器：六爻排盘-安装器.exe（零依赖，不需要 WiX / PowerShell）
#
# 原理：用 Windows 自带的 .NET 编译器 csc.exe 把 app-image 的 zip 作为「嵌入资源」
#       打进一个控制台 exe；运行时解压到临时目录，再自己在 C# 里完成
#       复制、快捷方式、卸载注册表。卸载器是另一个小 exe，随程序一起安装。
#
# 用法：powershell -NoProfile -ExecutionPolicy Bypass -File tools\make-installer.ps1
# 产物：build\dist\六爻排盘-安装器.exe
# 前置：先跑 tools\package.ps1 生成 build\dist\六爻排盘\ 与 zip

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$img = Join-Path $root "build\dist\六爻排盘"
if (-not (Test-Path $img)) { throw "先运行 tools\package.ps1：$img 不存在" }

$csc = "C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if (-not (Test-Path $csc)) { $csc = "C:\Windows\Microsoft.NET\Framework\v4.0.30319\csc.exe" }
if (-not (Test-Path $csc)) { throw "找不到 csc.exe（需要 .NET Framework 4.x）" }
Write-Host "编译器: $csc"

$ico = Join-Path $root "build\icon\六爻排盘.ico"
if (-not (Test-Path $ico)) {
    $ico = Join-Path $env:LOCALAPPDATA "Programs\LiuYao\六爻排盘.ico"
}
if (-not (Test-Path $ico)) { throw "找不到图标文件" }

# 1) 先编卸载器
$bin = Join-Path $root "build\installer"
New-Item -ItemType Directory -Force -Path $bin | Out-Null
$unins = Join-Path $bin "卸载器.exe"
& $csc /nologo /codepage:65001 /target:exe /platform:anycpu /optimize+ /win32icon:$ico /out:$unins (Join-Path $root "tools\installer\Uninstall.cs")
if ($LASTEXITCODE -ne 0) { throw "卸载器编译失败" }
Copy-Item $unins $img -Force

# 2) 打 payload（含卸载器）
$payload = Join-Path $root "build\dist\payload.zip"
Remove-Item $payload -ErrorAction SilentlyContinue
Add-Type -AssemblyName System.IO.Compression.FileSystem
[System.IO.Compression.ZipFile]::CreateFromDirectory($img, $payload, [System.IO.Compression.CompressionLevel]::Optimal, $false)
Write-Host ("payload: " + [math]::Round((Get-Item $payload).Length / 1MB, 2) + " MB")

# 2.5) 卸载器进镜像后，刷新分发用 zip，保证「zip 分发」也带卸载器
$ver = (Select-String -Path (Join-Path $root "src\LiuYaoApp.java") -Pattern 'VERSION\s*=\s*"(v[0-9.]+)"').Matches[0].Groups[1].Value.TrimStart("v")
$zip = Join-Path $root ("build\dist\六爻排盘-v" + $ver + ".zip")
Remove-Item $zip -ErrorAction SilentlyContinue
[System.IO.Compression.ZipFile]::CreateFromDirectory($img, $zip, [System.IO.Compression.CompressionLevel]::Optimal, $false)
Write-Host ("zip 已刷新（含卸载器）: " + [math]::Round((Get-Item $zip).Length / 1MB, 2) + " MB")
# 3) 编安装器（内嵌 payload）
$setup = Join-Path $root "build\dist\六爻排盘-安装器.exe"
Remove-Item $setup -ErrorAction SilentlyContinue
& $csc /nologo /codepage:65001 /target:winexe /platform:anycpu /optimize+ /win32icon:$ico `
    /out:$setup /res:"$payload",payload.zip `
    /r:System.Windows.Forms.dll /r:System.Drawing.dll `
    /r:System.IO.Compression.dll /r:System.IO.Compression.FileSystem.dll `
    (Join-Path $root "tools\installer\Setup.cs")
if ($LASTEXITCODE -ne 0) { throw "安装器编译失败" }
Write-Host ("完成: " + $setup + "  " + [math]::Round((Get-Item $setup).Length / 1MB, 2) + " MB") -ForegroundColor Green
