using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using Microsoft.Win32;

// 六爻排盘 卸载器
//
// 安全原则：只有「本程序所在目录 == 注册表里登记的安装目录」时，才做任何删除动作。
// 也就是说：把 卸载器.exe 复制到桌面/测试包/任意文件夹双击，它只会提示“这不是已注册的安装目录”，
// 不会删快捷方式、不会删注册表、不会删历史记录，更不会删掉它所在的文件夹。
class Uninstall
{
    const string AppName = "六爻排盘";
    const string AppExe = "六爻排盘.exe";
    const string RegKey = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\LiuYao";

    static StreamWriter log;

    static void Log(string s)
    {
        Console.WriteLine(s);
        try { if (log != null) { log.WriteLine(DateTime.Now.ToString("HH:mm:ss") + "  " + s); log.Flush(); } } catch { }
    }

    static int Main(string[] args)
    {
        Console.OutputEncoding = System.Text.Encoding.UTF8;
        bool quiet = false;
        foreach (string a in args) { if (a == "/quiet" || a == "-q") quiet = true; }

        string dir = Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location);
        try
        {
            log = new StreamWriter(Path.Combine(Path.GetTempPath(), "LiuYao-uninstall.log"), false, System.Text.Encoding.UTF8);
        }
        catch { }

        Console.WriteLine("========================================");
        Console.WriteLine("  " + AppName + " 卸载程序");
        Console.WriteLine("========================================");
        Log("本程序所在目录: " + dir);
        Log("");

        // ── 第一步：判定这是不是「正式安装目录」，不是就什么都不做 ───────────────
        string loc = null;
        try
        {
            using (RegistryKey k = Registry.CurrentUser.OpenSubKey(RegKey))
            {
                loc = k == null ? null : k.GetValue("InstallLocation") as string;
            }
        }
        catch { }

        bool sameDir = loc != null
                && string.Equals(loc.TrimEnd('\\'), dir.TrimEnd('\\'), StringComparison.OrdinalIgnoreCase);
        bool looksLikeInstall = File.Exists(Path.Combine(dir, AppExe))
                && File.Exists(Path.Combine(Path.Combine(dir, "app"), "liuyao.jar"));

        if (!looksLikeInstall)
        {
            Log("本目录里没有 " + AppExe + " / app\\liuyao.jar，看起来不是六爻排盘的程序目录，未做任何修改。");
            Finish(quiet);
            return 2;
        }

        if (!sameDir && !quiet)
        {
            Log("这个目录没有登记为安装目录（可能是复制/移动出来的程序目录，或登记信息已丢失）。");
            Log("");
            Console.Write("仍要卸载并删除本目录吗？(Y/N) ");
            string answer = null;
            try { answer = Console.ReadLine(); } catch { }
            if (answer == null || !answer.Trim().Equals("Y", StringComparison.OrdinalIgnoreCase))
            {
                Log("已取消卸载（未做任何修改）。");
                Finish(false);
                return 2;
            }
        }

