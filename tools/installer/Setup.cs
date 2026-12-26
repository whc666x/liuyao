using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Threading;
using System.Windows.Forms;
using Microsoft.Win32;

// 六爻排盘 安装程序（WinForms 图形界面，内嵌 app-image 压缩包）
// 功能：选择安装目录 · 可选桌面快捷方式 · 安装进度 · 可选安装日志（桌面，仅保留一份）· 写入卸载信息
namespace LiuYaoSetup
{
    static class Program
    {
        [STAThread]
        static void Main(string[] args)
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            bool silent = false;
            if (args != null)
            {
                foreach (string a in args)
                {
                    if (string.Equals(a, "/silent", StringComparison.OrdinalIgnoreCase)
                        || string.Equals(a, "-silent", StringComparison.OrdinalIgnoreCase))
                    {
                        silent = true;
                    }
                }
            }
            Application.Run(new SetupForm(silent));
        }
    }

    class SetupForm : Form
    {
        const string AppName = "六爻排盘";
        const string AppExe = "六爻排盘.exe";
        const string UninstallerExe = "卸载器.exe";
        const string Version = "0.0.34";
        const string RegKey = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\LiuYao";

        private TextBox dirBox;
        private CheckBox desktopBox;
        private CheckBox logBox;
        private ProgressBar bar;
        private Label status;
        private Button installBtn;
        private Button closeBtn;
        private bool busy;
        private readonly bool silent;

        public SetupForm()
            : this(false)
        {
        }

        public SetupForm(bool silent)
        {
            this.silent = silent;
            Text = AppName + " 安装程序 v" + Version;
            FormBorderStyle = FormBorderStyle.FixedDialog;
            MaximizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;
            ClientSize = new Size(560, 350);
            Font = new Font("Microsoft YaHei UI", 9f);
            BackColor = Color.FromArgb(251, 247, 238);

            Label title = new Label();
            title.Text = AppName + " 安装程序";
            title.Font = new Font("Microsoft YaHei UI", 15f, FontStyle.Bold);
            title.ForeColor = Color.FromArgb(42, 37, 31);
            title.AutoSize = true;
            title.Location = new Point(24, 18);
            Controls.Add(title);

            Label ver = new Label();
            ver.Text = "版本 " + Version;
            ver.ForeColor = Color.FromArgb(128, 116, 99);
            ver.AutoSize = true;
            ver.Location = new Point(28, 58);
            Controls.Add(ver);

            Label l1 = new Label();
            l1.Text = "安装位置";
            l1.AutoSize = true;
            l1.Location = new Point(28, 96);
            Controls.Add(l1);

            dirBox = new TextBox();
            dirBox.Location = new Point(100, 92);
            dirBox.Size = new Size(340, 26);
            dirBox.Text = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs", "LiuYao");
            Controls.Add(dirBox);

            Button browse = new Button();
            browse.Text = "浏览...";
            browse.Location = new Point(448, 90);
            browse.Size = new Size(84, 28);
            browse.Click += delegate
            {
                using (FolderBrowserDialog dlg = new FolderBrowserDialog())
                {
                    dlg.Description = "选择安装目录";
                    dlg.SelectedPath = dirBox.Text;
                    if (dlg.ShowDialog(this) == DialogResult.OK)
                    {
                        dirBox.Text = Path.Combine(dlg.SelectedPath, "LiuYao");
                    }
                }
            };
            Controls.Add(browse);

            desktopBox = new CheckBox();
            desktopBox.Text = "创建桌面快捷方式";
            desktopBox.Checked = true;
            desktopBox.AutoSize = true;
            desktopBox.Location = new Point(100, 134);
            Controls.Add(desktopBox);

            logBox = new CheckBox();
            logBox.Text = "写入安装日志（桌面，覆盖上一份）";
            logBox.Checked = true;
            logBox.AutoSize = true;
            logBox.Location = new Point(100, 164);
            Controls.Add(logBox);

            status = new Label();
            status.Text = "准备就绪";
            status.ForeColor = Color.FromArgb(128, 116, 99);
            status.AutoSize = true;
            status.Location = new Point(28, 206);
            Controls.Add(status);

            bar = new ProgressBar();
            bar.Location = new Point(28, 232);
            bar.Size = new Size(504, 22);
            bar.Minimum = 0;
            bar.Maximum = 100;
            Controls.Add(bar);

            installBtn = new Button();
            installBtn.Text = "开始安装";
            installBtn.Location = new Point(330, 280);
            installBtn.Size = new Size(100, 34);
            installBtn.BackColor = Color.FromArgb(178, 58, 47);
            installBtn.ForeColor = Color.White;
            installBtn.FlatStyle = FlatStyle.Flat;
            installBtn.Click += delegate { StartInstall(); };
            Controls.Add(installBtn);

            closeBtn = new Button();
            closeBtn.Text = "退出";
            closeBtn.Location = new Point(438, 280);
            closeBtn.Size = new Size(94, 34);
            closeBtn.Click += delegate { Close(); };
            Controls.Add(closeBtn);

            FormClosing += delegate(object s, FormClosingEventArgs e)
            {
                if (busy)
                {
                    e.Cancel = true;
                }
            };
            if (this.silent)
            {
                // 应用内更新：静默模式，启动即按默认选项安装
                this.Shown += delegate { StartInstall(); };
            }
        }

        private readonly List<string> logLines = new List<string>();
        private string logPath;

        private void Log(string s)
        {
            logLines.Add(DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + "  " + s);
        }

        private void SetProgress(int percent, string text)
        {
            bar.Value = Math.Max(0, Math.Min(100, percent));
            status.Text = text;
            Application.DoEvents();
        }

        private void StartInstall()
        {
            string target = dirBox.Text.Trim();
            if (target.Length == 0)
            {
                MessageBox.Show(this, "请选择安装位置。", AppName, MessageBoxButtons.OK, MessageBoxIcon.Warning);
                return;
            }
            try
            {
                target = Path.GetFullPath(target);
            }
            catch
            {
                MessageBox.Show(this, "安装路径不合法。", AppName, MessageBoxButtons.OK, MessageBoxIcon.Warning);
                return;
            }
            busy = true;
            installBtn.Enabled = false;
            closeBtn.Enabled = false;
            dirBox.Enabled = false;
            desktopBox.Enabled = false;
            logBox.Enabled = false;
            logLines.Clear();
            Log("开始安装 " + AppName + " v" + Version);
            Log("安装目录: " + target);
            Log("桌面快捷方式: " + (desktopBox.Checked ? "是" : "否"));
            Install(target);
        }

        private void Install(string target)
        {
            string temp = null;
            bool ok = false;
            try
            {
                SetProgress(5, "解压安装文件 ...");
                temp = Path.Combine(Path.GetTempPath(), "liuyao-setup-" + Guid.NewGuid().ToString("N").Substring(0, 8));
                Directory.CreateDirectory(temp);
                string zip = Path.Combine(temp, "payload.zip");
                using (Stream s = Assembly.GetExecutingAssembly().GetManifestResourceStream("payload.zip"))
                {
                    if (s == null) throw new IOException("安装包内嵌资源缺失");
                    using (FileStream fs = File.Create(zip)) { s.CopyTo(fs); }
                }
                string src = Path.Combine(temp, "app");
                Directory.CreateDirectory(src);
                ZipFile.ExtractToDirectory(zip, src);
                Log("解压完成");

                SetProgress(20, "停止正在运行的程序 ...");
                foreach (Process p in Process.GetProcessesByName("六爻排盘"))
                {
                    try { p.Kill(); p.WaitForExit(5000); Log("结束进程 " + p.Id); } catch { }
                }
                // 也结束安装在目标目录里的其他进程（例如直接跑的 java）
                foreach (Process p in Process.GetProcesses())
                {
                    try
                    {
                        string path = p.MainModule.FileName;
                        if (path != null && path.StartsWith(target, StringComparison.OrdinalIgnoreCase))
                        {
                            p.Kill();
                            p.WaitForExit(5000);
                            Log("结束进程(路径) " + p.Id + " " + path);
                        }
                    }
                    catch { }
                }
                Thread.Sleep(600);

                SetProgress(30, "复制文件到 " + target + " ...");
                Directory.CreateDirectory(target);
                string[] files = Directory.GetFiles(src, "*", SearchOption.AllDirectories);
                int done = 0;
                foreach (string f in files)
                {
                    string rel = f.Substring(src.Length).TrimStart('\\');
                    string to = Path.Combine(target, rel);
                    string dir = Path.GetDirectoryName(to);
                    if (!Directory.Exists(dir)) Directory.CreateDirectory(dir);
                    // 旧文件可能是只读的（jpackage 生成的 exe 带 ReadOnly），先去掉只读再覆盖
                    if (File.Exists(to))
                    {
                        try
                        {
                            FileAttributes at = File.GetAttributes(to);
                            if ((at & FileAttributes.ReadOnly) != 0)
                            {
                                File.SetAttributes(to, at & ~FileAttributes.ReadOnly);
                            }
                        }
                        catch { }
                    }
                    File.Copy(f, to, true);
                    // 复制后清掉只读，避免下次升级再失败
                    try { File.SetAttributes(to, FileAttributes.Normal); } catch { }
                    done++;
                    if (done % 5 == 0 || done == files.Length)
                    {
                        SetProgress(30 + (int)(50.0 * done / Math.Max(1, files.Length)), "复制文件 ... " + done + "/" + files.Length);
                    }
                }
                Log("复制文件完成: " + files.Length + " 个");
                // 清理旧版残留的 .ps1 安装/卸载脚本
                foreach (string legacy in new string[] { "安装.ps1", "卸载.ps1" })
                {
                    try
                    {
                        string lp = Path.Combine(target, legacy);
                        if (File.Exists(lp))
                        {
                            File.SetAttributes(lp, FileAttributes.Normal);
                            File.Delete(lp);
                            Log("删除旧脚本 " + legacy);
                        }
                    }
                    catch { }
                }
                bar.Value = 85;

                string exe = Path.Combine(target, AppExe);
                string unins = Path.Combine(target, UninstallerExe);
                if (!File.Exists(exe)) throw new IOException("目标目录缺少 " + AppExe);

                SetProgress(88, "创建快捷方式 ...");
                bool anyShortcut = false;
                if (desktopBox.Checked)
                {
                    string desktop = Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
                    Shortcut(Path.Combine(desktop, AppName + ".lnk"), exe, target);
                    anyShortcut = true;
                }
                string startMenu = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), AppName);
                Directory.CreateDirectory(startMenu);
                Shortcut(Path.Combine(startMenu, AppName + ".lnk"), exe, target);
                if (File.Exists(unins))
                {
                    Shortcut(Path.Combine(startMenu, "卸载" + AppName + ".lnk"), unins, target);
                }
                Log("快捷方式创建完成（开始菜单" + (anyShortcut ? " + 桌面" : "") + "）");

                SetProgress(94, "写入卸载信息 ...");
                using (RegistryKey k = Registry.CurrentUser.CreateSubKey(RegKey))
                {
                    k.SetValue("DisplayName", AppName);
                    k.SetValue("DisplayVersion", Version);
                    k.SetValue("Publisher", "LiuYao");
                    k.SetValue("InstallLocation", target);
                    k.SetValue("DisplayIcon", exe + ",0");
                    k.SetValue("UninstallString", "\"" + unins + "\"");
                    k.SetValue("NoModify", 1, RegistryValueKind.DWord);
                    k.SetValue("NoRepair", 1, RegistryValueKind.DWord);
                }
                Log("卸载信息写入完成");

                ok = true;
                SetProgress(100, "安装完成");
                Log("安装完成");
                installBtn.Text = "完成";
                installBtn.Enabled = true;
                if (!this.silent)
                {
                    MessageBox.Show(this, "安装完成：" + exe + "\n\n" + (desktopBox.Checked ? "桌面快捷方式已创建。\n" : "")
                            + "卸载：设置 → 应用 → " + AppName + " → 卸载", AppName,
                            MessageBoxButtons.OK, MessageBoxIcon.Information);
                    installBtn.Click += delegate { Close(); };
                }
            }
            catch (Exception ex)
            {
                Log("安装失败: " + ex.Message);
                if (!this.silent)
                {
                    MessageBox.Show(this, "安装失败：" + ex.Message, AppName, MessageBoxButtons.OK, MessageBoxIcon.Error);
                }
                installBtn.Enabled = true;
            }
            finally
            {
                if (temp != null)
                {
                    try { Directory.Delete(temp, true); } catch { }
                }
                if (logBox.Checked)
                {
                    try
                    {
                        string desktopDir = Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
                        logPath = Path.Combine(desktopDir, "六爻排盘-安装日志.txt");
                        File.WriteAllLines(logPath, logLines.ToArray(), System.Text.Encoding.UTF8);
                    }
                    catch { }
                }
                busy = false;
                closeBtn.Enabled = true;
                if (this.silent)
                {
                    // 静默模式：安装（或失败）结束后自动关闭窗口
                    try { this.Close(); } catch { }
                }
            }
        }

        private void Shortcut(string lnkPath, string exe, string workDir)
        {
            object shell = Activator.CreateInstance(Type.GetTypeFromProgID("WScript.Shell"));
            object lnk = shell.GetType().InvokeMember("CreateShortcut", BindingFlags.InvokeMethod, null, shell, new object[] { lnkPath });
            Type lt = lnk.GetType();
            lt.InvokeMember("TargetPath", BindingFlags.SetProperty, null, lnk, new object[] { exe });
            lt.InvokeMember("WorkingDirectory", BindingFlags.SetProperty, null, lnk, new object[] { workDir });
            lt.InvokeMember("IconLocation", BindingFlags.SetProperty, null, lnk, new object[] { exe + ",0" });
            lt.InvokeMember("Description", BindingFlags.SetProperty, null, lnk, new object[] { AppName });
            lt.InvokeMember("Save", BindingFlags.InvokeMethod, null, lnk, null);
        }
    }
}
