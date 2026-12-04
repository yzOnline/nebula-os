using System;
using System.Diagnostics;
using System.Net;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Windows.Forms;

namespace NebulaOS
{
    internal static class UpdateChecker
    {
        private const string ReleasesApi = "https://api.github.com/repos/yzOnline/nebula-os/releases?per_page=20";

        public static void CheckAsync(IWin32Window owner)
        {
            Task.Run(() =>
            {
                try
                {
                    ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12;
                    string json;
                    using (var wc = new WebClient())
                    {
                        wc.Headers["User-Agent"] = "NebulaOS-Desktop";
                        wc.Headers["Accept"] = "application/vnd.github+json";
                        json = wc.DownloadString(ReleasesApi);
                    }
                    Version latest = null;
                    string tag = null;
                    foreach (Match m in Regex.Matches(json, "\"tag_name\"\\s*:\\s*\"desktop-v([0-9]+(?:\\.[0-9]+){1,3})\""))
                    {
                        Version v;
                        if (Version.TryParse(m.Groups[1].Value, out v) && (latest == null || v > latest))
                        {
                            latest = v;
                            tag = "desktop-v" + m.Groups[1].Value;
                        }
                    }
                    if (latest == null) return;
                    var current = new Version(2, 0, 2);
                    if (latest <= current) return;
                    owner.AsSynchronize(() =>
                    {
                        var r = MessageBox.Show(owner,
                            "检测到 Windows 版新版本 " + latest + "（当前 " + current + "）。\n\n是否打开 GitHub 下载页更新？\n选择“否”可稍后再说。",
                            "星云 OS 更新", MessageBoxButtons.YesNo, MessageBoxIcon.Information, MessageBoxDefaultButton.Button2);
                        if (r == DialogResult.Yes)
                        {
                            Process.Start("https://github.com/yzOnline/nebula-os/releases/tag/" + tag);
                        }
                    });
                }
                catch (Exception ex) { Logger.Exception("更新检查失败", ex); }
            });
        }

        private static void AsSynchronize(this IWin32Window owner, Action action)
        {
            var f = owner as Form;
            if (f != null && f.IsHandleCreated) f.BeginInvoke(action);
            else action();
        }
    }
}
