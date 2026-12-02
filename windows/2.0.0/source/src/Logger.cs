using System;
using System.IO;
using System.Text;
using System.Threading;
using System.Windows.Forms;

namespace NebulaOS
{
    internal static class Logger
    {
        private static readonly object gate = new object();
        private static string logPath;

        public static void Init()
        {
            try
            {
                string dir = Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    "NebulaOS", "logs");
                Directory.CreateDirectory(dir);
                logPath = Path.Combine(dir, "app.log");
                Write("启动 星云 OS 2.0.0");
            }
            catch { logPath = null; }
        }

        public static void Write(string message)
        {
            if (logPath == null) return;
            try
            {
                lock (gate)
                {
                    File.AppendAllText(logPath,
                        DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + "  " + message + "\r\n",
                        Encoding.UTF8);
                }
            }
            catch { }
        }

        public static void Exception(string where, Exception ex)
        {
            Write(where + "：" + ex.GetType().Name + " - " + ex.Message);
            Write(ex.StackTrace ?? "");
        }

        public static void InstallCrashHandlers()
        {
            Application.SetUnhandledExceptionMode(UnhandledExceptionMode.CatchException);
            Application.ThreadException += (s, e) => Exception("UI 线程异常", e.Exception);
            AppDomain.CurrentDomain.UnhandledException += (s, e) =>
                Exception("未处理异常", e.ExceptionObject as Exception);
        }
    }
}
