# LiuYao chart builder (Windows PowerShell 5.1 compatible, ASCII only)
#
# Usage:
#   powershell -NoProfile -File tools\build.ps1            compile + package build\liuyao.jar
#   powershell -NoProfile -File tools\build.ps1 -Render    also render sample PNG into build\preview
#   powershell -NoProfile -File tools\build.ps1 -Deploy    also overwrite the installed liuyao.jar
#                                                          (backs up to liuyao.jar.orig on first run)
param(
    [switch]$Render,
    [switch]$Deploy,
    [string]$AppDir = "C:\Users\Administrator\AppData\Local\Programs\LiuYao\app"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$jdk = "C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot\bin"
if (-not (Test-Path "$jdk\javac.exe") -and $env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\javac.exe"))) { $jdk = Join-Path $env:JAVA_HOME "bin" }
if (-not (Test-Path "$jdk\javac.exe")) { throw "JDK not found: $jdk" }

$cls = Join-Path $root "build\classes"
$lib = Join-Path $root "build\lib"
$jar = Join-Path $root "build\liuyao.jar"
Remove-Item -Recurse -Force $cls -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $cls | Out-Null

Write-Host "[1/3] compile" -ForegroundColor Cyan
$srcs = @(Get-ChildItem (Join-Path $root "src") -Filter *.java | ForEach-Object { $_.FullName })
& "$jdk\javac.exe" -encoding UTF-8 -d $cls $srcs
if ($LASTEXITCODE -ne 0) { throw "compile failed" }

Write-Host "[2/3] package" -ForegroundColor Cyan
& "$jdk\jar.exe" --create --file $jar --main-class LiuYaoApp -C $cls .
if ($LASTEXITCODE -ne 0) {
    # 已存在的 jar 可能因权限继承被切断而无法覆盖：改用带时间戳的新文件名，保证构建不被挡住
    $stamp = Get-Date -Format "yyyyMMdd-HHmmss"
    $jar = Join-Path $root ("build\liuyao-" + $stamp + ".jar")
    Write-Host "      (target locked, packaging to $jar)" -ForegroundColor Yellow
    & "$jdk\jar.exe" --create --file $jar --main-class LiuYaoApp -C $cls .
    if ($LASTEXITCODE -ne 0) { throw "package failed" }
}
Write-Host "      -> $jar" -ForegroundColor DarkGray

if ($Render) {
    Write-Host "[3/3] render preview" -ForegroundColor Cyan
    $preview = Join-Path $root "build\preview"
    New-Item -ItemType Directory -Force -Path $preview | Out-Null
    & "$jdk\java.exe" "-Dfile.encoding=UTF-8" -cp $jar LiuYaoApp --render (Join-Path $preview "sample.png") --datetime "2026-12-06 15:04" --cast "6,7,7,7,7,7" --scale 1 | Out-Null
    Write-Host "      -> $preview\sample.png" -ForegroundColor DarkGray
}

if ($Deploy) {
    $target = Join-Path $AppDir "liuyao.jar"
    if (-not (Test-Path $target)) { throw "target not found: $target" }
    $bak = Join-Path $AppDir "liuyao.jar.orig"
    if (-not (Test-Path $bak)) {
        Copy-Item $target $bak -Force
        Write-Host "backed up original jar -> $bak" -ForegroundColor Yellow
    }
    Get-Process -Name ([char]0x516D + [char]0x723B + [char]0x6392 + [char]0x76D8) -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
    Start-Sleep -Milliseconds 300
    Copy-Item $jar $target -Force
    Write-Host "deployed -> $target" -ForegroundColor Green
}
