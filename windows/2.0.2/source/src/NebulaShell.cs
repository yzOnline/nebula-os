using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.IO;
using System.Linq;
using System.Windows.Forms;

namespace NebulaOS
{
    internal sealed class NebulaShell : Form
    {
        private readonly DesktopSurface surface;
        private readonly Panel taskbar;
        private readonly Panel startMenu;
        private readonly FlowLayoutPanel startList;
        private readonly FlowLayoutPanel taskList;
        private readonly Label clock;
        private readonly Label date;
        private readonly Label levelLabel;
        private readonly Label cppStatus;
        private readonly Label javaStatus;
        private readonly List<NebulaWindow> windows = new List<NebulaWindow>();
        private readonly List<DesktopIcon> desktopIcons = new List<DesktopIcon>();
        private readonly List<AppInfo> catalog;
        private int currentLevel = 5;
        private bool developerMode;
        private int engineIndex;
        private int wallpaperIndex;
        private int cascade;
        private readonly string configPath;

        public int CurrentLevel { get { return currentLevel; } }
        public bool DeveloperMode { get { return developerMode; } }
        public int EngineIndex { get { return engineIndex; } }
        public List<AppInfo> Catalog { get { return catalog; } }

        public NebulaShell()
        {
            Text = "星云 OS 2.0.2";
            FormBorderStyle = FormBorderStyle.None;
            WindowState = FormWindowState.Maximized;
            StartPosition = FormStartPosition.CenterScreen;
            BackColor = Color.FromArgb(5, 12, 24);
            try { Font = new Font("DejaVu Sans", 9f); } catch { }
            DoubleBuffered = true;
            try { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); } catch { }

            JavaBridge.Load();
            CoreBridge.Load();
            catalog = JavaBridge.Online ? JavaBridge.Apps : FallbackCatalog();

            configPath = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "NebulaOS", "config.ini");
            LoadConfig();

            surface = new DesktopSurface { Dock = DockStyle.Fill, WallpaperIndex = wallpaperIndex, Wallpaper = LoadWallpaper() };
            surface.MouseDown += (s, e) => { if (startMenu.Visible) startMenu.Visible = false; };
            Controls.Add(surface);
            taskbar = new Panel { Dock = DockStyle.Bottom, Height = 58, BackColor = Color.FromArgb(10, 18, 32) };
            taskbar.Paint += Taskbar_Paint;
            Controls.Add(taskbar);

            var start = new GlowButton { Text = "星云", Glyph = "★", Size = new Size(96, 46), Location = new Point(12, 6), AccentColor = Theme.Accent };
            start.Click += (s, e) => ToggleStart();
            taskbar.Controls.Add(start);

            var search = new GlowButton { Text = "搜索应用和文件", Glyph = "◎", Size = new Size(310, 40), Location = new Point(118, 9) };
            search.Click += (s, e) => OpenSearch();
            taskbar.Controls.Add(search);

            taskList = new FlowLayoutPanel
            {
                Location = new Point(442, 9),
                Size = new Size(760, 42),
                FlowDirection = FlowDirection.LeftToRight,
                WrapContents = false,
                BackColor = Color.Transparent
            };
            taskbar.Controls.Add(taskList);

            cppStatus = StatusLabel("C++", 30);
            cppStatus.ForeColor = CoreBridge.Online ? Theme.Good : Theme.Bad;
            taskbar.Controls.Add(cppStatus);
            javaStatus = StatusLabel("JAVA", 42);
            javaStatus.ForeColor = JavaBridge.Online ? Theme.Good : Theme.Bad;
            taskbar.Controls.Add(javaStatus);

            clock = new Label
            {
                AutoSize = false,
                Width = 84,
                Height = 22,
                Font = Theme.Font(9f, FontStyle.Bold),
                ForeColor = Theme.Ink,
                BackColor = Color.Transparent,
                TextAlign = ContentAlignment.MiddleRight
            };
            date = new Label
            {
                AutoSize = false,
                Width = 100,
                Height = 20,
                Font = Theme.Font(7.5f),
                ForeColor = Theme.Muted,
                BackColor = Color.Transparent,
                TextAlign = ContentAlignment.MiddleRight
            };
            taskbar.Controls.Add(clock);
            taskbar.Controls.Add(date);
            taskbar.Resize += (s, e) => LayoutTaskbar();

