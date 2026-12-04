using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Text;

namespace NebulaOS
{
    internal sealed class AppInfo
    {
        public string Name;
        public string Description;
        public string Glyph;
        public string Kind;

        public AppInfo(string name, string desc, string glyph, string kind)
        {
            Name = name; Description = desc; Glyph = glyph; Kind = kind;
        }
    }

    internal sealed class EngineInfo
    {
        public string Name;
        public int Level;
        public string Tag;
        public string Description;

        public EngineInfo(string name, int level, string tag, string desc)
        {
            Name = name; Level = level; Tag = tag; Description = desc;
        }
    }

    internal static class JavaBridge
    {
        public static bool Online { get; private set; }
        public static string Version { get; private set; } = "offline";
        public static string Error { get; private set; } = "";
        public static List<AppInfo> Apps { get; } = new List<AppInfo>();
        public static List<EngineInfo> Engines { get; } = new List<EngineInfo>();

        public static void Load()
        {
            Apps.Clear();
            Engines.Clear();
            Online = false;
            try
            {
                string home = AppDomain.CurrentDomain.BaseDirectory;
                string java = Path.Combine(home, "jre", "bin", "java.exe");
                if (!File.Exists(java)) java = "java";
                string jar = Path.Combine(home, "java", "NebulaBridge.jar");
                if (!File.Exists(jar)) { Error = "missing NebulaBridge.jar"; return; }

                var psi = new ProcessStartInfo(java, "-Dfile.encoding=UTF-8 -cp \"" + jar + "\" NebulaBridge")
                {
                    UseShellExecute = false,
                    CreateNoWindow = true,
                    RedirectStandardOutput = true,
                    RedirectStandardError = true,
                    StandardOutputEncoding = Encoding.UTF8,
                    StandardErrorEncoding = Encoding.UTF8,
                    WorkingDirectory = home
                };
                using (var p = Process.Start(psi))
                {
                    if (p == null) { Error = "java did not start"; return; }
                    string stdout = p.StandardOutput.ReadToEnd();
                    string stderr = p.StandardError.ReadToEnd();
                    if (!p.WaitForExit(6000))
                    {
                        try { p.Kill(); } catch { }
                        Error = "java timeout";
                        return;
                    }
                    if (p.ExitCode != 0)
                    {
                        Error = "java exit " + p.ExitCode + ": " + stderr.Trim();
                        return;
                    }
                    foreach (string raw in stdout.Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries))
                    {
                        string[] f = raw.Split('|');
                        if (f.Length >= 2 && f[0] == "HELLO")
                        {
                            Online = true;
                            Version = f.Length > 2 ? f[2] : "2.0.0";
                        }
                        else if (f.Length >= 5 && f[0] == "ENGINE")
                        {
                            Engines.Add(new EngineInfo(f[1], int.Parse(f[2]), f[3], f[4]));
                        }
                        else if (f.Length >= 5 && f[0] == "APP")
                        {
                            Apps.Add(new AppInfo(f[1], f[2], f[3], f[4]));
                        }
                    }
                    if (Apps.Count == 0 || Engines.Count == 0)
                    {
                        Online = false;
                        Error = "java returned incomplete catalog";
                    }
                }
            }
            catch (Exception ex)
            {
                Online = false;
                Error = ex.Message;
            }
        }
    }

    internal static class CoreBridge
    {
        public static bool Online { get; private set; }
        public static string Version { get; private set; } = "offline";
        public static string Error { get; private set; } = "";

        [System.Runtime.InteropServices.DllImport("NebulaCore.dll", CallingConvention = System.Runtime.InteropServices.CallingConvention.Cdecl, CharSet = System.Runtime.InteropServices.CharSet.Ansi)]
        private static extern IntPtr nebula_version();

        [System.Runtime.InteropServices.DllImport("NebulaCore.dll", CallingConvention = System.Runtime.InteropServices.CallingConvention.Cdecl)]
        private static extern int nebula_engine_score(int engine, int load);

        [System.Runtime.InteropServices.DllImport("NebulaCore.dll", CallingConvention = System.Runtime.InteropServices.CallingConvention.Cdecl, CharSet = System.Runtime.InteropServices.CharSet.Ansi)]
        private static extern uint nebula_hash(string text);

        public static void Load()
        {
            try
            {
                IntPtr p = nebula_version();
                Version = System.Runtime.InteropServices.Marshal.PtrToStringAnsi(p) ?? "2.0.0";
                Online = true;
            }
            catch (Exception ex)
            {
                Online = false;
                Version = "offline";
                Error = ex.Message;
            }
        }

        public static int EngineScore(int engine, int load)
        {
            if (!Online) return 50 + engine * 8 - load / 10;
            try { return nebula_engine_score(engine, load); }
            catch { return 50 + engine * 8 - load / 10; }
        }

        public static uint Hash(string text)
        {
            if (!Online) return 0;
            try { return nebula_hash(text); }
            catch { return 0; }
        }
    }
}