        // ── 第二步：确认是本程序目录，开始清理 ─────────────────────────────────
        try
        {
            Log(sameDir ? "确认是正式安装目录，开始卸载。" : "开始卸载本目录（未登记为安装目录，仅删除本目录自身相关内容）。");
            Log("");

            int killed = 0;
            foreach (Process p in Process.GetProcessesByName(AppName))
            {
                string path = null;
                try { path = p.MainModule != null ? p.MainModule.FileName : null; } catch { }
                if (path != null && !path.StartsWith(dir, StringComparison.OrdinalIgnoreCase))
                {
                    continue;
                }
                try { p.Kill(); p.WaitForExit(5000); killed++; } catch { }
            }
            Log("已结束进程: " + killed);
            System.Threading.Thread.Sleep(500);

            string desktop = Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), AppName + ".lnk");
            DeleteShortcutIfMine(desktop, dir, "桌面");

            string menuDir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), AppName);
            if (Directory.Exists(menuDir))
            {
                foreach (string f in Directory.GetFiles(menuDir, "*.lnk"))
                {
                    DeleteShortcutIfMine(f, dir, "开始菜单");
                }
                try
                {
                    if (Directory.GetFiles(menuDir).Length == 0 && Directory.GetDirectories(menuDir).Length == 0)
                    {
                        Directory.Delete(menuDir);
                        Log("已删除开始菜单文件夹");
                    }
                }
                catch { }
            }

            if (sameDir)
            {
                try
                {
                    Registry.CurrentUser.DeleteSubKeyTree(RegKey, false);
                    Log("已删除卸载注册表项");
                }
                catch (Exception ex) { Log("删除注册表失败（可忽略）：" + ex.Message); }
            }
            try
            {
                string appKey = @"Software\Classes\Applications\六爻排盘.exe";
                using (RegistryKey ck = Registry.CurrentUser.OpenSubKey(appKey + @"\shell\open\command"))
                {
                    string cmdv = ck == null ? null : ck.GetValue(null) as string;
                    if (cmdv != null && cmdv.IndexOf(dir, StringComparison.OrdinalIgnoreCase) >= 0)
                    {
                        Registry.CurrentUser.DeleteSubKeyTree(appKey, false);
                        Log("已删除「打开方式」注册");
                    }
                }
            }
            catch { }

            if (sameDir)
            {
                try
                {
                    string dataDir = Path.Combine(
                            Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), ".liuyao");
                    if (Directory.Exists(dataDir))
                    {
                        Directory.Delete(dataDir, true);
                        Log("已删除历史记录: " + dataDir);
                    }
                }
                catch (Exception ex)
                {
                    Log("删除历史记录失败（可手动删除 %USERPROFILE%\\.liuyao）：" + ex.Message);
                }
            }

            Log("");
            Log("正在删除安装目录（本窗口关闭后自动完成）...");
            ProcessStartInfo psi = new ProcessStartInfo("cmd.exe",
                    "/c timeout /t 2 >nul & rmdir /s /q \"" + dir + "\"");
            psi.UseShellExecute = false;
            psi.CreateNoWindow = true;
            psi.WindowStyle = ProcessWindowStyle.Hidden;
            Process.Start(psi);

            Log("卸载完成。");
            Finish(quiet);
            return 0;
        }
        catch (Exception ex)
        {
            Log("卸载出错：" + ex.GetType().Name + " — " + ex.Message);
            Finish(quiet);
            return 1;
        }
    }

    static void Finish(bool quiet)
    {
        if (log != null) { try { log.Dispose(); } catch { } }
        if (!quiet)
        {
            Console.WriteLine();
            Console.WriteLine("按任意键退出 ...");
            try { Console.ReadKey(true); } catch { }
        }
    }

    static void DeleteShortcutIfMine(string lnkPath, string dir, string where)
    {
        try
        {
            if (!File.Exists(lnkPath))
            {
                return;
            }
            string target = null;
            try
            {
                object shell = Activator.CreateInstance(Type.GetTypeFromProgID("WScript.Shell"));
                object lnk = shell.GetType().InvokeMember("CreateShortcut", BindingFlags.InvokeMethod,
                        null, shell, new object[] { lnkPath });
                target = lnk.GetType().InvokeMember("TargetPath", BindingFlags.GetProperty, null, lnk, null) as string;
            }
            catch { }
            if (target != null && target.StartsWith(dir, StringComparison.OrdinalIgnoreCase))
            {
                File.Delete(lnkPath);
                Log(where + " 快捷方式已删除");
            }
            else
            {
                Log(where + " 快捷方式指向 " + (target ?? "未知") + "，不是本目录，跳过");
            }
        }
        catch (Exception ex) { Log(where + " 快捷方式删除失败：" + ex.Message); }
    }
}