            var title = new Label
            {
                Text = "星云 OS  2.0.2",
                Font = Theme.Font(18f, FontStyle.Bold),
                ForeColor = Color.FromArgb(235, 243, 255),
                BackColor = Color.Transparent,
                AutoSize = false,
                Size = new Size(360, 42),
                Location = new Point(26, 18)
            };
            surface.Controls.Add(title);
            var sub = new Label
            {
                Text = "Desktop Edition  ·  C# / C++ / Java",
                Font = Theme.Font(8.5f),
                ForeColor = Color.FromArgb(190, 215, 248),
                BackColor = Color.Transparent,
                AutoSize = false,
                Size = new Size(420, 22),
                Location = new Point(30, 58)
            };
            surface.Controls.Add(sub);
            title.BringToFront();
            sub.BringToFront();

            AddDesktopIcons();
            surface.Resize += (s, e) => LayoutDesktopIcons();

            startMenu = new Panel
            {
                Size = new Size(430, 540),
                BackColor = Color.FromArgb(12, 23, 42),
                Visible = false,
                Anchor = AnchorStyles.Bottom | AnchorStyles.Left
            };
            startMenu.Paint += (s, e) =>
            {
                e.Graphics.SmoothingMode = SmoothingMode.AntiAlias;
                Theme.StrokeRound(e.Graphics, new Rectangle(0, 0, startMenu.Width - 1, startMenu.Height - 1), 16, Color.FromArgb(110, 70, 130, 230), 1f);
            };
            Controls.Add(startMenu);
            startMenu.BringToFront();

            var sh = new Label
            {
                Text = "开始",
                Font = Theme.Font(17f, FontStyle.Bold),
                ForeColor = Theme.Ink,
                BackColor = Color.Transparent,
                Location = new Point(22, 14),
                Size = new Size(200, 34)
            };
            startMenu.Controls.Add(sh);
            var shSub = new Label
            {
                Text = "应用、权限与系统入口",
                Font = Theme.Font(8.5f),
                ForeColor = Theme.Muted,
                BackColor = Color.Transparent,
                Location = new Point(24, 48),
                Size = new Size(260, 20)
            };
            startMenu.Controls.Add(shSub);

            startList = new FlowLayoutPanel
            {
                Location = new Point(14, 80),
                Size = new Size(402, 350),
                AutoScroll = true,
                FlowDirection = FlowDirection.TopDown,
                WrapContents = false,
                BackColor = Color.Transparent
            };
            startMenu.Controls.Add(startList);
            foreach (var app in catalog)
            {
                var item = new StartAppItem(app);
                item.Click += (s, e) => { startMenu.Visible = false; OpenApp(app.Kind); };
                startList.Controls.Add(item);
            }

            levelLabel = new Label
            {
                Text = "YZ  ·  " + LevelName(currentLevel),
                Font = Theme.Font(8.5f),
                ForeColor = Theme.Muted,
                BackColor = Color.Transparent,
                Location = new Point(20, 454),
                Size = new Size(280, 24)
            };
            startMenu.Controls.Add(levelLabel);
            var power = new GlowButton { Text = "退出星云", Glyph = "⊙", Size = new Size(112, 36), Location = new Point(292, 448), AccentColor = Theme.Bad };
            power.Click += (s, e) => Close();
            startMenu.Controls.Add(power);

