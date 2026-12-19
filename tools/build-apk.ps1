# 构建 Android APK（无需 Gradle / Android Studio）
#
# 依赖（已放在 build\android-sdk）：
#   build-tools r34：aapt2 / d8 / zipalign / apksigner
#   platform-35：android.jar
#
# 用法：powershell -NoProfile -ExecutionPolicy Bypass -File tools\build-apk.ps1
# 产物：build\dist\六爻排盘-v0.0.27.apk

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$jdk = "C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot"
$env:JAVA_HOME = $jdk
$env:PATH = "$jdk\bin;" + $env:PATH

$bt = Join-Path $root "build\android-sdk\bt\android-14"
$androidJar = Join-Path $root "build\android-sdk\platform\android-35\android.jar"
$manifest = Join-Path $root "android\AndroidManifest.xml"
$resDir = Join-Path $root "android\res"
$srcDir = Join-Path $root "android\src"
$work = Join-Path $root "build\android"
$classes = Join-Path $work "classes"
$dexOut = Join-Path $work "dex"
$resFlat = Join-Path $work "res"

if (-not (Test-Path $androidJar)) { throw "缺少 android.jar: $androidJar" }
if (-not (Test-Path $bt)) { throw "缺少 build-tools: $bt" }

Remove-Item -Recurse -Force $classes, $dexOut, $resFlat -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $classes, $dexOut, $resFlat | Out-Null

# [1] 编译 Java
$sources = @(Get-ChildItem $srcDir -Recurse -Filter *.java | Select-Object -ExpandProperty FullName)
Write-Host ("[1/6] 编译 Java（" + $sources.Count + " 个文件）")
& "$jdk\bin\javac.exe" --release 17 -encoding UTF-8 -nowarn -classpath $androidJar -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw "javac 失败" }

# [2] dex
Write-Host "[2/6] 生成 classes.dex"
$classFiles = @(Get-ChildItem $classes -Recurse -Filter *.class | Select-Object -ExpandProperty FullName)
$d8args = @("--release", "--lib", $androidJar, "--min-api", "26", "--output", $dexOut) + $classFiles
& "$bt\d8.bat" @d8args
if (-not (Test-Path (Join-Path $dexOut "classes.dex"))) { throw "d8 未生成 classes.dex" }

# [3] 资源 + 清单
Write-Host "[3/6] aapt2 编译并链接资源"
$resArg = @()
if (Test-Path $resDir) {
    & "$bt\aapt2.exe" compile --dir $resDir -o $resFlat
    if ($LASTEXITCODE -ne 0) { throw "aapt2 compile 失败" }
    $flats = @(Get-ChildItem $resFlat -Recurse -Filter *.flat)
    Write-Host ("      已编译资源: " + $flats.Count + " 个")
    foreach ($f in $flats) { $resArg += @("-R", $f.FullName) }
}
$unsigned = Join-Path $work "unsigned.apk"
Remove-Item $unsigned -ErrorAction SilentlyContinue
$linkArgs = @("link", "-o", $unsigned, "--manifest", $manifest, "-I", $androidJar,
    "--min-sdk-version", "26", "--target-sdk-version", "35",
    "--version-code", "8", "--version-name", "0.0.27") + $resArg
& "$bt\aapt2.exe" @linkArgs
if ($LASTEXITCODE -ne 0) { throw "aapt2 link 失败" }

# [4] 把 dex 塞进 APK
Write-Host "[4/6] 打包 classes.dex 进 APK"
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($unsigned, [System.IO.Compression.ZipArchiveMode]::Update)
$entry = $zip.CreateEntry("classes.dex", [System.IO.Compression.CompressionLevel]::Optimal)
$srcStream = [System.IO.File]::OpenRead((Join-Path $dexOut "classes.dex"))
$dstStream = $entry.Open()
$srcStream.CopyTo($dstStream)
$dstStream.Dispose()
$srcStream.Dispose()
$zip.Dispose()

# [5] 对齐
Write-Host "[5/6] zipalign"
$aligned = Join-Path $work "aligned.apk"
Remove-Item $aligned -ErrorAction SilentlyContinue
& "$bt\zipalign.exe" -f -p 4 $unsigned $aligned
if ($LASTEXITCODE -ne 0) { throw "zipalign 失败" }

# [6] 签名
Write-Host "[6/6] 签名"
$ks = Join-Path $work "liuyao-debug.jks"
if (-not (Test-Path $ks)) {
    $ErrorActionPreference = "Continue"
    $ktArgs = @("-genkeypair", "-v", "-keystore", $ks, "-alias", "liuyao", "-keyalg", "RSA",
        "-keysize", "2048", "-validity", "10000", "-storepass", "liuyao123", "-keypass", "liuyao123",
        "-dname", "CN=LiuYao, OU=App, O=LiuYao, L=CN, S=CN, C=CN")
    & "$jdk\bin\keytool.exe" @ktArgs 2>&1 | Out-Null
    $ErrorActionPreference = "Stop"
    if (-not (Test-Path $ks)) { throw "生成签名证书失败" }
}

$dist = Join-Path $root "build\dist"
New-Item -ItemType Directory -Force -Path $dist | Out-Null
$apk = Join-Path $dist "六爻排盘-v0.0.27.apk"
Remove-Item $apk -ErrorAction SilentlyContinue
$ErrorActionPreference = "Continue"
$signArgs = @("sign", "--ks", $ks, "--ks-pass", "pass:liuyao123", "--key-pass", "pass:liuyao123", "--out", $apk, $aligned)
& "$bt\apksigner.bat" @signArgs 2>&1 | Out-Null
& "$bt\apksigner.bat" verify --print-certs $apk 2>&1 | Select-Object -First 3
$ErrorActionPreference = "Stop"
if (-not (Test-Path $apk)) { throw "签名失败" }

$f = Get-Item $apk
Write-Host ("完成: " + $apk + "  " + [math]::Round($f.Length / 1KB, 1) + " KB") -ForegroundColor Green
