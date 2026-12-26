# 一键发布：读版本号 → 生成更新日志 → 打包 → 上传 GitHub 源码 → 创建 Release 并上传附件
# 用法（普通 PowerShell 5.1）：powershell -NoProfile -ExecutionPolicy Bypass -File tools\publish.ps1
# 前置：桌面 gh_token.txt（一行 GitHub Token，需 repo 权限；想推 Actions 工作流还要 workflow 权限）
param(
    [switch]$NoBuild,
    [switch]$SkipPackages
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$desk = [Environment]::GetFolderPath('Desktop')
$tokFile = Join-Path $desk "gh_token.txt"
if (-not (Test-Path $tokFile)) { throw "缺少桌面的 gh_token.txt（GitHub Token，需要 repo 权限）" }
$token = (Get-Content $tokFile -Raw -Encoding UTF8).Trim()
if ($token.Length -lt 20) { throw "gh_token.txt 内容不像 GitHub Token" }

$jdk = "C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot\bin"
if (-not (Test-Path "$jdk\javac.exe") -and $env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\javac.exe"))) {
    $jdk = Join-Path $env:JAVA_HOME "bin"
}

$appSrc = Join-Path $root "src\LiuYaoApp.java"
$ver = ([regex]::Match((Get-Content $appSrc -Raw -Encoding UTF8), 'VERSION\s*=\s*"(v[0-9.]+)"')).Groups[1].Value
if (-not $ver) { throw "读不到 LiuYaoApp.VERSION" }
$verNum = $ver.TrimStart("v")
Write-Host "版本: $ver" -ForegroundColor Cyan

# 1) 更新日志（按版本倒序，含过滤清单）
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root "tools\make-changelog.ps1")

# 2) 构建与打包
if (-not $NoBuild) {
    & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root "tools\build.ps1")
    if (-not $SkipPackages) {
        & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root "tools\package.ps1")
        & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root "tools\make-installer.ps1")
        & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root "tools\build-apk.ps1")

        # 绿色版
        $img = Join-Path $root "build\dist\六爻排盘"
        $portRoot = Join-Path $root "build\portable"
        $port = Join-Path $portRoot ("六爻排盘-" + $ver + "-绿色版")
        Remove-Item -Recurse -Force $portRoot -ErrorAction SilentlyContinue
        New-Item -ItemType Directory -Force -Path $port | Out-Null
        Copy-Item (Join-Path $img "六爻排盘.exe"), (Join-Path $img "六爻排盘.ico") $port -Force
        Copy-Item (Join-Path $img "app"), (Join-Path $img "runtime"), (Join-Path $img "coins") $port -Recurse -Force
        if (Test-Path (Join-Path $img "卸载器.exe")) { Copy-Item (Join-Path $img "卸载器.exe") $port -Force }
        $readme = "六爻排盘 $ver · 绿色便携版`r`n==============================`r`n`r`n用法：解压到任意文件夹，双击「六爻排盘.exe」运行（自带 Java 运行时，无需安装）。`r`n`r`n* 排盘记录在 records\history.tsv，设置在 records\settings.properties`r`n* 铜钱图片与摇卦动图在 coins\ 目录，可替换`r`n* 启动时自动检查 GitHub 更新（可在设置中关闭）`r`n* 卸载：直接删除本文件夹`r`n"
        [System.IO.File]::WriteAllText((Join-Path $port "启动说明.txt"), $readme, (New-Object System.Text.UTF8Encoding($true)))
        $green = Join-Path $root ("build\dist\六爻排盘-" + $ver + "-绿色版.zip")
        Remove-Item $green -ErrorAction SilentlyContinue
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        [System.IO.Compression.ZipFile]::CreateFromDirectory($port, $green, [System.IO.Compression.CompressionLevel]::Optimal, $true)
        Write-Host ("绿色版: " + $green)
    }
}