            var timer = new Timer { Interval = 1000 };
            timer.Tick += (s, e) => UpdateClock();
            timer.Start();
            UpdateClock();
            LayoutTaskbar();
            UpdateTasks();
            SaveConfig();
            Shown += (s, e) =>
            {
                var updateTimer = new Timer { Interval = 4500 };
                updateTimer.Tick += (s2, e2) => { updateTimer.Stop(); updateTimer.Dispose(); UpdateChecker.CheckAsync(this); };
                updateTimer.Start();
            };
        }

        private Image LoadWallpaper()
        {
            try
            {
                string p = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "assets", "wallpaper.png");
                if (File.Exists(p)) return Image.FromFile(p);
            }
            catch { }
            return null;
        }

        private List<AppInfo> FallbackCatalog()
        {
            return new List<AppInfo>
            {
                new AppInfo("此电脑","管理电脑设备、驱动器和常用位置","电","thispc"),
                new AppInfo("资源管理器","浏览文件和文件夹","文","explorer"),
                new AppInfo("引擎中心","切换 NebulaCore 渲染引擎","引","engine"),
                new AppInfo("设置","壁纸、权限等级与系统选项","设","settings"),
                new AppInfo("关于系统","版本、语言栈与开发者模式","i","about"),
                new AppInfo("记事本","编辑与保存文本","记","notepad"),
                new AppInfo("计算器","四则运算与括号","算","calculator")
            };
        }

        private Label StatusLabel(string text, int width)
        {
            return new Label
            {
                Text = text,
                AutoSize = false,
                Width = width,
                Height = 20,
                Font = Theme.Font(8f, FontStyle.Bold),
                BackColor = Color.Transparent,
                TextAlign = ContentAlignment.MiddleCenter
            };
        }

        private void AddDesktopIcons()
        {
            foreach (var app in catalog)
            {
                var icon = new DesktopIcon { Glyph = app.Glyph, Caption = app.Name };
                icon.Open += (s, e) => OpenApp(app.Kind);
                surface.Controls.Add(icon);
                icon.BringToFront();
                desktopIcons.Add(icon);
            }
            LayoutDesktopIcons();
        }

        private void LayoutDesktopIcons()
        {
            if (surface == null) return;
            int x = 26;
            int y = 96;
            int maxY = Math.Max(240, surface.ClientSize.Height - 112);
            foreach (var icon in desktopIcons)
            {
                if (y + icon.Height > maxY)
                {
                    x += 100;
                    y = 96;
                }
                icon.Location = new Point(x, y);
                y += icon.Height + 4;
            }
        }

        private void LayoutTaskbar()
        {
            int right = taskbar.Width - 12;
            date.Location = new Point(right - date.Width, 27);
            clock.Location = new Point(right - date.Width - clock.Width, 9);
            javaStatus.Location = new Point(clock.Left - 66, 19);
            cppStatus.Location = new Point(javaStatus.Left - 46, 19);
            taskList.Width = Math.Max(120, cppStatus.Left - taskList.Left - 12);
            if (startMenu.Visible)
                startMenu.Location = new Point(12, taskbar.Top - startMenu.Height - 10);
        }

        private void UpdateClock()
        {
            DateTime now = DateTime.Now;
            clock.Text = now.ToString("HH:mm");
            date.Text = now.ToString("M月d日  dddd");
        }

        private void ToggleStart()
        {
            startMenu.Visible = !startMenu.Visible;
            if (startMenu.Visible)
            {
                startMenu.Location = new Point(12, taskbar.Top - startMenu.Height - 10);
                startMenu.BringToFront();
                levelLabel.Text = "YZ  ·  " + LevelName(currentLevel);
            }
        }

        private string LevelName(int lv)
        {
            string[] names = { "访客", "标准用户", "信任用户", "管理员", "超级管理员", "系统级" };
            return "Lv." + lv + " " + names[Math.Max(0, Math.Min(5, lv - 1))];
        }

        private void OpenSearch()
        {
            OpenWindow("search", () => new SearchWindow(this));
        }

        public void OpenExplorer(string path)
        {
            OpenWindow("explorer:" + path, () => new ExplorerWindow(this, path));
        }

        public void OpenApp(string kind)
        {
            switch (kind)
            {
                case "thispc": OpenWindow("thispc", () => new ThisPcWindow(this)); break;
                case "explorer": OpenWindow("explorer", () => new ExplorerWindow(this)); break;
                case "engine": OpenWindow("engine", () => new EngineWindow(this)); break;
                case "settings": OpenWindow("settings", () => new SettingsWindow(this)); break;
                case "about": OpenWindow("about", () => new AboutWindow(this)); break;
                case "notepad": OpenWindow("notepad", () => new NotepadWindow(this)); break;
                case "calculator": OpenWindow("calculator", () => new CalculatorWindow(this)); break;
                default: MessageBox.Show("未知应用：" + kind, "星云 OS"); break;
            }
        }

        private void OpenWindow(string key, Func<NebulaWindow> factory)
        {
            var existing = windows.FirstOrDefault(w => (w.Tag as string) == key && !w.IsDisposed);
            if (existing != null)
            {
                existing.Visible = true;
                existing.BringToFront();
                UpdateTasks();
                return;
            }

            var win = factory();
            win.Tag = key;
            int offset = (cascade++ % 6) * 18;
            win.Location = new Point(Math.Max(12, (surface.ClientSize.Width - win.Width) / 2 - 60 + offset),
                                     Math.Max(12, (surface.ClientSize.Height - win.Height) / 2 - 50 + offset));
            win.Closed += (s, e) =>
            {
                windows.Remove(win);
                UpdateTasks();
            };
            win.VisibleChanged += (s, e) => UpdateTasks();
            windows.Add(win);
            surface.Controls.Add(win);
            win.BringToFront();
            UpdateTasks();
        }

        private void UpdateTasks()
        {
            if (taskList == null) return;
            taskList.SuspendLayout();
            taskList.Controls.Clear();
            foreach (var w in windows.ToArray())
            {
                var b = new GlowButton { Text = w.Title, Size = new Size(142, 38), Selected = w.Visible };
                b.Click += (s, e) => { w.Visible = true; w.BringToFront(); UpdateTasks(); };
                taskList.Controls.Add(b);
            }
            taskList.ResumeLayout();
        }

        public void SetWallpaper(int index)
        {
            wallpaperIndex = Math.Max(0, Math.Min(4, index));
            surface.WallpaperIndex = wallpaperIndex;
            surface.Invalidate();
            SaveConfig();
        }

        public void SetLevel(int level)
        {
            currentLevel = Math.Max(1, Math.Min(5, level));
            if (currentLevel < 5 && developerMode) developerMode = false;
            levelLabel.Text = "YZ  ·  " + LevelName(currentLevel);
            SaveConfig();
            MessageBox.Show("权限等级已保存：" + LevelName(currentLevel), "星云 OS");
        }

        public void SetDeveloperMode(bool on)
        {
            if (on && currentLevel < 5)
            {
                MessageBox.Show("需要 Lv.5 超级管理员才能开启开发者模式。", "星云 OS");
                return;
            }
            developerMode = on;
            SaveConfig();
        }

        public void EnableDeveloperMode()
        {
            developerMode = true;
            SaveConfig();
        }

        public void SwitchEngine(int index)
        {
            if (currentLevel < 3)
            {
                MessageBox.Show("需要 Lv.3 信任用户才能切换引擎。", "星云 OS");
                return;
            }
            engineIndex = Math.Max(0, Math.Min(4, index));
            SaveConfig();
            MessageBox.Show("已切换到第 " + (engineIndex + 1) + " 档引擎。", "星云 OS");
        }

        private void LoadConfig()
        {
            try
            {
                if (!File.Exists(configPath)) return;
                foreach (string line in File.ReadAllLines(configPath))
                {
                    string[] kv = line.Split('=');
                    if (kv.Length != 2) continue;
                    string k = kv[0].Trim(), v = kv[1].Trim();
                    if (k == "level") currentLevel = Math.Max(1, Math.Min(5, int.Parse(v)));
                    else if (k == "developer") developerMode = v == "1" && currentLevel >= 5;
                    else if (k == "engine") engineIndex = Math.Max(0, Math.Min(4, int.Parse(v)));
                    else if (k == "wallpaper") wallpaperIndex = Math.Max(0, Math.Min(4, int.Parse(v)));
                }
            }
            catch { }
        }

        private void SaveConfig()
        {
            try
            {
                Directory.CreateDirectory(Path.GetDirectoryName(configPath));
                File.WriteAllLines(configPath, new[]
                {
                    "level=" + currentLevel,
                    "developer=" + (developerMode ? "1" : "0"),
                    "engine=" + engineIndex,
                    "wallpaper=" + wallpaperIndex
                });
            }
            catch { }
        }

        private void Taskbar_Paint(object sender, PaintEventArgs e)
        {
            e.Graphics.DrawLine(new Pen(Color.FromArgb(70, 80, 120, 180)), 0, 0, taskbar.Width, 0);
        }

        protected override void OnResize(EventArgs e)
        {
            base.OnResize(e);
            if (startMenu != null && startMenu.Visible && taskbar != null)
                startMenu.Location = new Point(12, taskbar.Top - startMenu.Height - 10);
        }
    }

    internal sealed class StartAppItem : Control
    {
        private readonly AppInfo app;
        private bool hover;

        public StartAppItem(AppInfo app)
        {
            this.app = app;
            Size = new Size(390, 48);
            Margin = new Padding(0, 0, 0, 4);
            Cursor = Cursors.Hand;
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Color.Transparent;
        }

        protected override void OnMouseEnter(EventArgs e) { hover = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { hover = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseUp(MouseEventArgs e) { base.OnMouseUp(e); OnClick(EventArgs.Empty); }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            Theme.FillRound(g, r, 10, hover ? Color.FromArgb(46, 77, 126, 210) : Color.FromArgb(18, 77, 126, 210));
            Theme.Text(g, app.Glyph, Theme.Font(14f, FontStyle.Bold), Color.FromArgb(200, 224, 255),
                       new Rectangle(10, 0, 34, Height), StringAlignment.Center);
            Theme.Text(g, app.Name, Theme.Font(9.5f, FontStyle.Bold), Theme.Ink,
                       new Rectangle(46, 5, Width - 58, 20));
            Theme.Text(g, app.Description, Theme.Font(7.7f), Theme.Muted,
                       new Rectangle(46, 25, Width - 58, 18));
        }
    }

    internal sealed class DesktopSurface : Panel
    {
        public int WallpaperIndex = 0;
        public Image Wallpaper;

        public DesktopSurface()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            BackColor = Color.FromArgb(5, 12, 24);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = ClientRectangle;
            Color top, bottom;
            switch (WallpaperIndex)
            {
                case 1: top = Color.FromArgb(10, 29, 58); bottom = Color.FromArgb(95, 159, 216); break;
                case 2: top = Color.FromArgb(15, 108, 189); bottom = Color.FromArgb(123, 47, 247); break;
                case 3: top = Color.FromArgb(0, 198, 255); bottom = Color.FromArgb(0, 114, 255); break;
                case 4: top = Color.FromArgb(44, 30, 60); bottom = Color.FromArgb(145, 74, 96); break;
                default:
                    if (Wallpaper != null)
                    {
                        float sx = (float)Width / Wallpaper.Width;
                        float sy = (float)Height / Wallpaper.Height;
                        float s = Math.Max(sx, sy);
                        int w = (int)(Wallpaper.Width * s), h = (int)(Wallpaper.Height * s);
                        g.DrawImage(Wallpaper, (Width - w) / 2, (Height - h) / 2, w, h);
                        using (var veil = new LinearGradientBrush(r, Color.FromArgb(35, 4, 12, 28), Color.FromArgb(135, 3, 10, 24), 90f))
                            g.FillRectangle(veil, r);
                        DrawStars(g, r);
                        base.OnPaint(e);
                        return;
                    }
                    top = Color.FromArgb(10, 29, 58); bottom = Color.FromArgb(95, 159, 216);
                    break;
            }
            using (var b = new LinearGradientBrush(r, top, bottom, 90f))
                g.FillRectangle(b, r);
            DrawStars(g, r);
            base.OnPaint(e);
        }

        private static void DrawStars(Graphics g, Rectangle r)
        {
            var rand = new Random(20261202);
            for (int i = 0; i < 95; i++)
            {
                int x = rand.Next(r.Width), y = rand.Next(r.Height);
                int a = 60 + rand.Next(110);
                using (var b = new SolidBrush(Color.FromArgb(a, 210, 232, 255)))
                    g.FillEllipse(b, x, y, rand.Next(1, 3), rand.Next(1, 3));
            }
        }
    }
}
