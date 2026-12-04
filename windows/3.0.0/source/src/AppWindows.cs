using System;
using System.Collections.Generic;
using System.Data;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Windows.Forms;

namespace NebulaOS
{
    internal static class Ui
    {
        public static Label Text(string text, float size = 9.5f, Color? color = null, bool bold = false)
        {
            return new Label
            {
                Text = text,
                AutoSize = false,
                Font = Theme.Font(size, bold ? FontStyle.Bold : FontStyle.Regular),
                ForeColor = color ?? Theme.Ink,
                BackColor = Color.Transparent,
                TextAlign = ContentAlignment.MiddleLeft
            };
        }

        public static GlowButton Button(string text, string glyph = "", EventHandler click = null, int width = 120)
        {
            var b = new GlowButton { Text = text, Glyph = glyph, Width = width, Height = 38 };
            if (click != null) b.Click += click;
            return b;
        }

        public static void Section(Panel parent, string title, string sub, int top)
        {
            var t = Text(title, 14f, Theme.Ink, true);
            t.SetBounds(0, top, parent.Width - 20, 30);
            parent.Controls.Add(t);
            if (!string.IsNullOrEmpty(sub))
            {
                var s = Text(sub, 8.5f, Theme.Muted);
                s.SetBounds(0, top + 30, parent.Width - 20, 22);
                parent.Controls.Add(s);
            }
        }

        public static RoundedPanel Card(int x, int y, int w, int h, Color? fill = null)
        {
            return new RoundedPanel
            {
                Location = new Point(x, y),
                Size = new Size(w, h),
                Radius = 12,
                FillColor = fill ?? Color.FromArgb(20, 35, 60),
                BorderColor = Color.FromArgb(50, 70, 110)
            };
        }

        public static string FormatBytes(long bytes)
        {
            string[] units = { "B", "KB", "MB", "GB", "TB" };
            double v = bytes;
            int u = 0;
            while (v >= 1024 && u < units.Length - 1) { v /= 1024; u++; }
            return (u == 0 ? v.ToString("0") : v.ToString("0.0")) + " " + units[u];
        }
    }

    internal sealed class ThisPcWindow : NebulaWindow
    {
        public ThisPcWindow(NebulaShell shell) : base("此电脑")
        {
            Body.Controls.Add(new Label
            {
                Text = "设备与驱动器",
                Font = Theme.Font(15f, FontStyle.Bold),
                ForeColor = Theme.Ink,
                BackColor = Color.Transparent,
                Height = 36,
                Dock = DockStyle.Top
            });

            var hint = Ui.Text("管理这台电脑本身。资源管理器只是「此电脑」中的一个入口。", 8.5f, Theme.Muted);
            hint.Dock = DockStyle.Top; hint.Height = 24;
            Body.Controls.Add(hint);

            var list = new FlowLayoutPanel
            {
                Dock = DockStyle.Fill,
                AutoScroll = true,
                FlowDirection = FlowDirection.TopDown,
                WrapContents = false,
                Padding = new Padding(0, 12, 0, 0),
                BackColor = Color.Transparent
            };
            Body.Controls.Add(list);
            list.SendToBack();

            try
            {
                foreach (var d in DriveInfo.GetDrives())
                {
                    string label = d.IsReady ? d.VolumeLabel : "";
                    string text = d.Name + (string.IsNullOrEmpty(label) ? "" : "  " + label) +
                                  (d.IsReady ? "     " + Ui.FormatBytes(d.TotalSize - d.AvailableFreeSpace) + " / " + Ui.FormatBytes(d.TotalSize) : "");
                    var card = Ui.Card(0, 0, Body.Width - 40, 58);
                    card.Margin = new Padding(0, 0, 0, 8);
                    var lbl = Ui.Text(text, 10f, Theme.Ink, true);
                    lbl.SetBounds(18, 8, card.Width - 150, 40);
                    card.Controls.Add(lbl);
                    var open = Ui.Button("打开", "›", (s, e) => shell.OpenExplorer(d.Name), 82);
                    open.SetBounds(card.Width - 98, 10, 82, 34);
                    card.Controls.Add(open);
                    list.Controls.Add(card);
                }
            }
            catch (Exception ex)
            {
                list.Controls.Add(Ui.Text("读取驱动器失败：" + ex.Message, 9f, Theme.Bad));
            }

            var actions = new FlowLayoutPanel { Dock = DockStyle.Bottom, Height = 46, FlowDirection = FlowDirection.LeftToRight, BackColor = Color.Transparent };
            actions.Controls.Add(Ui.Button("打开资源管理器", "🗂", (s, e) => shell.OpenApp("explorer"), 160));
            actions.Controls.Add(Ui.Button("刷新", "↻", (s, e) => { CloseWindow(); shell.OpenApp("thispc"); }, 100));
            Body.Controls.Add(actions);
        }
    }