# 3) 刷新仓库暂存目录
$repo = Join-Path (Split-Path -Parent $root) "liuyao-repo"
if (-not (Test-Path (Join-Path $repo "README.md"))) { throw "缺少仓库暂存目录: $repo" }
foreach ($d in @("src", "tools", "docs", "android", "server")) {
    Remove-Item -Recurse -Force (Join-Path $repo $d) -ErrorAction SilentlyContinue
    Copy-Item (Join-Path $root $d) (Join-Path $repo $d) -Recurse -Force
}
# 排除服务端数据与编译产物
Remove-Item -Recurse -Force (Join-Path $repo "server\classes"), (Join-Path $repo "server\liuyao-server-data"), (Join-Path $repo "server\liuyao-server.jar") -ErrorAction SilentlyContinue
Remove-Item -Recurse -Force (Join-Path $repo "build") -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path (Join-Path $repo "build\coins-default"), (Join-Path $repo "build\icon") | Out-Null
Copy-Item (Join-Path $root "build\coins-default\*") (Join-Path $repo "build\coins-default") -Force
Copy-Item (Join-Path $root "build\icon\六爻排盘.ico") (Join-Path $repo "build\icon") -Force

# 4) 上传源码
$cls = Join-Path $root "build\tools\GitHubUpload"
New-Item -ItemType Directory -Force -Path $cls | Out-Null
& "$jdk\javac.exe" -encoding UTF-8 -d $cls (Join-Path $root "tools\GitHubUpload.java")
if ($LASTEXITCODE -ne 0) { throw "GitHubUpload 编译失败" }
$env:GH_TOKEN = $token
& "$jdk\java.exe" "-Dfile.encoding=UTF-8" -cp $cls GitHubUpload push $repo "whc666x/liuyao" ($ver + ": 自动发布")
if ($LASTEXITCODE -ne 0) { throw "上传源码失败" }

# 5) Release：说明 + 附件
$dist = Join-Path $root "build\dist"
$notes = Join-Path $root ("docs\release-notes-" + $ver + ".md")
if (-not (Test-Path $notes)) {
    $row = Get-Content (Join-Path $root "docs\更新说明.md") -Encoding UTF8 | Where-Object { $_ -match ("^\|\s*" + [regex]::Escape($ver) + "\s*\|") } | Select-Object -First 1
    $body = if ($row) { ($row -split '\|')[3].Trim() } else { "自动发布 " + $ver }
    $body = $body.Replace("**", "").Replace("``", "").Replace("<br>", "`n")
    [System.IO.File]::WriteAllText($notes, ("## 六爻排盘 " + $ver + "`n`n- " + $body + "`n"), (New-Object System.Text.UTF8Encoding($false)))
}
# GitHub Release 附件名只能用 ASCII（中文会被 GitHub 去掉变成 "-.exe"），统一用 LiuYao-<版本> 命名
$verNum = $ver.TrimStart("v")
$assetDir = Join-Path $root "build\release-assets"
Remove-Item -Recurse -Force $assetDir -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $assetDir | Out-Null
Copy-Item (Join-Path $dist "六爻排盘-安装器.exe") (Join-Path $assetDir ("LiuYao-" + $verNum + "-installer.exe")) -Force
Copy-Item (Join-Path $dist ("六爻排盘-" + $ver + ".zip")) (Join-Path $assetDir ("LiuYao-" + $verNum + ".zip")) -Force
Copy-Item (Join-Path $dist ("六爻排盘-" + $ver + "-绿色版.zip")) (Join-Path $assetDir ("LiuYao-" + $verNum + "-portable.zip")) -Force
Copy-Item (Join-Path $dist ("六爻排盘-" + $ver + ".apk")) (Join-Path $assetDir ("LiuYao-" + $verNum + ".apk")) -Force
$existing = @(Get-ChildItem $assetDir -File | ForEach-Object { $_.FullName })
& "$jdk\java.exe" "-Dfile.encoding=UTF-8" -cp $cls GitHubUpload release "whc666x/liuyao" $ver ("六爻排盘 " + $ver) $notes @existing
if ($LASTEXITCODE -ne 0) { throw "发布 Release 失败" }
Write-Host ("已发布 " + $ver + " → https://github.com/whc666x/liuyao/releases/tag/" + $ver) -ForegroundColor Green
