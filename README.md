# 六爻排盘（增强版）

[![Build and Release](https://github.com/whc666x/liuyao/actions/workflows/release.yml/badge.svg)](https://github.com/whc666x/liuyao/actions/workflows/release.yml)

基于 Java Swing 的六爻排盘应用：起卦 → 成卦 → 纳甲六亲世应 → 用神/原神/忌神/仇神 → 旺衰与卦级提示 → 导出分享。
桌面版（Windows）与安卓版（APK）共用同一套排盘内核。

## 下载

- 最新版本见 [Releases](https://github.com/whc666x/liuyao/releases)
- `六爻排盘-安装器.exe`：图形化安装（可选安装目录、可选桌面快捷方式、可选安装日志）
- `六爻排盘-vX.Y.Z.zip`：免安装绿色版（解压即用，自带 Java 运行时）
- `六爻排盘-vX.Y.Z.apk`：安卓版（如本次发布包含）

应用启动时会自动检查 GitHub Releases 是否有新版本（`设置 → 检查更新` 也可手动检查）。
关闭自动检查：启动参数加 `-Dliuyao.noupdate=true`。

## 主要功能

- **起卦方式**：电脑排盘（直接成卦）、在线摇卦（三枚铜钱，点击开始摇卦→GIF 动画→停止得一爻）、卦名起卦（本卦+变卦）、手工指定（默认全少阳）、编码起卦（4 位卦象编码 + 用神位码）
- **卦象编码**：宫号（乾1 巽2 坎3 离4 艮5 兑6 震7 坤8）+ 位码（本宫0 一世1 … 游魂6 归魂7），前两位本卦、后两位变卦；用神码 a–f 表初爻…上爻
- **断卦要素**：六合/三合/三刑/六害、旺相休囚死、用神/原神/忌神/仇神、伏神（可定为用神）、月墓开关、旬空/月破/日冲/入墓标注
- **盘面**：月柱/日柱/旬空高亮、用神标注、逐爻详解（飞伏同页或分页、可滚轮滚动）
- **解评**：侧栏「解评」多行输入，随 TXT / Markdown / HTML / 历史记录保存
- **导出与分享**：竖版分享卡 PNG、TXT、Markdown、HTML、复制、打印，均带卦主、性别、占问、卦象、编码、保存时间与校验码
- **历史记录**：存于程序目录 `records\history.tsv`；支持导入（带校验码的【记录】块、编码行 `.txt`）与导出编码
- **更新日志**：应用内「设置 → 更新日志」，读取随程序打包的 `更新日志.txt`

## 构建

需要 JDK 17（`jpackage`/`jlink` 随 JDK 提供）与 Windows 自带的 .NET Framework 编译器（`csc.exe`）。

```powershell
# 1. 编译桌面版 jar
powershell -NoProfile -ExecutionPolicy Bypass -File tools\build.ps1

# 2. 生成 app-image、zip 分发包与绿色版（jpackage，需要较完整权限）
powershell -NoProfile -ExecutionPolicy Bypass -File tools\package.ps1

# 3. 生成 WinForms 安装器与卸载器
powershell -NoProfile -ExecutionPolicy Bypass -File tools\make-installer.ps1

# 4. 安卓 APK（可选，需要 Android build-tools）
powershell -NoProfile -ExecutionPolicy Bypass -File tools\build-apk.ps1
```

脚本默认使用 `C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot\bin`；若不存在则使用 `JAVA_HOME`。

## 目录

- `src/` 桌面版源码（`LiuYaoCore` 排盘内核、`LiuYaoAux` 断卦分析、`LiuYaoText` 导出、`LiuYaoHistory` 历史记录、`LiuYaoUpdate` 更新检查、`LiuYaoApp` 界面）
- `android/` 安卓版源码与清单
- `tools/` 构建、打包、发布脚本与安装器/卸载器源码（`tools/installer/`）
- `docs/` 更新说明、更新日志、打包与安卓说明
- `build/coins-default/` 默认铜钱图片与摇卦 GIF（可自行替换）

## 版本号规则

- 界面标题下显示当前版本；代码里是 `LiuYaoApp.VERSION`。
- 每次修改递增末位（v0.0.1 → v0.0.2 …；按百进制进位：v0.0.99 → v0.1.0）。
- 更新日志由 `docs/更新说明.md` 的版本表生成：`tools/make-changelog.ps1`（按版本倒序，支持展示过滤清单）。

## 许可

MIT，见 [LICENSE](LICENSE)。
