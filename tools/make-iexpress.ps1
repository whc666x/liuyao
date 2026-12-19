# 备用方案：用 Windows 自带 IExpress 打成单文件自解压安装器（零依赖，不需要 WiX）
#
# 用法：powershell -NoProfile -ExecutionPolicy Bypass -File tools\make-iexpress.ps1
# 产物：build\dist\六爻排盘-安装器.exe
# 说明：双击后解压到临时目录并自动运行 payload 里的 install.cmd → 调用 安装.ps1 完成安装。
#       缺点：没有原生「应用和功能」卸载项（安装脚本自己写注册表）、SmartScreen 可能提示未知发布者。

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$img = Join-Path $root "build\dist\六爻排盘"
if (-not (Test-Path $img)) { throw "先运行 tools\package.ps1 生成 app-image：$img" }

# payload 里放一个 ASCII 名字的入口，避免 IExpress 对中文命令名的兼容问题
$entry = Join-Path $img "install.cmd"
$entryText = @(
    '@echo off',
    'chcp 65001 >nul',
    'powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0安装.ps1"',
    'pause'
) -join "`r`n"
[System.IO.File]::WriteAllText($entry, $entryText, [System.Text.Encoding]::ASCII)

$work = Join-Path $root "build\iexpress"
Remove-Item -Recurse -Force $work -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $work | Out-Null
$sedPath = Join-Path $work "package.SED"
$outExe = Join-Path $root "build\dist\六爻排盘-安装器.exe"
Remove-Item $outExe -ErrorAction SilentlyContinue

$files = Get-ChildItem $img -Recurse -File
$sed = New-Object System.Collections.Generic.List[string]
$sed.Add("[Version]")
$sed.Add("Class=IEXPRESS")
$sed.Add("SEDVersion=3")
$sed.Add("[Options]")
$sed.Add("PackagePurpose=InstallApp")
$sed.Add("ShowInstallProgramWindow=1")
$sed.Add("HideExtractAnimation=1")
$sed.Add("UseLongFileName=1")
$sed.Add("InsideCompressed=0")
$sed.Add("CAB_FixedSize=0")
$sed.Add("CAB_ResvCodeSigning=0")
$sed.Add("RebootMode=N")
$sed.Add("InstallPrompt=")
$sed.Add("DisplayLicense=")
$sed.Add("FinishMessage=六爻排盘 安装完成（开始菜单与桌面已创建快捷方式）")
$sed.Add("TargetName=$outExe")
$sed.Add("FriendlyName=六爻排盘 安装程序")
$sed.Add("AppLaunched=install.cmd")
$sed.Add("PostInstallCmd=")
$sed.Add("AdminQuietInstCmd=")
$sed.Add("UserQuietInstCmd=")
$sed.Add("SourceFiles=SourceFiles")
$sed.Add("[Strings]")
$sed.Add('FILE0="' + $img + '"')
$sed.Add("[SourceFiles]")
$sed.Add("SourceFiles0=$img")
$sed.Add("[SourceFiles0]")
$i = 0
foreach ($f in $files) {
    $rel = $f.FullName.Substring($img.Length).TrimStart("\")
    $sed.Add("FILE$i=$rel")
    $i++
}
[System.IO.File]::WriteAllText($sedPath, ($sed -join "`r`n"), [System.Text.Encoding]::Default)
Write-Host "SED: $sedPath （$($files.Count) 个文件）"

$iexpress = Join-Path $env:WINDIR "System32\iexpress.exe"
& $iexpress /N /Q $sedPath
if (-not (Test-Path $outExe)) { throw "iexpress 未生成 $outExe" }
Write-Host ("完成: " + $outExe + "  " + [math]::Round((Get-Item $outExe).Length / 1MB, 2) + " MB") -ForegroundColor Green
