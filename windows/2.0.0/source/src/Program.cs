using System;
using System.Windows.Forms;

namespace NebulaOS
{
    internal static class Program
    {
        [STAThread]
        private static void Main()
        {
            Logger.Init();
            Logger.InstallCrashHandlers();
            try
            {
                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);
                Application.Run(new NebulaShell());
            }
            catch (Exception ex)
            {
                Logger.Exception("启动失败", ex);
                MessageBox.Show("星云 OS 启动失败：" + ex.Message +
                    "\n\n日志已写入 %LOCALAPPDATA%\\NebulaOS\\logs\\app.log",
                    "星云 OS", MessageBoxButtons.OK, MessageBoxIcon.Error);
            }
        }
    }
}
