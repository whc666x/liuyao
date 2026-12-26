# 六爻排盘 打包脚本（app-image + zip，无需 WiX）
#
# 用法：
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\package.ps1
# 产物：
#   build\dist\六爻排盘\            可直接运行的 app-image（exe + app + runtime + 安装/卸载脚本）
#   build\dist\六爻排盘-v<版本>.zip  分发用压缩包
#
# 说明：jpackage 在受限沙箱里无法通过目标目录可写性检查，需在沙箱外运行本脚本的 jpackage 步骤。

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$jdk = "C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot\bin"
if (-not (Test-Path "$jdk\javac.exe") -and $env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\javac.exe"))) { $jdk = Join-Path $env:JAVA_HOME "bin" }
$icon = Join-Path $root "build\icon\六爻排盘.ico"
$srcApp = Join-Path $root "src\LiuYaoApp.java"

# 版本号：从源码常量读取（v0.0.8 -> 0.0.8）
$m = Select-String -Path $srcApp -Pattern 'VERSION\s*=\s*"(v[0-9.]+)"' | Select-Object -First 1
if (-not $m) { throw "未找到 VERSION 常量" }
$version = $m.Matches[0].Groups[1].Value.TrimStart("v")
Write-Host "打包版本: $version"

# 1) 编译打 jar
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root "tools\build.ps1")
if ($LASTEXITCODE -ne 0) { throw "build failed" }

# 2) 精简运行时（与线上一致：5 个模块）
$rt = Join-Path $root "build\runtime-img"
Remove-Item -Recurse -Force $rt -ErrorAction SilentlyContinue
& "$jdk\jlink.exe" --add-modules java.base,java.desktop,java.datatransfer,java.prefs,java.xml,jdk.crypto.ec,jdk.httpserver `
    --output $rt --strip-debug --no-header-files --no-man-pages --compress=2
if ($LASTEXITCODE -ne 0) { throw "jlink failed" }

# 3) app-image
$dist = Join-Path $root "build\dist"
$pkg = Join-Path $root "build\package"
New-Item -ItemType Directory -Force -Path $pkg | Out-Null
Copy-Item (Join-Path $root "build\liuyao.jar") (Join-Path $pkg "liuyao.jar") -Force
Remove-Item -Recurse -Force (Join-Path $dist "六爻排盘") -ErrorAction SilentlyContinue
& "$jdk\jpackage.exe" --type app-image --name "六爻排盘" --dest $dist --input $pkg `
    --main-jar liuyao.jar --main-class LiuYaoApp --icon $icon `
    --app-version $version --vendor "LiuYao" --description "六爻排盘" `
    --java-options "-Dfile.encoding=UTF-8" --runtime-image $rt
if ($LASTEXITCODE -ne 0) { throw "jpackage failed" }

# 3.2) 更新日志文档（应用内「设置 → 更新日志」显示）：先按版本倒序重新生成
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root 'tools\make-changelog.ps1')
$logDoc = Join-Path $root 'docs\更新日志.txt'
if (Test-Path $logDoc) {
    New-Item -ItemType Directory -Force -Path (Join-Path $dist '六爻排盘') | Out-Null
    Copy-Item $logDoc (Join-Path $dist '六爻排盘\更新日志.txt') -Force
}
# 3.5) 铜钱图片目录（可自行替换；删掉则回到内置矢量画法）
$img = Join-Path $dist "六爻排盘"
$coinsSrc = Join-Path $root 'build\coins-default'
$coinsDst = Join-Path $img 'coins'
New-Item -ItemType Directory -Force -Path $coinsDst | Out-Null
if (Test-Path $coinsSrc) { Get-ChildItem $coinsSrc -File | Copy-Item -Destination $coinsDst -Force }

# 3.6) 用户系统后端（本地管理后台）：随应用一起分发，应用启动时如本地后端未运行会自动启动
$srvSrc = Join-Path $root 'server'
$srvDst = Join-Path $img 'server'
New-Item -ItemType Directory -Force -Path $srvDst | Out-Null
foreach ($sf in @('liuyao-server.jar', 'liuyao-server.properties', '启动后端.bat')) {
    $sp = Join-Path $srvSrc $sf
    if (Test-Path $sp) { Copy-Item $sp $srvDst -Force }
}

# 4) 安装/卸载脚本 + 回滚备份
$img = Join-Path $dist "六爻排盘"
# 完全移除 .ps 安装/卸载方式：镜像里若残留旧脚本，直接删除
Get-ChildItem $img -Filter "*.ps1" -File -ErrorAction SilentlyContinue | Remove-Item -Force -ErrorAction SilentlyContinue
$unexe = Join-Path $root "build\installer\卸载器.exe"
if (Test-Path $unexe) { Copy-Item $unexe $img -Force } else { Write-Warning '缺少 卸载器.exe（先跑 tools\make-installer.ps1）' }
$orig = Join-Path $root "original\liuyao.jar"
if (Test-Path $orig) { Copy-Item $orig (Join-Path $img "app\liuyao.jar.orig") -Force }

# 5) zip
$zip = Join-Path $dist ("六爻排盘-v" + $version + ".zip")
Remove-Item $zip -ErrorAction SilentlyContinue
Compress-Archive -Path (Join-Path $img "*") -DestinationPath $zip -CompressionLevel Optimal

$files = @(Get-ChildItem $img -Recurse -File)
Write-Host ("完成: " + $img) -ForegroundColor Green
Write-Host ("体积: " + [math]::Round(($files | Measure-Object Length -Sum).Sum / 1MB, 2) + " MB / " + $files.Count + " 个文件") -ForegroundColor Green
Write-Host ("分发包: " + $zip) -ForegroundColor Green
