# 由 docs\更新说明.md 的版本表生成 docs\更新日志.txt（应用内「设置 → 更新日志」读取）
# 版本按数值倒序（新→旧）：v0.0.20 → v0.0.19 → … → v0.0.1
# 用法：powershell -NoProfile -ExecutionPolicy Bypass -File tools\make-changelog.ps1

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$src = Join-Path $root "docs\更新说明.md"
$out = Join-Path $root "docs\更新日志.txt"

$rows = Get-Content $src -Encoding UTF8 | Where-Object { $_ -match '^\|\s*v\d+\.\d+\.\d+' }
$items = @()
foreach ($r in $rows) {
    $cells = $r.Trim().Trim('|').Split('|')
    if ($cells.Count -lt 3) { continue }
    $ver = $cells[0].Trim()
    $date = $cells[1].Trim()
    $desc = ($cells[2..($cells.Count - 1)] -join '|').Trim()
    $desc = $desc.Replace('**', '').Replace('`', '')
    $num = [version]($ver.TrimStart('v'))
    $items += [pscustomobject]@{ num = $num; ver = $ver; date = $date; desc = $desc }
}
# 展示过滤：这些条目只保留在开发记录（更新说明.md）里，不在应用内「更新日志」显示
$exclude = @(
    '盘面侧栏「起卦时间」的日期/时间恢复可点击',
    '详解飞/伏切换：详解底部与设置里可切换'
)
$sorted = $items | Sort-Object -Property num -Descending

$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine("六爻排盘 · 更新日志")
[void]$sb.AppendLine("========================================")
[void]$sb.AppendLine("")
foreach ($it in $sorted) {
    $kept = @()
    foreach ($p in [regex]::Split($it.desc, '(?=[①②③④⑤⑥⑦⑧⑨⑩])')) {
        $pp = $p.Trim()
        if ($pp.Length -eq 0) { continue }
        $skip = $false
        foreach ($ex in $exclude) {
            if ($pp.Contains($ex)) { $skip = $true; break }
        }
        if (-not $skip) { $kept += $pp }
    }
    if ($kept.Count -eq 0) { continue }
    [void]$sb.AppendLine("【" + $it.ver + "】 " + $it.date)
    foreach ($pp in $kept) { [void]$sb.AppendLine("  · " + $pp) }
    [void]$sb.AppendLine("")
}
[System.IO.File]::WriteAllText($out, $sb.ToString(), (New-Object System.Text.UTF8Encoding($false)))
Write-Host ("已生成 " + $out + "（" + $sorted.Count + " 个版本，新→旧）")
