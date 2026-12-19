using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Reflection;

// 六爻排盘 单文件安装器
// 把 app-image 的 zip 作为嵌入资源带在自身里，运行时解压到临时目录并调用其中的 安装.ps1。
class Installer
{
    static int Main(string[] args)
    {
        Console.OutputEncoding = System.Text.Encoding.UTF8;
        Console.WriteLine("========================================");
        Console.WriteLine("  六爻排盘 安装程序");
        Console.WriteLine("========================================");

        bool quiet = false;
        foreach (string a in args)
        {
            if (a == "/quiet" || a == "-q") quiet = true;
        }

        // 选一个可写目录：系统临时目录 → LOCALAPPDATA\Temp → exe 所在目录
        string temp = null;
        string[] roots = new string[] {
            Path.GetTempPath(),
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData) + @"\Temp",
            Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location)
        };
        foreach (string root in roots)
        {
            try
            {
                string cand = Path.Combine(root, "liuyao-setup-" + Guid.NewGuid().ToString("N").Substring(0, 8));
                Directory.CreateDirectory(cand);
                temp = cand;
                break;
            }
            catch { }
        }
        if (temp == null)
        {
            Console.WriteLine("找不到可写的临时目录，安装中止。");
            return 4;
        }
        int code = 0;
        try
        {
            Console.WriteLine("解压程序文件到临时目录 ...");
            Directory.CreateDirectory(temp);
            string zipPath = Path.Combine(temp, "payload.zip");
            using (Stream s = Assembly.GetExecutingAssembly().GetManifestResourceStream("payload.zip"))
            {
                if (s == null)
                {
                    Console.WriteLine("内部错误：安装包资源缺失");
                    return 2;
                }
                using (FileStream fs = File.Create(zipPath))
                {
                    s.CopyTo(fs);
                }
            }

            string appDir = Path.Combine(temp, "app");
            ZipFile.ExtractToDirectory(zipPath, appDir);
            File.Delete(zipPath);

            string script = Path.Combine(appDir, "安装.ps1");
            if (!File.Exists(script))
            {
                Console.WriteLine("内部错误：安装脚本缺失");
                return 3;
            }

            Console.WriteLine("开始安装（会创建快捷方式并写入卸载信息）...");
            Console.WriteLine();
            ProcessStartInfo psi = new ProcessStartInfo(
                "powershell.exe",
                "-NoProfile -ExecutionPolicy Bypass -File \"" + script + "\"");
            psi.UseShellExecute = false;
            Process p = Process.Start(psi);
            p.WaitForExit();
            code = p.ExitCode;
            Console.WriteLine();
            if (code == 0)
            {
                Console.WriteLine("安装完成：开始菜单与桌面已创建「六爻排盘」快捷方式。");
            }
            else
            {
                Console.WriteLine("安装脚本返回退出码 " + code + "，安装可能未完成。");
            }
        }
        catch (Exception ex)
        {
            Console.WriteLine("安装出错：" + ex.Message);
            code = 1;
        }
        finally
        {
            try { Directory.Delete(temp, true); } catch { }
        }

        if (!quiet)
        {
            Console.WriteLine();
            Console.WriteLine("按任意键退出 ...");
            try { Console.ReadKey(true); } catch { }
        }
        return code;
    }
}