    internal sealed class ExplorerWindow : NebulaWindow
    {
        private readonly TextBox pathBox;
        private readonly ListView list;
        private string current;

        public ExplorerWindow(NebulaShell shell, string start = null) : base("资源管理器")
        {
            current = start ?? Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);

            var top = new Panel { Dock = DockStyle.Top, Height = 44, BackColor = Color.Transparent };
            Body.Controls.Add(top);
            var back = Ui.Button("←", "", (s, e) => GoUp(), 42);
            back.SetBounds(0, 4, 42, 34);
            var up = Ui.Button("↑", "", (s, e) => GoUp(), 42);
            up.SetBounds(48, 4, 42, 34);
            pathBox = new TextBox
            {
                ReadOnly = true,
                Font = Theme.Font(9f),
                BackColor = Color.FromArgb(8, 16, 30),
                ForeColor = Theme.Ink,
                BorderStyle = BorderStyle.FixedSingle
            };
            pathBox.SetBounds(98, 4, top.Width - 104, 34);
            top.Controls.Add(back); top.Controls.Add(up); top.Controls.Add(pathBox);

            list = new ListView
            {
                Dock = DockStyle.Fill,
                View = View.Details,
                FullRowSelect = true,
                BackColor = Color.FromArgb(10, 18, 32),
                ForeColor = Theme.Ink,
                BorderStyle = BorderStyle.None,
                Font = Theme.Font(9f)
            };
            list.Columns.Add("名称", 320);
            list.Columns.Add("类型", 130);
            list.Columns.Add("大小", 110);
            list.DoubleClick += (s, e) => OpenSelected();
            Body.Controls.Add(list);
            list.SendToBack();
            Navigate(current);
        }

        private void GoUp()
        {
            try
            {
                var parent = Directory.GetParent(current);
                if (parent != null) Navigate(parent.FullName);
            }
            catch { }
        }

        private void Navigate(string path)
        {
            try
            {
                var di = new DirectoryInfo(path);
                if (!di.Exists) return;
                current = di.FullName;
                pathBox.Text = current;
                list.Items.Clear();
                foreach (var d in di.GetDirectories().OrderBy(x => x.Name))
                {
                    var item = new ListViewItem(d.Name);
                    item.SubItems.Add("文件夹");
                    item.SubItems.Add("");
                    item.Tag = d.FullName;
                    item.ForeColor = Color.FromArgb(130, 190, 255);
                    list.Items.Add(item);
                }
                foreach (var f in di.GetFiles().OrderBy(x => x.Name))
                {
                    var item = new ListViewItem(f.Name);
                    item.SubItems.Add(f.Extension);
                    item.SubItems.Add(Ui.FormatBytes(f.Length));
                    item.Tag = f.FullName;
                    list.Items.Add(item);
                }
            }
            catch (Exception ex)
            {
                MessageBox.Show("无法打开：" + ex.Message, "星云 OS", MessageBoxButtons.OK, MessageBoxIcon.Warning);
            }
        }

