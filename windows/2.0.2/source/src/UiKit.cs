using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace NebulaOS
{
    internal static class Theme
    {
        public static readonly Color Ink = Color.FromArgb(234, 242, 255);
        public static readonly Color Muted = Color.FromArgb(156, 178, 210);
        public static readonly Color Accent = Color.FromArgb(78, 150, 255);
        public static readonly Color Accent2 = Color.FromArgb(143, 123, 255);
        public static readonly Color Win = Color.FromArgb(15, 25, 44);
        public static readonly Color Win2 = Color.FromArgb(22, 36, 62);
        public static readonly Color Line = Color.FromArgb(49, 74, 116);
        public static readonly Color Good = Color.FromArgb(78, 220, 168);
        public static readonly Color Bad = Color.FromArgb(255, 120, 130);

        private static string fontName = "Microsoft YaHei UI";

        public static Font Font(float size, FontStyle style = FontStyle.Regular)
        {
            try { return new Font(fontName, size, style); }
            catch { try { return new Font("DejaVu Sans", size, style); } catch { return new Font(FontFamily.GenericSansSerif, size, style); } }
        }

        public static Font Mono(float size)
        {
            try { return new Font("Consolas", size); }
            catch { return new Font(FontFamily.GenericMonospace, size); }
        }

        public static Color C(int r, int g, int b, int a = 255) { return Color.FromArgb(a, r, g, b); }

        public static GraphicsPath RoundRect(Rectangle r, int radius)
        {
            int d = Math.Max(1, Math.Min(radius * 2, Math.Min(r.Width, r.Height)));
            var p = new GraphicsPath();
            p.AddArc(r.X, r.Y, d, d, 180, 90);
            p.AddArc(r.Right - d, r.Y, d, d, 270, 90);
            p.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90);
            p.AddArc(r.X, r.Bottom - d, d, d, 90, 90);
            p.CloseFigure();
            return p;
        }

        public static void FillRound(Graphics g, Rectangle r, int radius, Color color)
        {
            using (var path = RoundRect(r, radius))
            using (var b = new SolidBrush(color))
                g.FillPath(b, path);
        }

        public static void StrokeRound(Graphics g, Rectangle r, int radius, Color color, float width = 1f)
        {
            using (var path = RoundRect(r, radius))
            using (var p = new Pen(color, width))
            {
                p.Alignment = PenAlignment.Inset;
                g.DrawPath(p, path);
            }
        }

        public static void Text(Graphics g, string text, Font font, Color color, Rectangle r,
                                StringAlignment h = StringAlignment.Near,
                                StringAlignment v = StringAlignment.Center)
        {
            using (var b = new SolidBrush(color))
            {
                var sf = new StringFormat { Alignment = h, LineAlignment = v, Trimming = StringTrimming.EllipsisCharacter };
                g.DrawString(text, font, b, r, sf);
            }
        }

        public static void DrawWindow(Graphics g, Rectangle bounds, bool active)
        {
            var shadow = new Rectangle(bounds.X + 5, bounds.Y + 7, bounds.Width, bounds.Height);
            FillRound(g, shadow, 16, Color.FromArgb(70, 0, 0, 0));
            FillRound(g, bounds, 16, active ? Win : Color.FromArgb(13, 21, 37));
            StrokeRound(g, bounds, 16, active ? Color.FromArgb(110, 78, 150, 255) : Line, 1f);
        }
    }

    internal sealed class RoundedPanel : Panel
    {
        public int Radius { get; set; } = 14;
        public Color FillColor { get; set; } = Theme.Win;
        public Color BorderColor { get; set; } = Theme.Line;
        public bool DrawBorder { get; set; } = true;

        public RoundedPanel()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw |
                     ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Color.Transparent;
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            // 透明容器由父级负责背景，避免 WinForms 的方块底。
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            if (FillColor.A > 0)
                Theme.FillRound(g, r, Radius, FillColor);
            if (DrawBorder)
                Theme.StrokeRound(g, r, Radius, BorderColor, 1f);
            base.OnPaint(e);
        }
    }

    internal sealed class GlowButton : Control
    {
        public string Glyph { get; set; } = "";
        public Color AccentColor { get; set; } = Theme.Accent;
        public bool Compact { get; set; }
        public bool Selected { get; set; }
        private bool hover;
        private bool down;

        public GlowButton()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Color.Transparent;
            Cursor = Cursors.Hand;
            Font = Theme.Font(9.5f);
            ForeColor = Theme.Ink;
            Height = 38;
        }

        protected override void OnMouseEnter(EventArgs e) { hover = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { hover = false; down = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseDown(MouseEventArgs e) { down = true; Invalidate(); base.OnMouseDown(e); }
        protected override void OnMouseUp(MouseEventArgs e) { down = false; Invalidate(); base.OnMouseUp(e); }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            Color baseColor = Selected ? Color.FromArgb(42, AccentColor) :
                              hover ? Color.FromArgb(32, 86, 132, 210) :
                              Color.FromArgb(24, 89, 122, 188);
            if (down) baseColor = Color.FromArgb(52, 70, 120, 210);
            Theme.FillRound(g, r, 10, baseColor);
            if (Selected || hover)
                Theme.StrokeRound(g, r, 10, Color.FromArgb(Selected ? 190 : 90, AccentColor), 1f);

            int textLeft = 10;
            if (!string.IsNullOrEmpty(Glyph))
            {
                Theme.Text(g, Glyph, Theme.Font(Compact ? 11f : 12f, FontStyle.Bold), AccentColor,
                           new Rectangle(7, 0, Compact ? Width - 14 : 27, Height), StringAlignment.Center);
                textLeft = Compact ? 0 : 31;
            }
            Theme.Text(g, Text, Font, ForeColor, new Rectangle(textLeft, 0, Width - textLeft - 8, Height),
                       Compact ? StringAlignment.Center : StringAlignment.Near);
            base.OnPaint(e);
        }
    }

    internal sealed class DesktopIcon : Control
    {
        public string Glyph { get; set; } = "▣";
        public string Caption { get; set; } = "";
        public event EventHandler Open;
        private bool hover;

        public DesktopIcon()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Color.Transparent;
            Size = new Size(80, 90);
            Cursor = Cursors.Hand;
        }

        protected override void OnMouseEnter(EventArgs e) { hover = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { hover = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseUp(MouseEventArgs e)
        {
            base.OnMouseUp(e);
            if (e.Button == MouseButtons.Left && Open != null) Open(this, EventArgs.Empty);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var box = new Rectangle(4, 3, Width - 9, 54);
            if (hover) Theme.FillRound(g, box, 12, Color.FromArgb(34, 89, 150, 255));
            Theme.Text(g, Glyph, Theme.Font(20f, FontStyle.Bold), hover ? Color.White : Color.FromArgb(230, 240, 255),
                       box, StringAlignment.Center);
            Theme.Text(g, Caption, Theme.Font(8.5f), Color.FromArgb(245, 249, 255),
                       new Rectangle(0, 59, Width, 24), StringAlignment.Center);
            base.OnPaint(e);
        }
    }

    internal class NebulaWindow : UserControl
    {
        public string Title { get; private set; }
        public Panel Body { get; private set; }
        public event EventHandler Closed;
        private readonly Panel titleBar;
        private bool dragging;
        private Point dragStart;
        private Point windowStart;
        private Rectangle restoreBounds;

        public NebulaWindow(string title, int w = 780, int h = 550)
        {
            Title = title;
            Size = new Size(w, h);
            BackColor = Theme.Win;
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);

            titleBar = new Panel { Dock = DockStyle.Top, Height = 44, BackColor = Color.Transparent };
            titleBar.Paint += TitleBar_Paint;
            titleBar.MouseDown += TitleBar_MouseDown;
            titleBar.MouseMove += TitleBar_MouseMove;
            titleBar.MouseUp += TitleBar_MouseUp;
            titleBar.DoubleClick += (s, e) => ToggleMaximize();

            var close = new GlowButton { Text = "×", Compact = true, AccentColor = Theme.Bad, Size = new Size(36, 28) };
            close.Click += (s, e) => CloseWindow();
            var max = new GlowButton { Text = "□", Compact = true, Size = new Size(36, 28) };
            max.Click += (s, e) => ToggleMaximize();
            var min = new GlowButton { Text = "—", Compact = true, Size = new Size(36, 28) };
            min.Click += (s, e) => { Visible = false; };
            titleBar.Controls.Add(close); titleBar.Controls.Add(max); titleBar.Controls.Add(min);

            Body = new Panel { Dock = DockStyle.Fill, BackColor = Theme.Win, Padding = new Padding(18),
                               Size = new Size(w - 2, Math.Max(60, h - 46)) };
            Controls.Add(Body);
            Controls.Add(titleBar);

            Resize += (s, e) => { UpdateRegion(); PositionButtons(); };
            UpdateRegion();
            PositionButtons();
        }

        private void PositionButtons()
        {
            int right = Width - 10;
            foreach (Control c in titleBar.Controls)
            {
                c.Location = new Point(right - c.Width, 8);
                right -= c.Width + 2;
            }
        }

        private void UpdateRegion()
        {
            if (Width <= 0 || Height <= 0) return;
            using (var path = Theme.RoundRect(new Rectangle(0, 0, Width, Height), 16))
                Region = new Region(path);
        }

        private void TitleBar_Paint(object sender, PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = new Rectangle(0, 0, titleBar.Width, titleBar.Height);
            using (var b = new LinearGradientBrush(r, Color.FromArgb(32, 55, 94), Color.FromArgb(18, 32, 57), 0f))
                g.FillRectangle(b, r);
            Theme.Text(g, "✦  " + Title, Theme.Font(10f, FontStyle.Bold), Theme.Ink,
                       new Rectangle(16, 0, titleBar.Width - 150, titleBar.Height));
        }

        private void TitleBar_MouseDown(object sender, MouseEventArgs e)
        {
            if (e.Button != MouseButtons.Left) return;
            BringToFront();
            dragging = true;
            dragStart = Parent.PointToClient(Cursor.Position);
            windowStart = Location;
        }

        private void TitleBar_MouseMove(object sender, MouseEventArgs e)
        {
            if (!dragging || Parent == null) return;
            Point now = Parent.PointToClient(Cursor.Position);
            Location = new Point(windowStart.X + now.X - dragStart.X, windowStart.Y + now.Y - dragStart.Y);
        }

        private void TitleBar_MouseUp(object sender, MouseEventArgs e)
        {
            dragging = false;
            if (Parent != null)
            {
                int maxX = Math.Max(0, Parent.ClientSize.Width - Width);
                int maxY = Math.Max(0, Parent.ClientSize.Height - Height - 8);
                Location = new Point(Math.Max(0, Math.Min(Location.X, maxX)),
                                     Math.Max(0, Math.Min(Location.Y, maxY)));
            }
        }

        public void ToggleMaximize()
        {
            if (Parent == null) return;
            if (Width == Parent.ClientSize.Width - 24 && Height == Parent.ClientSize.Height - 24)
            {
                Bounds = restoreBounds;
            }
            else
            {
                restoreBounds = Bounds;
                Bounds = new Rectangle(12, 12, Parent.ClientSize.Width - 24, Parent.ClientSize.Height - 24);
            }
        }

        public void CloseWindow()
        {
            if (Closed != null) Closed(this, EventArgs.Empty);
            if (Parent != null) Parent.Controls.Remove(this);
            Dispose();
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            e.Graphics.SmoothingMode = SmoothingMode.AntiAlias;
            Theme.StrokeRound(e.Graphics, new Rectangle(0, 0, Width - 1, Height - 1), 16,
                              Color.FromArgb(110, Theme.Accent), 1f);
        }
    }
}