        private void OpenSelected()
        {
            if (list.SelectedItems.Count == 0) return;
            string path = list.SelectedItems[0].Tag as string;
            if (string.IsNullOrEmpty(path)) return;
            if (Directory.Exists(path)) Navigate(path);
            else
            {
                try { Process.Start(new ProcessStartInfo(path) { UseShellExecute = true }); }
                catch (Exception ex) { MessageBox.Show(ex.Message, "星云 OS"); }
            }
        }
    }

    internal sealed class SettingsWindow : NebulaWindow
    {
        public SettingsWindow(NebulaShell shell) : base("设置")
        {
            Body.AutoScroll = true;
            var panel = new Panel { Dock = DockStyle.Top, Height = 760, Width = Math.Max(400, Body.ClientSize.Width), BackColor = Color.Transparent };
            Body.Controls.Add(panel);

            Ui.Section(panel, "个性化", "壁纸与桌面外观", 0);
            var wall = new FlowLayoutPanel { Location = new Point(0, 58), Size = new Size(panel.Width - 20, 54), BackColor = Color.Transparent };
            string[] names = { "星云原图", "深海", "蓝紫", "极光", "暮色" };
            for (int i = 0; i < names.Length; i++)
            {
                int idx = i;
                var b = Ui.Button(names[i], "", (s, e) => shell.SetWallpaper(idx), 104);
                b.Margin = new Padding(0, 0, 8, 0);
                wall.Controls.Add(b);
            }
            panel.Controls.Add(wall);

            Ui.Section(panel, "用户权限", "Lv.1–Lv.5 可设置；Lv.6 为系统保留", 130);
            var level = new ComboBox
            {
                DropDownStyle = ComboBoxStyle.DropDownList,
                Font = Theme.Font(10f),
                BackColor = Color.FromArgb(12, 22, 40),
                ForeColor = Theme.Ink,
                Location = new Point(0, 188),
                Width = 260
            };
            foreach (string name in new[] { "Lv.1 访客", "Lv.2 标准用户", "Lv.3 信任用户", "Lv.4 管理员", "Lv.5 超级管理员" })
                level.Items.Add(name);
            level.SelectedIndex = Math.Max(0, Math.Min(4, shell.CurrentLevel - 1));
            panel.Controls.Add(level);

            var locked = Ui.Text("Lv.6 系统级 · 系统保留，用户不可设置", 8.5f, Theme.Muted);
            locked.SetBounds(0, 222, panel.Width - 20, 24);
            panel.Controls.Add(locked);

            var save = Ui.Button("保存权限等级", "✓", (s, e) => shell.SetLevel(level.SelectedIndex + 1), 170);
            save.Location = new Point(0, 252);
            panel.Controls.Add(save);

            Ui.Section(panel, "开发者选项", "关于系统连续点击图标 3 次可开启", 314);
            var dev = new CheckBox
            {
                Text = "启用开发者模式",
                Font = Theme.Font(9.5f),
                ForeColor = Theme.Ink,
                BackColor = Color.Transparent,
                Location = new Point(0, 370),
                Width = 300,
                Checked = shell.DeveloperMode,
                Enabled = shell.CurrentLevel >= 5
            };
            dev.CheckedChanged += (s, e) => shell.SetDeveloperMode(dev.Checked);
            panel.Controls.Add(dev);

            var info = Ui.Text("版本 3.0.0 Final · C# UI / C++ 核心 / Java 桥  " +
                               (shell.DeveloperMode ? "开发者模式已开启" : "标准模式"), 8.5f, Theme.Muted);
            info.SetBounds(0, 404, panel.Width - 20, 26);
            panel.Controls.Add(info);

            Ui.Section(panel, "系统状态", "运行时与语言栈", 456);
            var core = Ui.Text("C++ 核心：" + (CoreBridge.Online ? "在线 · " + CoreBridge.Version : "离线 · " + CoreBridge.Error), 9f, CoreBridge.Online ? Theme.Good : Theme.Bad);
            core.SetBounds(0, 512, panel.Width - 20, 24);
            panel.Controls.Add(core);
            var java = Ui.Text("Java 桥：" + (JavaBridge.Online ? "在线 · " + JavaBridge.Version : "离线 · " + JavaBridge.Error), 9f, JavaBridge.Online ? Theme.Good : Theme.Bad);
            java.SetBounds(0, 540, panel.Width - 20, 24);
            panel.Controls.Add(java);
        }
    }

    internal sealed class AboutWindow : NebulaWindow
    {
        private int clicks;
        private DateTime lastClick = DateTime.MinValue;
        private readonly Label status;

        public AboutWindow(NebulaShell shell) : base("关于系统")
        {
            var icon = new PictureBox
            {
                Image = shell.Icon == null ? null : shell.Icon.ToBitmap(),
                Size = new Size(96, 96),
                Location = new Point(0, 4),
                SizeMode = PictureBoxSizeMode.Zoom,
                BackColor = Color.Transparent,
                Cursor = Cursors.Hand
            };
            icon.Click += (s, e) =>
            {
                if ((DateTime.Now - lastClick).TotalSeconds > 2) clicks = 0;
                lastClick = DateTime.Now;
                clicks++;
                if (clicks >= 3)
                {
                    clicks = 0;
                    shell.EnableDeveloperMode();
                    status.Text = "开发者模式已开启，可在设置中查看开发者选项。";
                    status.ForeColor = Theme.Good;
                }
                else status.Text = "再点击 " + (3 - clicks) + " 次开启开发者模式";
            };
            Body.Controls.Add(icon);

            var title = Ui.Text("星云 OS", 20f, Theme.Ink, true);
            title.SetBounds(116, 8, 300, 38);
            Body.Controls.Add(title);
            var ver = Ui.Text("3.0.0  ·  Desktop Edition", 10f, Theme.Accent, true);
            ver.SetBounds(116, 46, 340, 28);
            Body.Controls.Add(ver);
            var desc = Ui.Text("C# 桌面外壳 / C++ 原生核心 / Java 服务桥", 8.8f, Theme.Muted);
            desc.SetBounds(116, 74, 420, 24);
            Body.Controls.Add(desc);

            var line = new Panel { BackColor = Theme.Line, Location = new Point(0, 112), Size = new Size(Body.Width - 40, 1) };
            Body.Controls.Add(line);

            var info = Ui.Text(
                "版本：3.0.0\n" +
                "构建：Windows Desktop\n" +
                "C++ 核心：" + (CoreBridge.Online ? "在线" : "离线") + "\n" +
                "Java 桥：" + (JavaBridge.Online ? "在线" : "离线") + "\n" +
                "开发者模式：" + (shell.DeveloperMode ? "已开启" : "未开启") + "\n\n" +
                "手机版 1.0.4 已完成，桌面版从 3.0.0 起独立演进。", 9.2f, Theme.Ink);
            info.SetBounds(0, 126, Body.Width - 40, 190);
            Body.Controls.Add(info);

            status = Ui.Text("连续点击左上角图标 3 次可开启开发者模式", 8.8f, Theme.Muted);
            status.SetBounds(0, 330, Body.Width - 40, 26);
            Body.Controls.Add(status);
        }
    }

    internal sealed class EngineWindow : NebulaWindow
    {
        public EngineWindow(NebulaShell shell) : base("引擎中心")
        {
            var head = Ui.Text("NebulaCore 渲染引擎", 15f, Theme.Ink, true);
            head.SetBounds(0, 0, Body.Width - 30, 30);
            Body.Controls.Add(head);
            var sub = Ui.Text(shell.CurrentLevel >= 3 ? "Lv.3 信任用户可切换；评分由 C++ 核心实时计算。" : "需要 Lv.3 信任用户才能切换引擎。", 8.8f, Theme.Muted);
            sub.SetBounds(0, 30, Body.Width - 30, 24);
            Body.Controls.Add(sub);

            var list = new FlowLayoutPanel
            {
                Location = new Point(0, 66),
                Size = new Size(Body.Width - 30, Body.Height - 80),
                AutoScroll = true,
                FlowDirection = FlowDirection.TopDown,
                WrapContents = false,
                BackColor = Color.Transparent
            };
            Body.Controls.Add(list);
            list.SendToBack();

            var engines = JavaBridge.Engines.Count > 0 ? JavaBridge.Engines : FallbackEngines();
            for (int i = 0; i < engines.Count; i++)
            {
                int idx = i;
                var e = engines[i];
                var card = Ui.Card(0, 0, list.Width - 20, 82, Color.FromArgb(20, 36, 62));
                card.Margin = new Padding(0, 0, 0, 8);
                var name = Ui.Text(e.Name, 11f, Theme.Ink, true);
                name.SetBounds(16, 8, 220, 26);
                var tag = Ui.Text("Lv." + e.Level + " · " + e.Tag + " · " + e.Description, 8.3f, Theme.Muted);
                tag.SetBounds(16, 36, card.Width - 190, 34);
                var score = Ui.Text("C++ " + CoreBridge.EngineScore(idx, 35) + " 分", 9f, Theme.Accent, true);
                score.SetBounds(card.Width - 150, 8, 110, 24);
                var choose = Ui.Button(shell.EngineIndex == i ? "已启用" : "切换", "▶", (s, ev) =>
                {
                    if (shell.CurrentLevel < 3)
                    {
                        MessageBox.Show("需要 Lv.3 信任用户才能切换引擎。", "星云 OS", MessageBoxButtons.OK, MessageBoxIcon.Information);
                        return;
                    }
                    shell.SwitchEngine(idx);
                }, 92);
                choose.SetBounds(card.Width - 104, 42, 88, 32);
                choose.Enabled = shell.CurrentLevel >= 3;
                card.Controls.Add(name); card.Controls.Add(tag); card.Controls.Add(score); card.Controls.Add(choose);
                list.Controls.Add(card);
            }
        }

        private static List<EngineInfo> FallbackEngines()
        {
            return new List<EngineInfo>
            {
                new EngineInfo("微光引擎",1,"低开销","静态壁纸与基础窗口"),
                new EngineInfo("流光引擎",2,"均衡","动画与半透明"),
                new EngineInfo("星轨引擎",3,"动态","动态壁纸与图标视差"),
                new EngineInfo("深空引擎",4,"高性能","多窗口合成与模糊"),
                new EngineInfo("奇点引擎",5,"极限","全量渲染与高帧率")
            };
        }
    }

    internal sealed class NotepadWindow : NebulaWindow
    {
        private readonly TextBox editor;
        private string file;

        public NotepadWindow(NebulaShell shell) : base("记事本")
        {
            var bar = new FlowLayoutPanel { Dock = DockStyle.Top, Height = 42, BackColor = Color.Transparent };
            bar.Controls.Add(Ui.Button("打开", "📂", (s, e) => OpenFile(), 92));
            bar.Controls.Add(Ui.Button("保存", "💾", (s, e) => SaveFile(), 92));
            bar.Controls.Add(Ui.Button("新建", "＋", (s, e) => { editor.Text = ""; file = null; }, 92));
            Body.Controls.Add(bar);

            editor = new TextBox
            {
                Dock = DockStyle.Fill,
                Multiline = true,
                ScrollBars = ScrollBars.Vertical,
                AcceptsTab = true,
                Font = Theme.Font(10f),
                BackColor = Color.FromArgb(9, 17, 31),
                ForeColor = Theme.Ink,
                BorderStyle = BorderStyle.FixedSingle
            };
            Body.Controls.Add(editor);
            editor.SendToBack();
        }

        private void OpenFile()
        {
            using (var d = new OpenFileDialog { Filter = "文本文件|*.txt|所有文件|*.*" })
            {
                if (d.ShowDialog() != DialogResult.OK) return;
                try { editor.Text = File.ReadAllText(d.FileName); file = d.FileName; }
                catch (Exception ex) { MessageBox.Show(ex.Message, "星云 OS"); }
            }
        }

        private void SaveFile()
        {
            if (file == null)
            {
                using (var d = new SaveFileDialog { Filter = "文本文件|*.txt", FileName = "星云笔记.txt" })
                {
                    if (d.ShowDialog() != DialogResult.OK) return;
                    file = d.FileName;
                }
            }
            try { File.WriteAllText(file, editor.Text); MessageBox.Show("已保存：" + file, "星云 OS"); }
            catch (Exception ex) { MessageBox.Show(ex.Message, "星云 OS"); }
        }
    }

    internal sealed class CalculatorWindow : NebulaWindow
    {
        private readonly TextBox display;
        private string expr = "";

        public CalculatorWindow(NebulaShell shell) : base("计算器", 420, 520)
        {
            display = new TextBox
            {
                Dock = DockStyle.Top,
                Height = 58,
                TextAlign = HorizontalAlignment.Right,
                Font = Theme.Mono(18f),
                ReadOnly = true,
                BackColor = Color.FromArgb(8, 16, 30),
                ForeColor = Theme.Ink,
                BorderStyle = BorderStyle.FixedSingle,
                Text = "0"
            };
            Body.Controls.Add(display);

            var grid = new TableLayoutPanel { Dock = DockStyle.Fill, ColumnCount = 4, RowCount = 5, Padding = new Padding(0, 12, 0, 0) };
            for (int i = 0; i < 4; i++) grid.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 25f));
            for (int i = 0; i < 5; i++) grid.RowStyles.Add(new RowStyle(SizeType.Percent, 20f));
            Body.Controls.Add(grid);
            grid.SendToBack();

            string[] keys = { "C", "⌫", "(", ")", "7", "8", "9", "/", "4", "5", "6", "*", "1", "2", "3", "-", "0", ".", "=", "+" };
            foreach (string k in keys)
            {
                var b = new GlowButton { Text = k, Dock = DockStyle.Fill, Margin = new Padding(3), Font = Theme.Font(13f, FontStyle.Bold) };
                b.Click += (s, e) => Key(k);
                grid.Controls.Add(b);
            }
        }

        private void Key(string k)
        {
            if (k == "C") { expr = ""; display.Text = "0"; return; }
            if (k == "⌫") { if (expr.Length > 0) expr = expr.Substring(0, expr.Length - 1); display.Text = expr.Length == 0 ? "0" : expr; return; }
            if (k == "=")
            {
                try
                {
                    var result = new DataTable().Compute(expr.Replace("×", "*").Replace("÷", "/"), null);
                    display.Text = Convert.ToString(result);
                    expr = display.Text;
                }
                catch { display.Text = "错误"; expr = ""; }
                return;
            }
            expr += k;
            display.Text = expr;
        }
    }

    internal sealed class SearchWindow : NebulaWindow
    {
        private readonly TextBox box;
        private readonly ListView results;

        public SearchWindow(NebulaShell shell) : base("搜索", 720, 560)
        {
            var header = new Panel { Dock = DockStyle.Top, Height = 52, BackColor = Color.Transparent };
            Body.Controls.Add(header);
            box = new TextBox
            {
                Font = Theme.Font(11f),
                BackColor = Color.FromArgb(8, 16, 30),
                ForeColor = Theme.Ink,
                BorderStyle = BorderStyle.FixedSingle,
                Dock = DockStyle.Fill
            };
            box.TextChanged += (s, e) => RefreshResults(shell);
            header.Controls.Add(box);

            results = new ListView
            {
                Dock = DockStyle.Fill,
                View = View.Details,
                FullRowSelect = true,
                BackColor = Color.FromArgb(10, 18, 32),
                ForeColor = Theme.Ink,
                BorderStyle = BorderStyle.None,
                Font = Theme.Font(9f)
            };
            results.Columns.Add("结果", 360);
            results.Columns.Add("位置 / 说明", 300);
            results.DoubleClick += (s, e) => OpenSelected(shell);
            Body.Controls.Add(results);
            results.SendToBack();
            RefreshResults(shell);
        }

        private void RefreshResults(NebulaShell shell)
        {
            results.Items.Clear();
            string q = box.Text.Trim();
            foreach (var app in shell.Catalog)
            {
                if (q.Length > 0 && app.Name.IndexOf(q, StringComparison.OrdinalIgnoreCase) < 0) continue;
                var item = new ListViewItem(app.Glyph + "  " + app.Name);
                item.SubItems.Add(app.Description);
                item.Tag = "app:" + app.Kind;
                results.Items.Add(item);
            }
            if (q.Length == 0) return;
            foreach (string dir in new[] { Environment.GetFolderPath(Environment.SpecialFolder.Desktop), Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments) })
            {
                try
                {
                    foreach (string f in Directory.GetFiles(dir).Take(30))
                    {
                        if (Path.GetFileName(f).IndexOf(q, StringComparison.OrdinalIgnoreCase) < 0) continue;
                        var item = new ListViewItem("📄  " + Path.GetFileName(f));
                        item.SubItems.Add(f);
                        item.Tag = "file:" + f;
                        results.Items.Add(item);
                    }
                }
                catch { }
            }
        }

        private void OpenSelected(NebulaShell shell)
        {
            if (results.SelectedItems.Count == 0) return;
            string tag = results.SelectedItems[0].Tag as string;
            if (tag == null) return;
            if (tag.StartsWith("app:")) shell.OpenApp(tag.Substring(4));
            else if (tag.StartsWith("file:"))
            {
                try { Process.Start(new ProcessStartInfo(tag.Substring(5)) { UseShellExecute = true }); }
                catch (Exception ex) { MessageBox.Show(ex.Message, "星云 OS"); }
            }
        }
    }
}
