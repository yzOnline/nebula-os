# -*- coding: utf-8 -*-
"""
仿 Windows 可视化桌面系统 · 星云 OS 1.0.0
========================================
仅依赖 Python 标准库 tkinter；若安装了 Pillow，壁纸会以高质量方式渲染。

v4.0 更新：
  - 全新导航栏（任务栏）：玻璃质感、渐变高光、应用搜索框、系统托盘
  - 窗口标题栏重绘：渐变标题、悬停高亮按钮、活动窗口描边
  - 支持图片壁纸（自带星云壁纸）、明暗与模糊调节、渐变预设保留
  - 任务栏时钟弹出迷你日历，通知中心与气泡提示
  - 桌面图标悬停高亮、文字阴影，图标更清晰
  - 原有应用全部保留：记事本 / 计算器 / 文件管理器 / 画图 / 扫雷 / 商店 等

运行：python 仿Windows桌面系统.py
"""

import os
import math
import ast
import json
import operator as _op
import re
import random
import time
import calendar as cal_mod
import tkinter as tk
import tkinter.font as tkfont
from tkinter import filedialog, messagebox, colorchooser, ttk

try:
    from PIL import Image, ImageTk, ImageFilter
    _PIL_OK = True
except Exception:          # 手机端未装 Pillow 时自动降级
    _PIL_OK = False

# ---------------------------------------------------------------- 全局配色
TASKBAR_BG = "#0d1420"          # 导航栏底色（Windows 深色）
TASKBAR_TOP = "#1a2a49"         # 导航栏顶部高光
TASKBAR_FG = "#e9f0ff"
TITLE_BG = "#16213a"            # 窗口标题栏
TITLE_BG_OFF = "#111a2c"        # 非活动窗口标题栏
TITLE_FG = "#f2f6ff"
WIN_BG = "#f5f7fc"
ACCENT = "#4f8cff"              # 主强调色（冰蓝）
ACCENT_2 = "#8f7bff"            # 次强调色（雾紫）
ACCENT_DARK = "#2f6be0"
PANEL_BG = "#0e1728"            # 开始菜单 / 弹层
PANEL_LINE = "#2b4370"
BORDER = "#0a1220"
DARK_SCRIM = (5, 13, 28)        # 壁纸压暗用的深海色
UI_FONT = "Microsoft YaHei UI"    # main() 中按系统可用字体自动回退
MONO_FONT = "Consolas"
EMOJI_FONT = "Segoe UI Emoji"
DEFAULT_WALLPAPER = ["#0a1d3a", "#5f9fd8"]  # 默认渐变：深海 → 冰蓝
UI_SCALE = 1.0                  # 依屏幕长边自动放大的界面比例（main 里设置）
LONG_PRESS_MS = 480             # 触屏长按 = 右键（安卓没有鼠标右键）
try:
    _ANDROID_HINT = ("ANDROID_ROOT" in os.environ or "ANDROID_DATA" in os.environ
                     or os.path.exists("/system/build.prop"))
except Exception:
    _ANDROID_HINT = False
IS_ANDROID = _ANDROID_HINT
HAS_EMOJI_FONT = True           # 没装彩色/符号字体时图标改用汉字首字


def px(v):
    """按当前界面比例换算像素，屏幕越大控件越大、越好点。"""
    return int(round(v * UI_SCALE))

# 渐变壁纸预设（名称, 顶部色, 底部色）
GRADIENT_PRESETS = [
    ("深海星云", "#0a1d3a", "#5f9fd8"),
    ("蓝紫星云", "#0f6cbd", "#7b2ff7"),
    ("极光之海", "#00c6ff", "#0072ff"),
    ("静谧深夜", "#0f2027", "#2c5364"),
    ("落日熔金", "#ff512f", "#dd2476"),
    ("翡翠森林", "#11998e", "#38ef7d"),
]

# 核心应用简介（开始菜单显示）
APP_DESC = {
    "此电脑": "浏览文件与文件夹",
    "记事本": "编辑与保存文本",
    "计算器": "四则运算与括号",
    "画图": "自由绘画小画布",
    "扫雷": "经典扫雷小游戏",
    "设置": "渐变壁纸与系统信息",
    "应用商店": "下载安装新应用",
    "回收站": "还原已卸载的应用",
}


def _hex_to_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def _mix_color(c1, c2, t):
    a, b = _hex_to_rgb(c1), _hex_to_rgb(c2)
    return "#%02x%02x%02x" % tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def _shade(c, factor=0.55):
    r, g, b = _hex_to_rgb(c)
    return "#%02x%02x%02x" % (int(r * factor), int(g * factor), int(b * factor))


def _rr_points(x0, y0, x1, y1, r):
    """圆角矩形的平滑多边形顶点（供 create_polygon / coords 复用）"""
    r = max(1, min(r, (x1 - x0) / 2, (y1 - y0) / 2))
    return [x0 + r, y0, x1 - r, y0, x1 - r, y0, x1, y0, x1, y0 + r,
            x1, y0 + r, x1, y1 - r, x1, y1 - r, x1, y1, x1 - r, y1,
            x1 - r, y1, x0 + r, y1, x0, y1, x0, y1 - r, x0, y1 - r,
            x0, y0 + r, x0, y0 + r, x0, y0]


def _round_rect(cv, x0, y0, x1, y1, r, **kw):
    """在画布上画圆角矩形（用平滑多边形近似，兼容所有 Tk）"""
    r = min(r, (x1 - x0) / 2, (y1 - y0) / 2)
    pts = [x0 + r, y0, x1 - r, y0, x1 - r, y0,
           x1, y0, x1, y0 + r, x1, y0 + r,
           x1, y1 - r, x1, y1 - r, x1, y1,
           x1 - r, y1, x1 - r, y1, x0 + r, y1,
           x0, y1, x0, y1 - r, x0, y1 - r,
           x0, y0 + r, x0, y0 + r, x0, y0]
    return cv.create_polygon(pts, smooth=True, **kw)


_AW = None   # 文字测量用的共享字体对象（延迟创建）


def _ellipsis(text, limit=180):
    """按像素宽度截断文字并加省略号，避免撑破小控件"""
    global _AW
    if _AW is None:
        _AW = tkfont.Font(family=UI_FONT, size=px(9))
    if _AW.measure(text) <= limit:
        return text
    cut = text
    while cut and _AW.measure(cut + "…") > limit:
        cut = cut[:-1]
    return cut + "…"


def _asset_dir():
    try:
        base = os.path.dirname(os.path.abspath(__file__))
    except NameError:
        base = os.getcwd()
    return base


def find_builtin_wallpaper():
    """在脚本目录 / wallpapers 子目录里寻找内置星云壁纸"""
    base = _asset_dir()
    names = ["wallpaper.jpg", "wallpaper.png", "壁纸.jpg", "壁纸.png",
             "nebula.jpg", "nebula.png"]
    for folder in (base, os.path.join(base, "wallpapers"), os.path.join(base, "壁纸")):
        for n in names:
            p = os.path.join(folder, n)
            if os.path.isfile(p):
                return p
    return ""


# ================================================================ 安全表达式求值
_SAFE_OPS = {ast.Add: _op.add, ast.Sub: _op.sub, ast.Mult: _op.mul,
             ast.Div: _op.truediv, ast.Mod: _op.mod,
             ast.USub: _op.neg, ast.UAdd: _op.pos}


def safe_eval(s):
    """只允许数字与 + - * / % 和一元正负号；禁止 ** 幂运算等一切危险结构"""
    def ev(node):
        if isinstance(node, ast.Expression):
            return ev(node.body)
        if isinstance(node, ast.Constant) and isinstance(node.value, (int, float)):
            return node.value
        if isinstance(node, ast.BinOp) and type(node.op) in _SAFE_OPS:
            return _SAFE_OPS[type(node.op)](ev(node.left), ev(node.right))
        if isinstance(node, ast.UnaryOp) and type(node.op) in _SAFE_OPS:
            return _SAFE_OPS[type(node.op)](ev(node.operand))
        raise ValueError("不允许的表达式")
    return ev(ast.parse(s, mode="eval"))


# ================================================================ 窗口类
class AppWindow(tk.Frame):
    """一个可拖动 / 缩放 / 最小化 / 最大化的应用窗口（v4 玻璃质感标题栏）"""

    _cascade = 0
    _active = None  # 当前前台窗口

    def __init__(self, desktop, taskbar, title, width=560, height=400):
        super().__init__(desktop, bg=BORDER, bd=0)
        self.desktop = desktop
        self.taskbar = taskbar
        self.title_text = title
        self.maximized = False
        self.minimized = False
        self._normal_geom = None
        self._active_state = False
        self._hover_btn = -1

        # ---- 标题栏（画布绘制：渐变底 + 大号圆角按钮，整块都可点）
        self._tb_h = px(46)
        self.titlebar = tk.Canvas(self, height=self._tb_h, bd=0, highlightthickness=0,
                                  bg=TITLE_BG, cursor="arrow")
        self.titlebar.pack(side="top", fill="x")
        self._tb_font = tkfont.Font(family=UI_FONT, size=px(10), weight="bold")
        self._btn_font = tkfont.Font(family=UI_FONT, size=px(13))
        self._pressing_btn = False
        self.titlebar.bind("<Configure>", lambda e: self._paint_titlebar())
        self.titlebar.bind("<Button-1>", self._tb_press)
        self.titlebar.bind("<ButtonRelease-1>", self._tb_release)
        self.titlebar.bind("<B1-Motion>", self._drag_move)
        self.titlebar.bind("<Motion>", self._tb_motion)
        self.titlebar.bind("<Leave>", lambda e: self._hover(-1, False))
        self.titlebar.bind("<Double-Button-1>", self._tb_double)

        # ---- 内容区
        self.body = tk.Frame(self, bg=WIN_BG)
        self.body.pack(side="top", fill="both", expand=True, padx=1, pady=(0, 1))

        # ---- 右下角缩放手柄（加大触控热区）
        self.grip = tk.Label(self.body, text="◢", bg=WIN_BG, fg="#8a93a5",
                             font=("Segoe UI", px(14)), padx=6, pady=2,
                             cursor="bottom_right_corner")
        self.grip.place(relx=1.0, rely=1.0, anchor="se")
        self.grip.bind("<B1-Motion>", self._on_resize)

        self.key_handler = None    # 游戏等应用注册键盘回调（窗口级，无全局泄漏）
        self.wheel_handler = None  # 可滚动应用注册滚轮回调
        self.chip = None           # 导航栏上的窗口按钮
        if hasattr(taskbar, "add_task"):
            self.chip = taskbar.add_task(self, title)

        AppWindow._active = self

        # ---- 初始位置与尺寸（随屏幕大小自适应，小屏也不会超出）
        dw = desktop.winfo_width()
        dh = desktop.winfo_height()
        if dw < 50:
            dw = desktop.winfo_screenwidth()
        if dh < 50:
            dh = desktop.winfo_screenheight() - px(60)
        width = int(width * UI_SCALE)
        height = int(height * UI_SCALE)
        width = min(width, max(px(300), dw - px(16)))
        height = min(height, max(px(200), dh - px(16)))
        AppWindow._cascade = (AppWindow._cascade + 1) % 6
        x = min(px(20) + AppWindow._cascade * px(30), max(0, dw - width))
        y = min(px(10) + AppWindow._cascade * px(26), max(0, dh - height))
        self.place(x=x, y=y, width=width, height=height)
        self.lift()
        self._set_active(True)

    # ---- 标题栏绘制
    def _paint_titlebar(self):
        cv = self.titlebar
        if not cv.winfo_exists():
            return
        w = cv.winfo_width() or px(520)
        h = self._tb_h
        cv.delete("all")
        top = "#203253" if self._active_state else "#141f36"
        bot = "#0f1a30" if self._active_state else "#0d1628"
        for y in range(h):
            cv.create_line(0, y, w, y, fill=_mix_color(top, bot, y / max(1, h - 1)))
        cv.create_line(0, h - 1, w, h - 1,
                       fill=ACCENT if self._active_state else "#22304c")
        bw = px(56)
        cv.create_text(px(16), h // 2,
                       text=_ellipsis(self.title_text, max(px(90), w - 3 * bw - px(20))),
                       anchor="w", fill=TITLE_FG, font=self._tb_font, tags=("title",))
        for i, glyph in enumerate(("✕", "▢", "—")):
            x1 = w - i * bw
            x0 = x1 - bw
            fill = None
            if self._hover_btn == i:
                fill = "#e5484d" if i == 0 else "#31507f"
            else:
                fill = "#1a2740" if self._active_state else "#131d31"
            _round_rect(cv, x0 + px(5), px(5), x1 - px(5), h - px(5), px(9),
                        fill=fill, outline="", width=0)
            cv.create_text((x0 + x1) / 2, h // 2, text=glyph,
                           fill="#ffffff" if (i == 0 and self._hover_btn == 0) else "#cfdcf2",
                           font=self._btn_font)

    def _hover(self, i, on):
        self._hover_btn = i if on else -1
        self._paint_titlebar()

    # ---- 标题栏按钮：按 x 坐标命中的整块热区，手机上也点得中
    def _tb_index(self, x):
        w = self.titlebar.winfo_width() or 1
        if x >= w - 3 * px(56):
            return max(0, min(2, int((w - x) // px(56)))) if w - x >= 0 else -1
        return -1

    def _tb_press(self, e):
        self.focus_win()
        i = self._tb_index(e.x)
        if i >= 0:
            self._pressing_btn = True
            self._hover_btn = i
            self._paint_titlebar()
            return "break"
        self._pressing_btn = False
        if self.maximized:
            return "break"
        self._dx = e.x_root - self.winfo_x()
        self._dy = e.y_root - self.winfo_y()

    def _tb_release(self, e):
        if not getattr(self, "_pressing_btn", False):
            return
        self._pressing_btn = False
        i = self._tb_index(e.x)
        if i >= 0 and i == self._hover_btn:
            # 延迟到事件结束后再执行，避免在事件里销毁窗口导致界面卡死
            self.after_idle((self.close, self.toggle_max, self.minimize)[i])

    def _tb_motion(self, e):
        i = self._tb_index(e.x)
        if i != self._hover_btn:
            self._hover_btn = i
            self._paint_titlebar()

    def _tb_double(self, e):
        if self._tb_index(e.x) < 0:
            self.after_idle(self.toggle_max)

    def _set_active(self, on):
        self._active_state = on
        self.configure(bg="#3a6ad4" if on else BORDER)
        self._paint_titlebar()
        if self.chip is not None:
            self.chip.set_active(on and not self.minimized)

    # ---- 焦点 / 置顶
    def focus_win(self):
        prev = AppWindow._active
        if prev is not None and prev is not self:
            try:
                if prev.winfo_exists():
                    prev._set_active(False)
            except tk.TclError:
                pass
        AppWindow._active = self
        self.lift()
        if not self._active_state:
            self._set_active(True)

    # ---- 标题
    def set_title(self, text):
        self.title_text = text
        self._paint_titlebar()
        if self.chip is not None:
            self.chip.set_title(text)

    # ---- 拖动
    def _drag_start(self, e):
        self.focus_win()
        try:
            cur = self.titlebar.find_withtag("current")
            tags = self.titlebar.gettags(cur[0]) if cur else ()
            if any(str(t).startswith("btn") for t in tags):
                self._pressing_btn = True
                return
            self._pressing_btn = False
        except (tk.TclError, IndexError):
            self._pressing_btn = False
        if self.maximized:
            return
        self._dx = e.x_root - self.winfo_x()
        self._dy = e.y_root - self.winfo_y()

    def _drag_move(self, e):
        if self.maximized or getattr(self, "_pressing_btn", False):
            return
        x = max(-self.winfo_width() + 120, e.x_root - self._dx)
        y = max(0, e.y_root - self._dy)
        self.place_configure(x=x, y=y)

    # ---- 缩放
    def _on_resize(self, e):
        if self.maximized:
            return
        w = max(px(300), e.x_root - self.winfo_rootx())
        h = max(px(200), e.y_root - self.winfo_rooty())
        self.place_configure(width=w, height=h)

    # ---- 最小化 / 最大化 / 关闭
    def minimize(self):
        self._saved_geom = self._place_info()
        self.minimized = True
        self.place_forget()
        if self.chip is not None:
            self.chip.set_active(False)
        self._set_active(False)
        if AppWindow._active is self:
            AppWindow._active = None

    def restore(self):
        self.minimized = False
        if self.maximized:
            self.place(x=0, y=0,
                       width=self.desktop.winfo_width(),
                       height=self.desktop.winfo_height())
        else:
            geom = getattr(self, "_saved_geom", None) or {
                "x": 80, "y": 60, "width": 560, "height": 400}
            self.place(**geom)
        self.focus_win()

    def _place_info(self):
        info = self.place_info()
        return {k: info[k] for k in ("x", "y", "width", "height") if info.get(k)}

    def toggle_max(self):
        if self.maximized:
            self.maximized = False
            if self._normal_geom:
                self.place(**self._normal_geom)
        else:
            self._normal_geom = self._place_info()
            self.maximized = True
            self.place(x=0, y=0,
                       width=self.desktop.winfo_width(),
                       height=self.desktop.winfo_height())
        self.focus_win()

    def _task_click(self):
        if self.minimized:
            self.restore()
        elif AppWindow._active is self:
            self.minimize()  # 已在前台 → 最小化
        else:
            self.focus_win()  # 在后台 → 置顶

    def close(self):
        if AppWindow._active is self:
            AppWindow._active = None
        self.key_handler = None
        self.wheel_handler = None
        if self.chip is not None:
            try:
                self.chip.destroy()
            except tk.TclError:
                pass
            self.chip = None
        if hasattr(self.taskbar, "refresh_active"):
            self.taskbar.refresh_active()
        self.destroy()


# ================================================================ 应用：记事本
def app_notepad(desktop, taskbar, filepath=None):
    win = AppWindow(desktop, taskbar, "记事本", 620, 460)

    menubar = tk.Frame(win.body, bg="#e9ecf3")
    menubar.pack(side="top", fill="x")

    text_wrap = tk.Frame(win.body, bg="white")
    text_wrap.pack(fill="both", expand=True)
    text = tk.Text(text_wrap, undo=True, font=(MONO_FONT, px(11)),
                   bg="white", fg="#222", relief="flat", padx=8, pady=6)
    tsb = tk.Scrollbar(text_wrap, command=text.yview, width=16)
    text.config(yscrollcommand=tsb.set)
    tsb.pack(side="right", fill="y")
    text.pack(side="left", fill="both", expand=True)

    state = {"path": filepath}

    def refresh_title():
        name = os.path.basename(state["path"]) if state["path"] else "无标题"
        win.set_title(f"{name} - 记事本")

    def new():
        text.delete("1.0", "end")
        state["path"] = None
        refresh_title()

    def open_file():
        p = filedialog.askopenfilename(
            filetypes=[("文本文件", "*.txt *.py *.md *.log *.csv"), ("所有文件", "*.*")])
        if p:
            load(p)

    def load(p):
        try:
            with open(p, "r", encoding="utf-8", errors="replace") as f:
                content = f.read()
        except OSError as err:
            messagebox.showerror("记事本", f"无法打开文件：\n{err}")
            return
        text.delete("1.0", "end")
        text.insert("1.0", content)
        state["path"] = p
        refresh_title()

    def save():
        p = state["path"]
        if not p:
            p = filedialog.asksaveasfilename(
                defaultextension=".txt",
                filetypes=[("文本文件", "*.txt"), ("所有文件", "*.*")])
            if not p:
                return
        try:
            with open(p, "w", encoding="utf-8") as f:
                f.write(text.get("1.0", "end-1c"))
        except OSError as err:
            messagebox.showerror("记事本", f"保存失败：\n{err}")
            return
        state["path"] = p
        refresh_title()

    for label, cmd in (("新建", new), ("打开", open_file), ("保存", save)):
        tk.Button(menubar, text=label, relief="flat", bg="#e9ecf3",
                  activebackground="#d5dbe8", bd=0, padx=12, pady=4,
                  font=(UI_FONT, px(9)), command=cmd).pack(side="left")

    if filepath:
        load(filepath)
    return win


# ================================================================ 应用：计算器
def app_calculator(desktop, taskbar):
    win = AppWindow(desktop, taskbar, "计算器", 320, 430)
    win.body.config(bg="#20242e")

    expr = tk.StringVar(value="0")
    display = tk.Label(win.body, textvariable=expr, bg="#20242e", fg="white",
                       font=(MONO_FONT, px(24)), anchor="e", padx=12)
    display.pack(fill="x", pady=(14, 8), ipady=10)

    grid = tk.Frame(win.body, bg="#20242e")
    grid.pack(fill="both", expand=True, padx=8, pady=(0, 8))

    def press(key):
        cur = expr.get()
        if key == "C":
            expr.set("0")
        elif key == "⌫":
            expr.set(cur[:-1] if len(cur) > 1 else "0")
        elif key == "=":
            try:
                s = cur.replace("×", "*").replace("÷", "/")
                result = safe_eval(s)
                if isinstance(result, float) and result.is_integer():
                    result = int(result)
                expr.set(str(result))
            except Exception:
                expr.set("错误")
        else:
            if cur in ("0", "错误") and key not in ".+-×÷()%":
                expr.set(key)
            else:
                expr.set(cur + key)
        # 长表达式自动缩小字号，避免溢出
        display.config(font=(MONO_FONT, px(24) if len(expr.get()) <= 14 else px(14)))

    rows = [
        ["C", "⌫", "%", "÷"],
        ["7", "8", "9", "×"],
        ["4", "5", "6", "-"],
        ["1", "2", "3", "+"],
        ["(", "0", ")", "="],
    ]
    for r, row in enumerate(rows):
        grid.rowconfigure(r, weight=1)
        for c, key in enumerate(row):
            grid.columnconfigure(c, weight=1)
            bg = ACCENT if key == "=" else ("#3a4152" if key in "C⌫%÷×-+()" else "#2c3140")
            b = tk.Button(grid, text=key, bg=bg, fg="white", relief="flat",
                          activebackground="#4a5570", activeforeground="white",
                          font=("Segoe UI", px(13)), bd=0,
                          command=lambda k=key: press(k))
            b.grid(row=r, column=c, sticky="nsew", padx=3, pady=3)
    return win


# ================================================================ 应用：文件管理器
def app_computer(desktop, taskbar, shell=None):
    """此电脑：管理电脑本身（设备、驱动器、常用位置），资源管理器只是入口之一。"""
    win = AppWindow(desktop, taskbar, "此电脑", 640, 480)
    tk.Label(win.body, text="设备与驱动器", bg=WIN_BG, fg="#1b2436",
             font=(UI_FONT, px(12), "bold")).pack(anchor="w", padx=18, pady=(14, 6))

    def open_path(path):
        if path and os.path.exists(path):
            shell.launch(lambda: app_explorer(desktop, taskbar, start_path=path, shell=shell))
        else:
            messagebox.showinfo("此电脑", "该位置在当前电脑上不可用。")

    def drive_bar(title, desc, path):
        row = tk.Frame(win.body, bg="white", highlightbackground="#dde4f1", highlightthickness=1)
        row.pack(fill="x", padx=18, pady=3)
        tk.Button(row, text="💽", relief="flat", bd=0, bg="white",
                  command=lambda: open_path(path)).pack(side="left", padx=(10, 4), pady=6)
        col = tk.Frame(row, bg="white")
        col.pack(side="left", fill="x", expand=True)
        tk.Label(col, text=title, bg="white", fg="#1b2436", anchor="w",
                 font=(UI_FONT, px(10), "bold")).pack(anchor="w")
        tk.Label(col, text=desc, bg="white", fg="#7d879c", anchor="w",
                 font=(UI_FONT, px(8))).pack(anchor="w")
        tk.Button(row, text="打开", relief="flat", bd=0, bg="#e8edf7", fg="#22314d",
                  padx=10, font=(UI_FONT, px(9)), command=lambda: open_path(path)).pack(side="right", padx=10)

    system_drive = os.environ.get("SystemDrive", "C:") + "\\"
    drive_bar("本地磁盘 C:", "系统盘 · 管理 Windows 与程序文件", system_drive)
    if os.path.exists("D:\\"):
        drive_bar("本地磁盘 D:", "资料盘 · 文档、项目与备份", "D:\\")
    else:
        drive_bar("本地磁盘 D:", "当前电脑没有 D: 盘", "")
    drive_bar("Nebula 云盘", "已同步的文件（演示位置）", "")

    tk.Label(win.body, text="常用位置", bg=WIN_BG, fg="#1b2436",
             font=(UI_FONT, px(12), "bold")).pack(anchor="w", padx=18, pady=(14, 6))
    places = [
        ("桌面", os.path.join(os.path.expanduser("~"), "Desktop")),
        ("文档", os.path.join(os.path.expanduser("~"), "Documents")),
        ("下载", os.path.join(os.path.expanduser("~"), "Downloads")),
        ("图片", os.path.join(os.path.expanduser("~"), "Pictures")),
    ]
    for name, path in places:
        row = tk.Frame(win.body, bg=WIN_BG)
        row.pack(fill="x", padx=18, pady=2)
        tk.Button(row, text="📁 " + name, relief="flat", bd=0, bg="#e8edf7", fg="#22314d",
                  anchor="w", padx=10, font=(UI_FONT, px(9)),
                  command=lambda p=path: open_path(p if os.path.exists(p) else os.path.expanduser("~"))
                  ).pack(side="left", fill="x", expand=True)
        tk.Button(row, text="打开", relief="flat", bd=0, bg="#e8edf7", fg="#22314d",
                  padx=10, font=(UI_FONT, px(9)),
                  command=lambda p=path: open_path(p if os.path.exists(p) else os.path.expanduser("~"))
                  ).pack(side="left", padx=(4, 0))

    tk.Frame(win.body, bg=WIN_BG, height=10).pack(fill="x")
    tk.Button(win.body, text="🗂 资源管理器（浏览所有文件和文件夹）", relief="flat", bd=0,
              bg=ACCENT, fg="white", padx=14, pady=7, font=(UI_FONT, px(10)),
              command=lambda: shell.launch(lambda: app_explorer(desktop, taskbar, shell=shell))
              ).pack(anchor="w", padx=18, pady=(2, 12))
    return win


def app_explorer(desktop, taskbar, start_path=None, shell=None):
    win = AppWindow(desktop, taskbar, "资源管理器", 640, 460)

    top = tk.Frame(win.body, bg="#e9ecf3")
    top.pack(fill="x")
    tk.Button(top, text="⬆ 上级", relief="flat", bg="#e9ecf3", bd=0, padx=10,
              font=(UI_FONT, px(9)),
              command=lambda: navigate(os.path.dirname(path_var.get()))).pack(side="left", pady=4)
    tk.Button(top, text="🏠 主目录", relief="flat", bg="#e9ecf3", bd=0, padx=10,
              font=(UI_FONT, px(9)),
              command=lambda: navigate(os.path.expanduser("~"))).pack(side="left")
    if shell is not None:
        # “关于此系统”不再是桌面独立应用，从“此电脑”里打开
        tk.Button(top, text="🪐 关于此系统", relief="flat", bg="#e9ecf3", bd=0, padx=10,
                  font=(UI_FONT, px(9)),
                  command=lambda: shell.launch(lambda: app_about_system(shell))).pack(side="left")

    path_var = tk.StringVar()
    tk.Entry(top, textvariable=path_var, relief="flat", bg="white",
             font=(MONO_FONT, px(10))).pack(side="left", fill="x", expand=True, padx=8, pady=6)

    lst = tk.Listbox(win.body, font=(UI_FONT, px(10)), relief="flat",
                     activestyle="none", selectbackground=ACCENT)
    lst.pack(fill="both", expand=True, padx=2, pady=2)
    scroll = tk.Scrollbar(lst)
    scroll.pack(side="right", fill="y")
    lst.config(yscrollcommand=scroll.set)
    scroll.config(command=lst.yview)

    entries = []

    def navigate(p):
        p = os.path.abspath(p)
        try:
            names = sorted(os.listdir(p), key=lambda n: (not os.path.isdir(os.path.join(p, n)), n.lower()))
        except OSError as err:
            messagebox.showerror("文件管理器", f"无法访问：\n{err}")
            return
        path_var.set(p)
        # 标题只显示当前目录名，避免长路径撑坏标题栏 / 任务栏
        win.set_title((os.path.basename(p) or p) + " - 资源管理器")
        lst.delete(0, "end")
        entries.clear()
        for n in names:
            full = os.path.join(p, n)
            is_dir = os.path.isdir(full)
            lst.insert("end", ("📁 " if is_dir else "📄 ") + n)
            entries.append(full)

    def on_open(_e):
        sel = lst.curselection()
        if not sel:
            return
        target = entries[sel[0]]
        if os.path.isdir(target):
            navigate(target)
        elif target.lower().endswith((".txt", ".py", ".md", ".log", ".csv", ".json")):
            app_notepad(desktop, taskbar, filepath=target)
        else:
            messagebox.showinfo("文件管理器", "该类型文件暂不支持在系统内打开。")

    # 单击打开，但按下与释放必须在同一行：拖动 / 滚动不会误触
    pressed = {"i": None}
    lst.bind("<Button-1>", lambda e: pressed.update(i=lst.nearest(e.y)))
    lst.bind("<ButtonRelease-1>",
             lambda e: on_open(e) if lst.nearest(e.y) == pressed["i"] else None)
    navigate(start_path or os.path.expanduser("~"))
    return win


# ================================================================ 应用：画图
def app_paint(desktop, taskbar):
    win = AppWindow(desktop, taskbar, "画图", 640, 480)

    tools = tk.Frame(win.body, bg="#e9ecf3")
    tools.pack(fill="x")

    state = {"color": "#222222", "last": None}
    colors = ["#222222", "#e81123", "#ff8c00", "#ffd700",
              "#107c10", "#0f6cbd", "#881798", "#ffffff"]

    def pick(c):
        state["color"] = c
        cur.config(bg=c)

    for c in colors:
        b = tk.Button(tools, bg=c, width=2, relief="flat", bd=1,
                      command=lambda cc=c: pick(cc))
        b.pack(side="left", padx=2, pady=5)

    cur = tk.Label(tools, bg=state["color"], width=3, relief="sunken")
    cur.pack(side="left", padx=8)

    size_var = tk.IntVar(value=4)
    tk.Label(tools, text="笔刷", bg="#e9ecf3",
             font=(UI_FONT, px(9))).pack(side="left")
    tk.Scale(tools, from_=1, to=20, orient="horizontal", variable=size_var,
             bg="#e9ecf3", highlightthickness=0, length=110).pack(side="left")

    canvas = tk.Canvas(win.body, bg="white", highlightthickness=0, cursor="pencil")
    canvas.pack(fill="both", expand=True, padx=2, pady=2)

    tk.Button(tools, text="清空", relief="flat", bg="#e9ecf3", bd=0, padx=10,
              font=(UI_FONT, px(9)),
              command=lambda: canvas.delete("all")).pack(side="right", padx=6)

    def start(e):
        state["last"] = (e.x, e.y)

    def draw(e):
        if state["last"]:
            x0, y0 = state["last"]
            canvas.create_line(x0, y0, e.x, e.y, fill=state["color"],
                               width=size_var.get(), capstyle="round", smooth=True)
        state["last"] = (e.x, e.y)

    def stop(_e):
        state["last"] = None

    canvas.bind("<Button-1>", start)
    canvas.bind("<B1-Motion>", draw)
    canvas.bind("<ButtonRelease-1>", stop)
    return win


# ================================================================ 应用：扫雷
def app_minesweeper(desktop, taskbar):
    win = AppWindow(desktop, taskbar, "扫雷", 380, 460)
    N, MINES = 9, 10

    head = tk.Frame(win.body, bg=WIN_BG)
    head.pack(fill="x", pady=6)
    info = tk.Label(head, text=f"剩余雷数：{MINES}", bg=WIN_BG,
                    font=(UI_FONT, px(10)))
    info.pack(side="left", padx=12)

    board = tk.Frame(win.body, bg=WIN_BG)
    board.pack(expand=True)

    game = {}

    # 触屏没有右键 → 提供“插旗模式”开关
    flag_btn = tk.Button(head, text="🚩 插旗:关", relief="flat", bg="#e9ecf3",
                         bd=0, padx=8, font=(UI_FONT, px(9)))
    flag_btn.pack(side="left", padx=4)

    def toggle_flag_mode():
        game["flag_mode"] = not game.get("flag_mode", False)
        on = game["flag_mode"]
        flag_btn.config(text="🚩 插旗:开" if on else "🚩 插旗:关",
                        bg="#ffd7d7" if on else "#e9ecf3")

    flag_btn.config(command=toggle_flag_mode)

    def reset():
        flag_mode = game.get("flag_mode", False)
        game.clear()
        game.update(mines=set(), revealed=set(), flags=set(),
                    started=False, over=False, buttons={}, flag_mode=flag_mode)
        info.config(text=f"剩余雷数：{MINES}")
        for w in board.winfo_children():
            w.destroy()
        for r in range(N):
            for c in range(N):
                b = tk.Button(board, text="", width=3, height=1, relief="raised",
                              bg="#d8dde8", font=("Segoe UI", px(9), "bold"), bd=1)
                b.grid(row=r, column=c, padx=1, pady=1)
                b.bind("<Button-1>", lambda e, rc=(r, c): reveal(rc))
                b.bind("<Button-3>", lambda e, rc=(r, c): flag(rc))
                game["buttons"][(r, c)] = b

    tk.Button(head, text="重新开始", relief="flat", bg="#e9ecf3", bd=0, padx=10,
              font=(UI_FONT, px(9)), command=reset).pack(side="right", padx=10)

    def neighbors(rc):
        r, c = rc
        for dr in (-1, 0, 1):
            for dc in (-1, 0, 1):
                if dr == dc == 0:
                    continue
                nr, nc = r + dr, c + dc
                if 0 <= nr < N and 0 <= nc < N:
                    yield (nr, nc)

    def count(rc):
        return sum(1 for nb in neighbors(rc) if nb in game["mines"])

    def flag(rc):
        if game["over"] or rc in game["revealed"]:
            return
        b = game["buttons"][rc]
        if rc in game["flags"]:
            game["flags"].discard(rc)
            b.config(text="", bg="#d8dde8")
        else:
            game["flags"].add(rc)
            b.config(text="⚑", fg="#e81123")
        info.config(text=f"剩余雷数：{MINES - len(game['flags'])}")

    def reveal(rc):
        if game.get("flag_mode"):
            flag(rc)
            return
        if game["over"] or rc in game["flags"] or rc in game["revealed"]:
            return
        if not game["started"]:
            cells = [(r, c) for r in range(N) for c in range(N) if (r, c) != rc]
            game["mines"] = set(random.sample(cells, MINES))
            game["started"] = True
        if rc in game["mines"]:
            game["over"] = True
            for m in game["mines"]:
                game["buttons"][m].config(text="💣", bg="#e81123", relief="sunken")
            messagebox.showinfo("扫雷", "踩到雷了！点击“重新开始”再来一局。")
            return
        stack = [rc]
        while stack:
            cur = stack.pop()
            if cur in game["revealed"] or cur in game["flags"]:
                continue
            game["revealed"].add(cur)
            n = count(cur)
            b = game["buttons"][cur]
            b.config(text=str(n) if n else "", relief="sunken", bg="#eef1f6",
                     fg=["#222", "#0f6cbd", "#107c10", "#e81123",
                         "#881798", "#a05a00", "#008b8b", "#222", "#666"][n])
            if n == 0:
                stack.extend(nb for nb in neighbors(cur) if nb not in game["revealed"])
        if len(game["revealed"]) == N * N - MINES:
            game["over"] = True
            messagebox.showinfo("扫雷", "恭喜，你赢了！🎉")

    reset()
    return win


# ================================================================ 应用：设置
def app_settings(desktop, taskbar, os_shell):
    win = AppWindow(desktop, taskbar, "设置", 520, 600)

    wrap = tk.Frame(win.body, bg=WIN_BG)
    wrap.pack(fill="both", expand=True)
    cv = tk.Canvas(wrap, bg=WIN_BG, highlightthickness=0)
    sb = tk.Scrollbar(wrap, orient="vertical", command=cv.yview, width=16)
    cv.configure(yscrollcommand=sb.set)
    sb.pack(side="right", fill="y")
    cv.pack(side="left", fill="both", expand=True)
    page = tk.Frame(cv, bg=WIN_BG)
    pid = cv.create_window((0, 0), window=page, anchor="nw")
    page.bind("<Configure>", lambda e: cv.configure(scrollregion=cv.bbox("all")))
    cv.bind("<Configure>", lambda e: cv.itemconfig(pid, width=e.width))
    win.wheel_handler = lambda e, d: cv.yview_scroll(d * 3, "units") if cv.winfo_exists() else None

    def section(title, sub=""):
        box = tk.Frame(page, bg=WIN_BG)
        box.pack(fill="x", padx=18, pady=(16, 2))
        tk.Label(box, text=title, bg=WIN_BG, fg="#1b2436",
                 font=(UI_FONT, px(12), "bold")).pack(anchor="w")
        if sub:
            tk.Label(box, text=sub, bg=WIN_BG, fg="#7d879c",
                     font=(UI_FONT, px(8))).pack(anchor="w", pady=(2, 0))
        return box

    # ---------------- 壁纸
    section("桌面壁纸", "图片壁纸 · 明暗与模糊可调 · 渐变预设保留")

    row = tk.Frame(page, bg=WIN_BG)
    row.pack(fill="x", padx=18, pady=8)

    prev = tk.Canvas(row, width=240, height=144, highlightthickness=1,
                     highlightbackground="#dbe3f2", bg="#0a1d3a")
    prev.pack(side="left")

    side = tk.Frame(row, bg=WIN_BG)
    side.pack(side="left", fill="both", expand=True, padx=12)
    cur_lb = tk.Label(side, text="", bg=WIN_BG, fg="#445069",
                      font=(UI_FONT, px(9)), anchor="w", wraplength=280)
    cur_lb.pack(anchor="w", pady=(2, 8))

    def flat_btn(parent, text, cmd, primary=False):
        b = tk.Button(parent, text=text, relief="flat", bd=0, padx=12, pady=5,
                      bg=ACCENT if primary else "#e8edf7",
                      fg="white" if primary else "#22314d",
                      activebackground=ACCENT_DARK if primary else "#d7e0f2",
                      activeforeground="white" if primary else "#22314d",
                      font=(UI_FONT, px(9)), cursor="hand2", command=cmd)
        b.pack(anchor="w", pady=2)
        return b

    def choose_image():
        p = filedialog.askopenfilename(
            title="选择壁纸图片",
            filetypes=[("图片", "*.jpg *.jpeg *.png *.webp *.bmp *.gif"), ("所有文件", "*.*")])
        if p:
            os_shell.set_wallpaper_image(p)
            refresh()

    def use_builtin():
        os_shell.use_builtin_wallpaper()
        refresh()

    def use_default():
        os_shell.set_wallpaper(list(DEFAULT_WALLPAPER))
        refresh()

    flat_btn(side, "选择本地图片…", choose_image, primary=True)
    flat_btn(side, "使用内置星云壁纸", use_builtin)
    flat_btn(side, "恢复默认渐变", use_default)

    # 明暗 / 模糊
    tune = tk.Frame(page, bg=WIN_BG)
    tune.pack(fill="x", padx=18, pady=(2, 4))

    dark_var = tk.DoubleVar(value=int(os_shell.wall_dark * 100))
    blur_var = tk.DoubleVar(value=int(os_shell.wall_blur * 10))

    tk.Label(tune, text="明暗", bg=WIN_BG, fg="#445069",
             font=(UI_FONT, px(9))).grid(row=0, column=0, sticky="w")
    dark_lb = tk.Label(tune, text="", bg=WIN_BG, fg="#7d879c",
                       font=(UI_FONT, px(8)), width=5)
    dark_lb.grid(row=0, column=2, sticky="w")

    def on_dark(v):
        os_shell.wall_dark = max(0.0, min(0.85, float(v) / 100))
        dark_lb.config(text=f"{int(float(v))}%")
        redraw_preview()
        os_shell.redraw_wallpaper()

    dark_scale = tk.Scale(tune, from_=0, to=85, orient="horizontal",
                          variable=dark_var, showvalue=0, length=252,
                          bg=WIN_BG, highlightthickness=0, troughcolor="#dbe3f2",
                          command=on_dark)
    dark_scale.grid(row=0, column=1, padx=8, sticky="w")

    tk.Label(tune, text="模糊", bg=WIN_BG, fg="#445069",
             font=(UI_FONT, px(9))).grid(row=1, column=0, sticky="w")
    blur_lb = tk.Label(tune, text="" if _PIL_OK else "需 Pillow", bg=WIN_BG, fg="#7d879c",
                       font=(UI_FONT, px(8)), width=5)
    blur_lb.grid(row=1, column=2, sticky="w")

    def on_blur(v):
        if not _PIL_OK:
            return
        os_shell.wall_blur = max(0.0, min(1.2, float(v) / 10))
        blur_lb.config(text=f"{float(v):.0f}")
        redraw_preview()
        os_shell.redraw_wallpaper()

    blur_scale = tk.Scale(tune, from_=0, to=12, orient="horizontal",
                          variable=blur_var, showvalue=0, length=252,
                          bg=WIN_BG, highlightthickness=0, troughcolor="#dbe3f2",
                          command=on_blur)
    blur_scale.grid(row=1, column=1, padx=8, sticky="w")
    if not _PIL_OK:
        blur_scale.config(state="disabled")

    # 渐变预设
    section("渐变预设", "轻触即换")
    swatches = tk.Frame(page, bg=WIN_BG)
    swatches.pack(anchor="w", padx=18, pady=6)
    for i, (name, c1, c2) in enumerate(GRADIENT_PRESETS):
        cell = tk.Frame(swatches, bg=WIN_BG, cursor="hand2")
        cell.grid(row=i // 3, column=i % 3, padx=6, pady=5)
        sw = tk.Frame(cell, width=92, height=44, relief="flat", bd=0)
        sw.pack()
        sw.pack_propagate(False)
        tk.Frame(sw, bg=c1, height=22).pack(fill="x")
        tk.Frame(sw, bg=c2, height=22).pack(fill="x")
        tk.Label(cell, text=name, bg=WIN_BG, fg="#55617a",
                 font=(UI_FONT, px(8))).pack()

        def bind_all(w, a=c1, b=c2):
            w.bind("<Button-1>", lambda e: (os_shell.set_wallpaper([a, b]), refresh()))
            for sub in w.winfo_children():
                bind_all(sub, a, b)

        bind_all(cell)

    # ---------------- 开发者选项
    if getattr(os_shell, "dev_mode", False):
        section("开发者选项", "已通过「关于系统」图标三击开启")
        dev = tk.Frame(page, bg="white", highlightbackground="#e0c989", highlightthickness=1)
        dev.pack(fill="x", padx=18, pady=8)
        tk.Label(dev, text="开发者模式已开启", bg="white", fg="#9a6b00", anchor="w",
                 font=(UI_FONT, px(10), "bold")).pack(anchor="w", padx=12, pady=(10, 2))
        tk.Label(dev, text="可在这里关闭；关闭后「关于系统」需要重新三击开启。",
                 bg="white", fg="#7d879c", anchor="w", wraplength=440,
                 font=(UI_FONT, px(8))).pack(anchor="w", padx=12)

        def close_dev():
            os_shell.dev_mode = False
            os_shell.save_state()
            messagebox.showinfo("开发者选项", "开发者模式已关闭。")
            try:
                win.destroy()
            except Exception:
                pass

        tk.Button(dev, text="关闭开发者模式", relief="flat", bd=0, bg="#f3e3e3", fg="#9b2c2c",
                  padx=12, pady=5, font=(UI_FONT, px(9)), command=close_dev).pack(anchor="w", padx=12, pady=(6, 12))

    # ---------------- 系统信息
    section("系统信息", "外观与版本")
    info = tk.Frame(page, bg="white")
    info.pack(fill="x", padx=18, pady=8)
    rows_static = [
        ("系统名称", f"{OS_NAME}（{OS_NAME_EN}）"),
        ("版本", f"{OS_VERSION}"),
        ("内核", "Python 3 + tkinter（标准库）"),
        ("壁纸渲染", "Pillow 高质量" if _PIL_OK else "tkinter 原生（可选装 Pillow）"),
        ("运行平台", "Windows / macOS / Linux / Android(Pydroid 3)"),
    ]
    for i, (k, v) in enumerate(rows_static):
        tk.Label(info, text=k, bg="white", fg="#8892a6", anchor="w", width=10,
                 font=(UI_FONT, px(9))).grid(row=i, column=0, padx=(12, 6), pady=4, sticky="w")
        tk.Label(info, text=v, bg="white", fg="#22304a", anchor="w",
                 font=(UI_FONT, px(9))).grid(row=i, column=1, pady=4, sticky="w")

    tk.Label(page, text="提示：把图片放进脚本同目录（wallpapers 文件夹）并命名为\n"
                        "wallpaper.jpg / nebula.jpg，启动时会自动使用。",
             bg=WIN_BG, fg="#98a2b6", justify="left",
             font=(UI_FONT, px(8))).pack(anchor="w", padx=20, pady=(0, 14))

    def redraw_preview():
        prev.delete("all")
        os_shell.draw_wall_thumb(prev, 240, 144)
        cur_lb.config(text=os_shell.wallpaper_summary())

    def refresh():
        redraw_preview()
        dark_var.set(int(os_shell.wall_dark * 100))
        blur_var.set(int(os_shell.wall_blur * 10))

    redraw_preview()
    cur_lb.config(text=os_shell.wallpaper_summary())
    dark_lb.config(text=f"{int(os_shell.wall_dark * 100)}%")
    if _PIL_OK:
        blur_lb.config(text=f"{os_shell.wall_blur * 10:.0f}")
    win.wall_refresh = refresh
    return win


# ================================================================ 应用：终端
def app_terminal(desktop, taskbar, shell):
    win = AppWindow(desktop, taskbar, "终端", 620, 420)
    win.body.config(bg="#0c0c0c")
    out = tk.Text(win.body, bg="#0c0c0c", fg="#d0d0d0", relief="flat",
                  font=(MONO_FONT, px(11)), state="disabled", padx=8, pady=6)
    out.pack(fill="both", expand=True)
    row = tk.Frame(win.body, bg="#0c0c0c")
    row.pack(fill="x")
    cwd = {"p": os.path.expanduser("~")}
    prompt = tk.Label(row, text="", bg="#0c0c0c", fg="#4cc2ff", font=(MONO_FONT, px(11)))
    prompt.pack(side="left", padx=(8, 0), pady=4)
    ent = tk.Entry(row, bg="#0c0c0c", fg="white", insertbackground="white",
                   relief="flat", font=(MONO_FONT, px(11)))
    ent.pack(side="left", fill="x", expand=True, padx=4, pady=4)
    ent.focus_set()

    def show(s):
        out.config(state="normal")
        out.insert("end", s + "\n")
        out.see("end")
        out.config(state="disabled")

    def refresh_prompt():
        prompt.config(text=cwd["p"] + ">")

    def run(_e=None):
        cmd = ent.get().strip()
        ent.delete(0, "end")
        show(cwd["p"] + "> " + cmd)
        if not cmd:
            return
        parts = cmd.split(maxsplit=1)
        c = parts[0].lower()
        arg = parts[1] if len(parts) > 1 else ""
        if c == "help":
            show("可用命令: help  ver  time  dir  cd <目录>  echo <文本>  cls  open <应用名>  exit")
        elif c == "ver":
            show(f"星云 OS (Nebula OS) {OS_VERSION} [Python + tkinter]")
        elif c == "time":
            show(time.strftime("%Y-%m-%d %H:%M:%S"))
        elif c == "cls":
            out.config(state="normal"); out.delete("1.0", "end"); out.config(state="disabled")
        elif c == "echo":
            show(arg)
        elif c == "dir":
            p = arg or cwd["p"]
            try:
                for n in sorted(os.listdir(p)):
                    tag = "<DIR> " if os.path.isdir(os.path.join(p, n)) else "      "
                    show(tag + n)
            except OSError as err:
                show(f"错误: {err}")
        elif c == "cd":
            p = os.path.abspath(os.path.join(cwd["p"], arg)) if arg else cwd["p"]
            if os.path.isdir(p):
                cwd["p"] = p
                refresh_prompt()
            else:
                show("错误: 目录不存在")
        elif c == "open":
            if not arg:
                show("用法: open <应用名>，例如 open 记事本")
                return
            for icon, name, launcher in shell.apps:
                if arg and arg in name:
                    shell.launch(launcher)
                    show(f"已启动: {name}")
                    break
            else:
                show("错误: 找不到应用（试试 open 记事本）")
        elif c == "exit":
            win.close()
        else:
            show(f"'{c}' 不是内部命令，输入 help 查看帮助。")

    ent.bind("<Return>", run)
    refresh_prompt()
    show("星云 OS 终端 v3.0 — 输入 help 查看命令。")
    return win


# ================================================================ 应用：待办清单
def app_todo(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "待办清单", 420, 460)
    top = tk.Frame(win.body, bg=WIN_BG)
    top.pack(fill="x", padx=10, pady=10)
    ent = tk.Entry(top, font=(UI_FONT, px(11)), relief="solid", bd=1)
    ent.pack(side="left", fill="x", expand=True, ipady=4)
    lst = tk.Frame(win.body, bg=WIN_BG)
    lst.pack(fill="both", expand=True, padx=10)
    count = tk.Label(win.body, text="", bg=WIN_BG, fg="#666",
                     font=(UI_FONT, px(9)))
    count.pack(pady=6)

    tasks = []

    def refresh_count():
        count.config(text=f"共 {len(tasks)} 项待办")

    def add(_e=None):
        text = ent.get().strip()
        if not text:
            return
        ent.delete(0, "end")
        row = tk.Frame(lst, bg="white")
        row.pack(fill="x", pady=2)
        var = tk.BooleanVar(value=False)

        def toggle():
            cb.config(fg="#999" if var.get() else "#222")

        cb = tk.Checkbutton(row, text=text, variable=var, bg="white", anchor="w",
                            font=(UI_FONT, px(10)), command=toggle)
        cb.pack(side="left", fill="x", expand=True)
        tasks.append(row)

        def remove():
            tasks.remove(row)
            row.destroy()
            refresh_count()

        tk.Button(row, text="✕", relief="flat", bg="white", fg="#e81123", bd=0,
                  command=remove).pack(side="right", padx=4)
        refresh_count()

    tk.Button(top, text="添加", relief="flat", bg=ACCENT, fg="white", bd=0,
              padx=12, font=(UI_FONT, px(10)), command=add).pack(side="left", padx=(6, 0))
    ent.bind("<Return>", add)
    refresh_count()
    return win


# ================================================================ 应用：2048
def app_2048(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "2048", 380, 500)
    win.body.config(bg="#faf8ef")
    head = tk.Frame(win.body, bg="#faf8ef")
    head.pack(fill="x", pady=8)
    score = {"v": 0}
    score_lb = tk.Label(head, text="得分: 0", bg="#faf8ef", fg="#776e65",
                        font=(UI_FONT, px(12), "bold"))
    score_lb.pack(side="left", padx=14)
    board = [[0] * 4 for _ in range(4)]
    grid = tk.Frame(win.body, bg="#bbada0")
    grid.pack(padx=10, pady=4)
    cells = {}
    colors = {0: "#cdc1b4", 2: "#eee4da", 4: "#ede0c8", 8: "#f2b179", 16: "#f59563",
              32: "#f67c5f", 64: "#f65e3b", 128: "#edcf72", 256: "#edcc61",
              512: "#edc850", 1024: "#edc53f", 2048: "#edc22e"}
    for r in range(4):
        for c in range(4):
            lb = tk.Label(grid, text="", width=4, height=2, bg=colors[0],
                          fg="#776e65", font=("Segoe UI", px(15), "bold"))
            lb.grid(row=r, column=c, padx=3, pady=3)
            cells[(r, c)] = lb

    def spawn():
        empty = [(r, c) for r in range(4) for c in range(4) if board[r][c] == 0]
        if empty:
            r, c = random.choice(empty)
            board[r][c] = 4 if random.random() < 0.1 else 2

    def render():
        for r in range(4):
            for c in range(4):
                v = board[r][c]
                cells[(r, c)].config(
                    text=str(v) if v else "",
                    bg=colors.get(v, "#3c3a32"),
                    fg="#776e65" if v in (2, 4) else "white")
        score_lb.config(text=f"得分: {score['v']}")

    def slide(vals):
        nz = [v for v in vals if v]
        out, gain, i = [], 0, 0
        while i < len(nz):
            if i + 1 < len(nz) and nz[i] == nz[i + 1]:
                out.append(nz[i] * 2); gain += nz[i] * 2; i += 2
            else:
                out.append(nz[i]); i += 1
        return out + [0] * (4 - len(out)), gain

    def move(direction):
        changed = False
        for i in range(4):
            if direction == "L":
                idx = [(i, j) for j in range(4)]
            elif direction == "R":
                idx = [(i, 3 - j) for j in range(4)]
            elif direction == "U":
                idx = [(j, i) for j in range(4)]
            else:
                idx = [(3 - j, i) for j in range(4)]
            vals = [board[r][c] for r, c in idx]
            new, gain = slide(vals)
            if new != vals:
                changed = True
                score["v"] += gain
                for (r, c), v in zip(idx, new):
                    board[r][c] = v
        if changed:
            spawn(); render()
            if not any(board[r][c] == 0 for r in range(4) for c in range(4)):
                can = any(
                    (c < 3 and board[r][c] == board[r][c + 1]) or
                    (r < 3 and board[r][c] == board[r + 1][c])
                    for r in range(4) for c in range(4))
                if not can:
                    messagebox.showinfo("2048", f"游戏结束！得分 {score['v']}")

    def restart():
        for r in range(4):
            for c in range(4):
                board[r][c] = 0
        score["v"] = 0
        spawn(); spawn(); render()

    tk.Button(head, text="重新开始", relief="flat", bg="#8f7a66", fg="white", bd=0,
              padx=10, font=(UI_FONT, px(9)), command=restart).pack(side="right", padx=12)

    # 触屏方向键
    pad = tk.Frame(win.body, bg="#faf8ef")
    pad.pack(pady=6)
    for txt, d, rr, cc in (("▲", "U", 0, 1), ("◀", "L", 1, 0),
                           ("▼", "D", 1, 1), ("▶", "R", 1, 2)):
        tk.Button(pad, text=txt, width=4, relief="flat", bg="#8f7a66", fg="white",
                  bd=0, font=("Segoe UI", px(12)),
                  command=lambda dd=d: move(dd)).grid(row=rr, column=cc, padx=3, pady=2)

    def on_key(e):
        if not win.winfo_exists() or AppWindow._active is not win:
            return
        k = e.keysym.lower()
        mapping = {"left": "L", "a": "L", "right": "R", "d": "R",
                   "up": "U", "w": "U", "down": "D", "s": "D"}
        if k in mapping:
            move(mapping[k])

    win.key_handler = on_key   # 由外壳统一分发，关窗即失效，无泄漏
    restart()
    return win


# ================================================================ 应用：日历
def app_calendar(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "日历", 420, 400)
    now = time.localtime()
    state = {"y": now.tm_year, "m": now.tm_mon}
    head = tk.Frame(win.body, bg=WIN_BG)
    head.pack(fill="x", pady=8)
    title = tk.Label(head, text="", bg=WIN_BG, font=(UI_FONT, px(12), "bold"))
    grid = tk.Frame(win.body, bg=WIN_BG)
    grid.pack(expand=True, padx=10, pady=(0, 10))

    def shift(delta):
        m = state["m"] + delta
        state["y"] += (m - 1) // 12
        state["m"] = (m - 1) % 12 + 1
        render()

    tk.Button(head, text="◀", relief="flat", bg="#e9ecf3", bd=0, width=4,
              font=("Segoe UI", px(11)), command=lambda: shift(-1)).pack(side="left", padx=12)
    title.pack(side="left", expand=True)
    tk.Button(head, text="▶", relief="flat", bg="#e9ecf3", bd=0, width=4,
              font=("Segoe UI", px(11)), command=lambda: shift(1)).pack(side="right", padx=12)

    def render():
        title.config(text=f"{state['y']} 年 {state['m']} 月")
        for w in grid.winfo_children():
            w.destroy()
        for c, name in enumerate(("一", "二", "三", "四", "五", "六", "日")):
            tk.Label(grid, text=name, bg=WIN_BG, fg="#666", width=5,
                     font=(UI_FONT, px(10), "bold")).grid(row=0, column=c, pady=2)
        today = time.localtime()
        for r, week in enumerate(cal_mod.monthcalendar(state["y"], state["m"]), start=1):
            for c, day in enumerate(week):
                is_today = (day == today.tm_mday and state["m"] == today.tm_mon
                            and state["y"] == today.tm_year)
                tk.Label(grid, text=str(day) if day else "", width=5, height=2,
                         bg=ACCENT if is_today else "white",
                         fg="white" if is_today else "#222",
                         font=(UI_FONT, px(10))).grid(row=r, column=c, padx=1, pady=1)

    render()
    return win


# ================================================================ 应用：秒表
def app_stopwatch(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "秒表", 320, 260)
    state = {"running": False, "base": 0.0, "start": 0.0}
    lb = tk.Label(win.body, text="00:00.0", bg=WIN_BG, fg="#222", font=(MONO_FONT, px(34)))
    lb.pack(pady=(30, 16))
    row = tk.Frame(win.body, bg=WIN_BG)
    row.pack()

    def elapsed():
        return state["base"] + (time.monotonic() - state["start"] if state["running"] else 0)

    def fmt(t):
        m, s = divmod(t, 60)
        return f"{int(m):02d}:{s:04.1f}"

    def tick():
        if not win.winfo_exists():
            return
        lb.config(text=fmt(elapsed()))
        win.after(100, tick)

    btn = tk.Button(row, text="开始", relief="flat", bg=ACCENT, fg="white", bd=0,
                    width=8, font=(UI_FONT, px(11)))
    btn.pack(side="left", padx=6)

    def toggle():
        if state["running"]:
            state["base"] = elapsed()
            state["running"] = False
            btn.config(text="继续", bg="#107c10")
        else:
            state["start"] = time.monotonic()
            state["running"] = True
            btn.config(text="暂停", bg="#e81123")

    def reset():
        state.update(running=False, base=0.0, start=0.0)
        btn.config(text="开始", bg=ACCENT)
        lb.config(text="00:00.0")

    btn.config(command=toggle)
    tk.Button(row, text="复位", relief="flat", bg="#e9ecf3", bd=0, width=8,
              font=(UI_FONT, px(11)), command=reset).pack(side="left", padx=6)
    tick()
    return win


# ================================================================ 应用：音乐播放器（模拟）
def app_music(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "音乐播放器", 460, 400)
    tracks = [("晴天漫步", 185), ("夜航星", 214), ("雨后咖啡馆", 176),
              ("星空剪影", 232), ("晨跑节奏", 168)]
    tk.Label(win.body, text="模拟播放器 · 无真实音频", bg=WIN_BG, fg="#999",
             font=(UI_FONT, px(9))).pack(pady=(8, 0))
    lst = tk.Listbox(win.body, font=(UI_FONT, px(11)), relief="flat",
                     activestyle="none", selectbackground=ACCENT, height=len(tracks))
    for name, dur in tracks:
        lst.insert("end", f"♪ {name}  ({dur // 60}:{dur % 60:02d})")
    lst.pack(fill="x", padx=12, pady=8)
    lst.selection_set(0)
    state = {"i": 0, "pos": 0.0, "playing": False}
    info = tk.Label(win.body, text="", bg=WIN_BG, font=(UI_FONT, px(10)))
    info.pack()
    bar = ttk.Progressbar(win.body, maximum=100)
    bar.pack(fill="x", padx=16, pady=6)
    row = tk.Frame(win.body, bg=WIN_BG)
    row.pack(pady=6)
    play_btn = tk.Button(row, text="▶ 播放", relief="flat", bg=ACCENT, fg="white",
                         bd=0, width=8, font=(UI_FONT, px(10)))
    play_btn.pack(side="left", padx=6)

    def fmt(t):
        return f"{int(t) // 60}:{int(t) % 60:02d}"

    def render():
        name, dur = tracks[state["i"]]
        info.config(text=f"{name}  {fmt(state['pos'])} / {fmt(dur)}")
        bar["value"] = state["pos"] / dur * 100

    def toggle():
        state["playing"] = not state["playing"]
        play_btn.config(text="⏸ 暂停" if state["playing"] else "▶ 播放")

    def skip(delta):
        state["i"] = (state["i"] + delta) % len(tracks)
        state["pos"] = 0.0
        lst.selection_clear(0, "end")
        lst.selection_set(state["i"])
        render()

    play_btn.config(command=toggle)
    tk.Button(row, text="⏮", relief="flat", bg="#e9ecf3", bd=0, width=4,
              command=lambda: skip(-1)).pack(side="left", padx=4)
    tk.Button(row, text="⏭", relief="flat", bg="#e9ecf3", bd=0, width=4,
              command=lambda: skip(1)).pack(side="left", padx=4)

    def on_pick(_e):
        sel = lst.curselection()
        if sel and sel[0] != state["i"]:
            state["i"] = sel[0]
            state["pos"] = 0.0
            render()

    lst.bind("<ButtonRelease-1>", on_pick)

    def tick():
        if not win.winfo_exists():
            return
        if state["playing"]:
            state["pos"] += 0.5
            if state["pos"] >= tracks[state["i"]][1]:
                skip(1)
            render()
        win.after(500, tick)

    render()
    tick()
    return win


# ================================================================ 应用：回收站
def app_recycle(shell):
    win = AppWindow(shell.desktop, shell.taskbar, "回收站", 460, 380)
    area = tk.Frame(win.body, bg=WIN_BG)
    area.pack(fill="both", expand=True, padx=12, pady=10)
    foot = tk.Frame(win.body, bg=WIN_BG)
    foot.pack(fill="x", pady=8)

    def render():
        for w in area.winfo_children():
            w.destroy()
        if not shell.removed:
            tk.Label(area, text="🗑", bg=WIN_BG, font=(EMOJI_FONT, px(36))).pack(pady=(30, 6))
            tk.Label(area, text="回收站是空的", bg=WIN_BG, fg="#666",
                     font=(UI_FONT, px(10))).pack()
            return
        for app_id in list(shell.removed):
            meta = STORE_CATALOG[app_id]
            row = tk.Frame(area, bg="white")
            row.pack(fill="x", pady=3)
            tk.Label(row, text=f"{meta['icon']}  {meta['name']}", bg="white",
                     font=(UI_FONT, px(11)), anchor="w").pack(side="left", padx=8, pady=6)
            tk.Button(row, text="还原", relief="flat", bg="#e9ecf3", bd=0, padx=10,
                      font=(UI_FONT, px(9)),
                      command=lambda a=app_id: (shell.restore_app(a), render())).pack(side="right", padx=8)

    def empty():
        if shell.removed and messagebox.askyesno("回收站", "清空后这些应用需重新从商店下载，确定？"):
            shell.removed.clear()
            shell.save_state()
            render()

    tk.Button(foot, text="清空回收站", relief="flat", bg="#e9ecf3", bd=0, padx=12,
              font=(UI_FONT, px(9)), command=empty).pack(side="right", padx=14)
    render()
    return win


# ================================================================ 系统品牌
OS_NAME = "星云 OS"
OS_NAME_EN = "Nebula OS"
OS_VERSION = "1.0.0"
LOGO_TOP = "#a9d8ff"
LOGO_BOTTOM = "#2f6be0"


def draw_logo(cv, size=px(96)):
    """在画布上绘制系统徽标：蓝紫渐变底 + 白色四格窗"""
    cv.delete("all")
    for y in range(0, size, 2):
        cv.create_line(0, y, size, y, width=2,
                       fill=_mix_color(LOGO_TOP, LOGO_BOTTOM, y / size))
    g = size * 0.10
    p = (size - 3 * g) / 2
    for r in range(2):
        for c in range(2):
            x0 = g + c * (p + g)
            y0 = g + r * (p + g)
            cv.create_rectangle(x0, y0, x0 + p, y0 + p, fill="white", outline="")


# ================================================================ 应用：浏览器（模拟）
OFFICIAL_HOST = "www.nebula.os"


def app_browser(desktop, taskbar, shell=None):
    """官网专用浏览器：只允许访问星云 OS 虚拟官网，其余地址一律拦截"""
    win = AppWindow(desktop, taskbar, "浏览器", 620, 460)
    tk.Label(win.body, text=f"🔒 官网专用浏览器 · 仅可访问 {OFFICIAL_HOST}（虚拟官网，不连接真实网络）",
             bg="#e9ecf3", fg="#888", font=(UI_FONT, px(8))).pack(fill="x")
    bar = tk.Frame(win.body, bg="#e9ecf3")
    bar.pack(fill="x")
    addr = tk.Entry(bar, font=(MONO_FONT, px(10)), relief="flat", bg="white")
    addr.pack(side="left", fill="x", expand=True, padx=8, pady=6, ipady=3)
    view = tk.Text(win.body, font=(UI_FONT, px(10)), relief="flat",
                   bg="white", padx=16, pady=12, state="disabled", wrap="word",
                   spacing1=2, spacing3=2)
    view.pack(fill="both", expand=True)
    view.tag_config("h1", font=(UI_FONT, px(16), "bold"), foreground="#7b2ff7",
                    spacing1=6, spacing3=8)
    view.tag_config("h2", font=(UI_FONT, px(12), "bold"), foreground="#0f6cbd",
                    spacing1=8, spacing3=4)
    view.tag_config("body", font=(UI_FONT, px(10)), foreground="#333")
    view.tag_config("muted", font=(UI_FONT, px(8)), foreground="#999")
    view.tag_config("warn", font=(UI_FONT, px(12), "bold"), foreground="#e81123",
                    spacing1=6, spacing3=6)
    view.tag_config("ver", font=(UI_FONT, px(11), "bold"), foreground="#7b2ff7",
                    spacing1=8)

    def normalize(raw):
        """返回官网页面 key；非官网地址返回 None"""
        u = raw.strip().lower()
        for prefix in ("https://", "http://", "nebula://"):
            if u.startswith(prefix):
                u = u[len(prefix):]
        u = u.rstrip("/")
        if u in ("", OFFICIAL_HOST, "nebula.os"):
            return "home"
        if not u.startswith(OFFICIAL_HOST + "/"):
            return None
        path = u[len(OFFICIAL_HOST) + 1:]
        return {"home": "home", "intro": "intro", "about": "intro",
                "history": "history", "versions": "history",
                "download": "download"}.get(path, "404")

    def put(text, tag="body"):
        view.insert("end", text + "\n", tag)

    def render(page, raw=""):
        view.config(state="normal")
        view.delete("1.0", "end")
        if page is None:
            put("🚫 访问受限", "warn")
            put(f"无法访问：{raw}", "body")
            put(f"本浏览器为官网专用，只允许访问星云 OS 虚拟官网：{OFFICIAL_HOST}", "body")
            put("试试点击下方导航：首页 / 系统介绍 / 历史版本 / 下载", "muted")
        elif page == "404":
            put("⚠ 404 · 官网内没有这个页面", "warn")
            put(f"地址：{raw}", "body")
            put("可用页面：/intro  /history  /download", "muted")
        elif page == "home":
            put(f"🪐 {OS_NAME} 官方网站", "h1")
            put(f"{OS_NAME_EN} · 当前版本 {OS_VERSION} · 虚拟官网演示", "muted")
            put("欢迎来到星云 OS 的官方网站！", "h2")
            put(f"{OS_NAME} 是一个用 Python 标准库 tkinter 打造的轻量可视化桌面系统：", "body")
            put("单文件、零依赖，电脑与手机（Pydroid 3）都能运行。", "body")
            put("本站导航", "h2")
            put(f"  • {OFFICIAL_HOST}/intro     系统介绍", "body")
            put(f"  • {OFFICIAL_HOST}/history   历史版本", "body")
            put(f"  • {OFFICIAL_HOST}/download  获取系统", "body")
            put("亮点速览", "h2")
            put("  ✦ 图片壁纸 + 明暗/模糊调节    ✦ 导航栏搜索应用", "body")
            put("  ✦ 窗口胶囊与渐变标题栏    ✦ 通知中心与迷你日历", "body")
            put("  ✦ 应用商店 18 款应用    ✦ 回收站卸载与还原", "body")
            put("  ✦ 开始菜单应用简介      ✦ 本地存档开机恢复", "body")
            put("本站为系统内置的虚拟官网，所有内容均为演示。", "muted")
        elif page == "intro":
            put("📖 系统介绍", "h1")
            put(f"{OS_NAME}（{OS_NAME_EN}）是一个用 Python 标准库 tkinter 手工打造的轻量可视化桌面系统："
                "单文件、零第三方依赖，既能跑在 Windows / macOS / Linux 电脑上，"
                "也能在手机（Pydroid 3）上横屏运行。", "body")
            put("它复刻了桌面系统的核心体验——渐变壁纸、轻触即开的图标、可拖动缩放的窗口、"
                "带简介的开始菜单、任务栏与实时时钟；内置应用商店可一键“下载安装”应用，"
                "把图标拖进回收站即可卸载，安装状态与壁纸都会自动存档，下次开机原样恢复。", "body")
            put("运行方式", "h2")
            put("安装 Python 3 后执行：python 仿Windows桌面系统.py", "body")
            put("手机上使用 Pydroid 3 打开该文件运行，横屏体验最佳。", "body")
        elif page == "history":
            put("📜 历史版本", "h1")
            for ver, date, changes in VERSION_HISTORY:
                mark = "（当前版本）" if ver == OS_VERSION else ""
                put(f"{ver} · {date} {mark}", "ver")
                for ch in changes:
                    put("    • " + ch, "body")
        elif page == "download":
            put("⬇ 获取星云 OS", "h1")
            put("你正在运行的就是星云 OS 本体 :)", "h2")
            put("星云 OS 是单文件系统：你手里的那份 .py 源码就是完整的系统，"
                "无需额外下载任何东西。把它拷贝到任何装有 Python 3 的设备上即可运行。", "body")
            put("这是虚拟官网的演示页面，不提供真实下载。", "muted")
        view.config(state="disabled")
        view.see("1.0")

    def go(_e=None):
        raw = addr.get().strip() or OFFICIAL_HOST
        render(normalize(raw), raw)

    def nav(path, label):
        url = OFFICIAL_HOST + ("/" + path if path else "")
        addr.delete(0, "end")
        addr.insert(0, url)
        go()

    tk.Button(bar, text="前往", relief="flat", bg=ACCENT, fg="white", bd=0,
              padx=12, font=(UI_FONT, px(9)), command=go).pack(side="left", padx=(0, 8))
    for label, path in (("首页", ""), ("系统介绍", "intro"), ("历史版本", "history"), ("下载", "download")):
        tk.Button(bar, text=label, relief="flat", bg="#e9ecf3", bd=0, padx=6,
                  font=(UI_FONT, px(9)),
                  command=lambda p=path: nav(p, label)).pack(side="left")
    addr.bind("<Return>", go)
    addr.insert(0, OFFICIAL_HOST)
    go()
    return win


# ================================================================ 应用：天气（演示）
def app_weather(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "天气", 420, 420)
    tk.Label(win.body, text="⚠ 演示数据，非真实天气", bg=WIN_BG, fg="#c07000",
             font=(UI_FONT, px(9))).pack(pady=(8, 0))
    top = tk.Frame(win.body, bg=WIN_BG)
    top.pack(pady=6)
    city_var = tk.StringVar(value="北京")
    cities = ["北京", "上海", "广州", "深圳", "成都", "杭州", "乌兰察布"]
    om = tk.OptionMenu(top, city_var, *cities, command=lambda _: render())
    om.config(relief="flat", bg="#e9ecf3", font=(UI_FONT, px(10)), width=8)
    om.pack()
    big = tk.Label(win.body, text="", bg=WIN_BG, font=(EMOJI_FONT, px(40)))
    big.pack()
    temp = tk.Label(win.body, text="", bg=WIN_BG, font=(UI_FONT, px(22), "bold"))
    temp.pack()
    detail = tk.Label(win.body, text="", bg=WIN_BG, fg="#666", font=(UI_FONT, px(10)))
    detail.pack(pady=4)
    forecast = tk.Frame(win.body, bg=WIN_BG)
    forecast.pack(pady=10)

    def render():
        # 用 城市+日期 做种子：同一天数据稳定，且明确是演示
        seed = city_var.get() + time.strftime("%Y-%m-%d")
        rng = random.Random(seed)
        conds = [("☀", "晴"), ("⛅", "多云"), ("🌧", "小雨"), ("🌩", "雷阵雨"), ("❄", "小雪")]
        icon, cond = rng.choice(conds)
        t = rng.randint(-8, 33)
        big.config(text=icon)
        temp.config(text=f"{t}°C  {cond}")
        detail.config(text=f"{city_var.get()} · 湿度 {rng.randint(20, 90)}% · 风力 {rng.randint(1, 6)} 级")
        for w in forecast.winfo_children():
            w.destroy()
        for i, day in enumerate(("明天", "后天", "大后天")):
            ic, cd = rng.choice(conds)
            lo, hi = sorted((rng.randint(-10, 20), rng.randint(10, 35)))
            cell = tk.Frame(forecast, bg="white")
            cell.pack(side="left", padx=6)
            tk.Label(cell, text=day, bg="white", font=(UI_FONT, px(9))).pack(padx=10, pady=(6, 0))
            tk.Label(cell, text=ic, bg="white", font=(EMOJI_FONT, px(20))).pack()
            tk.Label(cell, text=f"{lo}~{hi}°C", bg="white", fg="#666",
                     font=(UI_FONT, px(9))).pack(pady=(0, 6))

    render()
    return win


# ================================================================ 应用：单位换算
def app_unitconv(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "单位换算", 420, 320)
    units = {
        "长度": {"米": 1, "千米": 1000, "厘米": 0.01, "英里": 1609.344, "英尺": 0.3048},
        "重量": {"千克": 1, "克": 0.001, "吨": 1000, "磅": 0.45359237, "盎司": 0.0283495},
        "温度": {"摄氏度": None, "华氏度": None, "开尔文": None},
    }
    cat = tk.StringVar(value="长度")
    row1 = tk.Frame(win.body, bg=WIN_BG)
    row1.pack(pady=(18, 8))
    tk.Label(row1, text="类别", bg=WIN_BG, font=(UI_FONT, px(10))).pack(side="left", padx=6)
    om = tk.OptionMenu(row1, cat, *units, command=lambda _: refresh())
    om.config(relief="flat", bg="#e9ecf3", width=6)
    om.pack(side="left")
    row2 = tk.Frame(win.body, bg=WIN_BG)
    row2.pack(pady=8)
    val = tk.Entry(row2, width=10, font=(MONO_FONT, px(12)), relief="solid", bd=1)
    val.pack(side="left", padx=6, ipady=3)
    val.insert(0, "1")
    u1 = tk.StringVar()
    u2 = tk.StringVar()
    m1 = tk.OptionMenu(row2, u1, "")
    m2 = tk.OptionMenu(row2, u2, "")
    for mm in (m1, m2):
        mm.config(relief="flat", bg="#e9ecf3", width=6)
    m1.pack(side="left", padx=4)
    tk.Label(row2, text="→", bg=WIN_BG, font=("Segoe UI", px(12))).pack(side="left")
    m2.pack(side="left", padx=4)
    result = tk.Label(win.body, text="", bg=WIN_BG, fg=ACCENT,
                      font=(UI_FONT, px(14), "bold"))
    result.pack(pady=10)

    def refresh():
        names = list(units[cat.get()])
        u1.set(names[0])
        u2.set(names[1])
        for mm in (m1, m2):
            menu = mm.children["menu"]
            menu.delete(0, "end")
            for n in names:
                menu.add_command(label=n, command=lambda v=n, sv=(u1 if mm is m1 else u2): sv.set(v))
        result.config(text="")

    def convert():
        try:
            x = float(val.get())
        except ValueError:
            result.config(text="请输入数字")
            return
        a, b = u1.get(), u2.get()
        if cat.get() == "温度":
            c = {"摄氏度": lambda v: v, "华氏度": lambda v: (v - 32) * 5 / 9,
                 "开尔文": lambda v: v - 273.15}[a](x)
            y = {"摄氏度": lambda v: v, "华氏度": lambda v: v * 9 / 5 + 32,
                 "开尔文": lambda v: v + 273.15}[b](c)
        else:
            y = x * units[cat.get()][a] / units[cat.get()][b]
        result.config(text=f"{x:g} {a} = {y:.6g} {b}")

    tk.Button(win.body, text="换算", relief="flat", bg=ACCENT, fg="white", bd=0,
              padx=20, pady=4, font=(UI_FONT, px(10)), command=convert).pack()
    refresh()
    return win


# ================================================================ 应用：BMI 计算器
def app_bmi(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "BMI 计算器", 360, 340)
    form = tk.Frame(win.body, bg=WIN_BG)
    form.pack(pady=(20, 8))
    entries = {}
    for i, (label, unit) in enumerate((("身高", "cm"), ("体重", "kg"))):
        tk.Label(form, text=f"{label}({unit})", bg=WIN_BG,
                 font=(UI_FONT, px(10))).grid(row=i, column=0, padx=8, pady=6, sticky="e")
        e = tk.Entry(form, width=10, font=(MONO_FONT, px(12)), relief="solid", bd=1)
        e.grid(row=i, column=1, ipady=3)
        entries[label] = e
    result = tk.Label(win.body, text="", bg=WIN_BG, font=(UI_FONT, px(16), "bold"))
    result.pack(pady=8)
    tip = tk.Label(win.body, text="中国标准：18.5 以下偏瘦 / 18.5~24 正常 / 24~28 超重 / 28 以上肥胖",
                   bg=WIN_BG, fg="#888", font=(UI_FONT, px(8)), wraplength=320)
    tip.pack(pady=4)

    def calc():
        try:
            h = float(entries["身高"].get()) / 100
            w = float(entries["体重"].get())
            if h <= 0 or w <= 0:
                raise ValueError
        except ValueError:
            result.config(text="请输入有效数字", fg="#e81123")
            return
        bmi = w / h / h
        cat = "偏瘦" if bmi < 18.5 else "正常" if bmi < 24 else "超重" if bmi < 28 else "肥胖"
        color = {"偏瘦": "#0f6cbd", "正常": "#107c10", "超重": "#c07000", "肥胖": "#e81123"}[cat]
        result.config(text=f"BMI {bmi:.1f} · {cat}", fg=color)

    tk.Button(win.body, text="计算", relief="flat", bg=ACCENT, fg="white", bd=0,
              padx=20, pady=4, font=(UI_FONT, px(10)), command=calc).pack()
    return win


# ================================================================ 应用：倒计时
def app_timer(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "倒计时", 340, 300)
    row = tk.Frame(win.body, bg=WIN_BG)
    row.pack(pady=(18, 4))
    mins = tk.Entry(row, width=4, font=(MONO_FONT, px(13)), relief="solid", bd=1, justify="center")
    mins.pack(side="left", ipady=2)
    mins.insert(0, "5")
    tk.Label(row, text="分", bg=WIN_BG).pack(side="left", padx=(2, 8))
    secs = tk.Entry(row, width=4, font=(MONO_FONT, px(13)), relief="solid", bd=1, justify="center")
    secs.pack(side="left", ipady=2)
    secs.insert(0, "0")
    tk.Label(row, text="秒", bg=WIN_BG).pack(side="left", padx=2)
    lb = tk.Label(win.body, text="05:00", bg=WIN_BG, font=(MONO_FONT, px(36)))
    lb.pack(pady=10)
    state = {"running": False, "end": 0.0, "left": 300.0}
    btn = tk.Button(win.body, text="开始", relief="flat", bg=ACCENT, fg="white",
                    bd=0, width=8, font=(UI_FONT, px(11)))
    btn.pack(side="left", padx=(60, 6), pady=6)

    def fmt(t):
        t = max(0, t)
        return f"{int(t) // 60:02d}:{int(t) % 60:02d}"

    def toggle():
        if state["running"]:
            state["left"] = state["end"] - time.monotonic()
            state["running"] = False
            btn.config(text="继续", bg="#107c10")
        else:
            if state["left"] <= 0:
                try:
                    state["left"] = int(mins.get() or 0) * 60 + int(secs.get() or 0)
                except ValueError:
                    state["left"] = 0
                if state["left"] <= 0:
                    return
            state["end"] = time.monotonic() + state["left"]
            state["running"] = True
            btn.config(text="暂停", bg="#e81123")

    def reset():
        state.update(running=False, left=0.0)
        btn.config(text="开始", bg=ACCENT)
        try:
            t = int(mins.get() or 0) * 60 + int(secs.get() or 0)
        except ValueError:
            t = 0
        state["left"] = float(t)
        lb.config(text=fmt(t))

    btn.config(command=toggle)
    tk.Button(win.body, text="复位", relief="flat", bg="#e9ecf3", bd=0, width=8,
              font=(UI_FONT, px(11)), command=reset).pack(side="left", padx=6)

    def tick():
        if not win.winfo_exists():
            return
        if state["running"]:
            left = state["end"] - time.monotonic()
            lb.config(text=fmt(left))
            if left <= 0:
                state.update(running=False, left=0.0)
                btn.config(text="开始", bg=ACCENT)
                messagebox.showinfo("倒计时", "时间到！")
        win.after(200, tick)

    tick()
    return win


# ================================================================ 应用：决定转盘
def app_wheel(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "决定转盘", 400, 400)
    tk.Label(win.body, text="每行一个选项，让转盘替你决定：", bg=WIN_BG, fg="#666",
             font=(UI_FONT, px(9))).pack(pady=(10, 2))
    txt = tk.Text(win.body, height=6, font=(UI_FONT, px(10)),
                  relief="solid", bd=1, padx=6, pady=4)
    txt.pack(fill="x", padx=16)
    txt.insert("1.0", "火锅\n烧烤\n寿司\n面条\n汉堡\n沙拉")
    result = tk.Label(win.body, text="？", bg=WIN_BG, fg=ACCENT,
                      font=(UI_FONT, px(22), "bold"))
    result.pack(pady=10)
    btn = tk.Button(win.body, text="🎯 开始抽取", relief="flat", bg=ACCENT, fg="white",
                    bd=0, padx=18, pady=5, font=(UI_FONT, px(11)))
    btn.pack()

    def spin():
        opts = [s.strip() for s in txt.get("1.0", "end").splitlines() if s.strip()]
        if not opts:
            return
        btn.config(state="disabled")
        steps = {"n": 0, "delay": 50}

        def roll():
            if not win.winfo_exists():
                return
            result.config(text=random.choice(opts), fg="#888")
            steps["n"] += 1
            steps["delay"] = int(steps["delay"] * 1.18)
            if steps["delay"] < 420:
                win.after(steps["delay"], roll)
            else:
                result.config(text="👉 " + random.choice(opts), fg=ACCENT)
                btn.config(state="normal")

        roll()

    btn.config(command=spin)
    return win


# ================================================================ 应用：打字练习
def app_typing(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "打字练习", 560, 320)
    sentences = [
        "星云 OS 是一个用 Python 写成的桌面模拟系统",
        "轻触图标打开应用，按住图标可以拖动",
        "the quick brown fox jumps over the lazy dog",
        "practice makes perfect, keep typing every day",
        "把商店应用拖到回收站图标上即可卸载",
    ]
    target = tk.Label(win.body, text="", bg=WIN_BG, fg="#222", wraplength=520,
                      font=(UI_FONT, px(13)))
    target.pack(pady=(18, 8), padx=16)
    ent = tk.Entry(win.body, font=(UI_FONT, px(12)), relief="solid", bd=1)
    ent.pack(fill="x", padx=16, ipady=5)
    info = tk.Label(win.body, text="点“开始”后输入上方文字，回车提交", bg=WIN_BG,
                    fg="#666", font=(UI_FONT, px(9)))
    info.pack(pady=8)
    state = {"t0": None, "s": ""}

    def new_round():
        state["s"] = random.choice(sentences)
        state["t0"] = None
        target.config(text=state["s"])
        ent.delete(0, "end")
        ent.focus_set()
        info.config(text="开始输入即计时，回车提交")

    def on_type(_e):
        if state["t0"] is None and ent.get():
            state["t0"] = time.monotonic()

    def submit(_e):
        if state["t0"] is None:
            return
        elapsed = max(0.1, time.monotonic() - state["t0"])
        typed = ent.get()
        correct = sum(1 for a, b in zip(typed, state["s"]) if a == b)
        acc = correct / max(1, len(state["s"])) * 100
        speed = len(typed) / elapsed * 60
        info.config(text=f"速度 {speed:.0f} 字符/分 · 正确率 {acc:.0f}% · 用时 {elapsed:.1f} 秒")
        state["t0"] = None

    ent.bind("<KeyRelease>", on_type)
    ent.bind("<Return>", submit)
    tk.Button(win.body, text="换一句", relief="flat", bg=ACCENT, fg="white", bd=0,
              padx=16, pady=4, font=(UI_FONT, px(10)), command=new_round).pack()
    new_round()
    return win


# ================================================================ 应用：记忆翻牌
def app_memory(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "记忆翻牌", 360, 440)
    head = tk.Frame(win.body, bg=WIN_BG)
    head.pack(fill="x", pady=6)
    moves_lb = tk.Label(head, text="步数: 0", bg=WIN_BG, font=(UI_FONT, px(10)))
    moves_lb.pack(side="left", padx=14)
    grid = tk.Frame(win.body, bg=WIN_BG)
    grid.pack(expand=True)
    state = {}

    def reset():
        icons = ["🍎", "🚗", "🐱", "🌟", "🎈", "🍩", "🎧", "🌈"] * 2
        random.shuffle(icons)
        state.update(cards=icons, open=[], matched=set(), moves=0, lock=False, btns={})
        moves_lb.config(text="步数: 0")
        for w in grid.winfo_children():
            w.destroy()
        for i in range(16):
            b = tk.Button(grid, text="?", width=4, height=2, relief="flat",
                          bg=ACCENT, fg="white", font=(EMOJI_FONT, px(14)),
                          command=lambda k=i: flip(k))
            b.grid(row=i // 4, column=i % 4, padx=3, pady=3)
            state["btns"][i] = b

    tk.Button(head, text="重新开始", relief="flat", bg="#e9ecf3", bd=0, padx=10,
              font=(UI_FONT, px(9)), command=reset).pack(side="right", padx=12)

    def flip(i):
        if state["lock"] or i in state["matched"] or i in state["open"]:
            return
        state["btns"][i].config(text=state["cards"][i], bg="white")
        state["open"].append(i)
        if len(state["open"]) == 2:
            state["moves"] += 1
            moves_lb.config(text=f"步数: {state['moves']}")
            a, b = state["open"]
            if state["cards"][a] == state["cards"][b]:
                state["matched"].update((a, b))
                state["open"] = []
                if len(state["matched"]) == 16:
                    messagebox.showinfo("记忆翻牌", f"全部配对成功！共用 {state['moves']} 步。")
            else:
                state["lock"] = True

                def hide():
                    if not win.winfo_exists():
                        return
                    for k in (a, b):
                        if k not in state["matched"]:
                            state["btns"][k].config(text="?", bg=ACCENT)
                    state["open"] = []
                    state["lock"] = False

                win.after(650, hide)

    reset()
    return win


# ================================================================ 应用：贪吃蛇
def app_snake(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "贪吃蛇", 360, 480)
    N, CELL = 18, 16
    head = tk.Frame(win.body, bg=WIN_BG)
    head.pack(fill="x", pady=4)
    score_lb = tk.Label(head, text="得分: 0", bg=WIN_BG, font=(UI_FONT, px(10)))
    score_lb.pack(side="left", padx=14)
    cv = tk.Canvas(win.body, width=N * CELL, height=N * CELL,
                   bg="#101418", highlightthickness=0)
    cv.pack(pady=4)
    state = {}

    def reset():
        state.update(snake=[(5, 9), (4, 9), (3, 9)], dir=(1, 0), alive=True, score=0)
        place_food()
        score_lb.config(text="得分: 0")

    def place_food():
        empty = [(x, y) for x in range(N) for y in range(N) if (x, y) not in state["snake"]]
        state["food"] = random.choice(empty) if empty else None

    def turn(dx, dy):
        if state["alive"] and (dx, dy) != (-state["dir"][0], -state["dir"][1]):
            state["dir"] = (dx, dy)

    pad = tk.Frame(win.body, bg=WIN_BG)
    pad.pack(pady=4)
    for txt, d, r, c in (("▲", (0, -1), 0, 1), ("◀", (-1, 0), 1, 0),
                         ("▼", (0, 1), 1, 1), ("▶", (1, 0), 1, 2)):
        tk.Button(pad, text=txt, width=4, relief="flat", bg="#39415a", fg="white",
                  bd=0, font=("Segoe UI", px(11)),
                  command=lambda dd=d: turn(*dd)).grid(row=r, column=c, padx=3, pady=2)
    tk.Button(head, text="重新开始", relief="flat", bg="#e9ecf3", bd=0, padx=10,
              font=(UI_FONT, px(9)), command=reset).pack(side="right", padx=12)

    def tick():
        if not win.winfo_exists():
            return
        if state["alive"]:
            dx, dy = state["dir"]
            hx, hy = state["snake"][0]
            nx, ny = hx + dx, hy + dy
            if not (0 <= nx < N and 0 <= ny < N) or (nx, ny) in state["snake"]:
                state["alive"] = False
                cv.create_text(N * CELL / 2, N * CELL / 2, text="游戏结束\n点“重新开始”",
                               fill="white", font=(UI_FONT, px(14)), justify="center")
            else:
                state["snake"].insert(0, (nx, ny))
                if (nx, ny) == state["food"]:
                    state["score"] += 1
                    score_lb.config(text=f"得分: {state['score']}")
                    place_food()
                else:
                    state["snake"].pop()
                cv.delete("all")
                if state["food"]:
                    fx, fy = state["food"]
                    cv.create_oval(fx * CELL + 3, fy * CELL + 3,
                                   (fx + 1) * CELL - 3, (fy + 1) * CELL - 3,
                                   fill="#e81123", outline="")
                for i, (x, y) in enumerate(state["snake"]):
                    cv.create_rectangle(x * CELL + 1, y * CELL + 1,
                                        (x + 1) * CELL - 1, (y + 1) * CELL - 1,
                                        fill="#4cc2ff" if i == 0 else "#38ef7d", outline="")
        win.after(160, tick)

    def on_key(e):
        if not win.winfo_exists() or AppWindow._active is not win:
            return
        m = {"left": (-1, 0), "a": (-1, 0), "right": (1, 0), "d": (1, 0),
             "up": (0, -1), "w": (0, -1), "down": (0, 1), "s": (0, 1)}
        k = e.keysym.lower()
        if k in m:
            turn(*m[k])

    win.key_handler = on_key   # 由外壳统一分发，关窗即失效，无泄漏
    reset()
    tick()
    return win


# ================================================================ 应用：五子棋
def app_gomoku(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "五子棋", 400, 480)
    N, CELL, PAD = 11, 30, 20
    head = tk.Frame(win.body, bg=WIN_BG)
    head.pack(fill="x", pady=6)
    status = tk.Label(head, text="黑棋落子", bg=WIN_BG, font=(UI_FONT, px(10), "bold"))
    status.pack(side="left", padx=14)
    size = PAD * 2 + (N - 1) * CELL
    cv = tk.Canvas(win.body, width=size, height=size, bg="#e8c07a", highlightthickness=0)
    cv.pack(pady=4)
    state = {}

    def reset():
        state.update(board=[[0] * N for _ in range(N)], turn=1, over=False)
        status.config(text="黑棋落子")
        cv.delete("all")
        for i in range(N):
            cv.create_line(PAD, PAD + i * CELL, size - PAD, PAD + i * CELL, fill="#8a6a3a")
            cv.create_line(PAD + i * CELL, PAD, PAD + i * CELL, size - PAD, fill="#8a6a3a")

    tk.Button(head, text="重新开始", relief="flat", bg="#e9ecf3", bd=0, padx=10,
              font=(UI_FONT, px(9)), command=reset).pack(side="right", padx=12)

    def check(r, c, who):
        for dr, dc in ((1, 0), (0, 1), (1, 1), (1, -1)):
            n = 1
            for sgn in (1, -1):
                rr, cc = r + dr * sgn, c + dc * sgn
                while 0 <= rr < N and 0 <= cc < N and state["board"][rr][cc] == who:
                    n += 1
                    rr += dr * sgn
                    cc += dc * sgn
            if n >= 5:
                return True
        return False

    def click(e):
        if state["over"]:
            return
        c = round((e.x - PAD) / CELL)
        r = round((e.y - PAD) / CELL)
        if not (0 <= r < N and 0 <= c < N) or state["board"][r][c]:
            return
        who = state["turn"]
        state["board"][r][c] = who
        x, y = PAD + c * CELL, PAD + r * CELL
        cv.create_oval(x - 12, y - 12, x + 12, y + 12,
                       fill="#111" if who == 1 else "white",
                       outline="#555" if who == 2 else "#111")
        if check(r, c, who):
            state["over"] = True
            status.config(text=("黑棋" if who == 1 else "白棋") + "获胜！")
        else:
            state["turn"] = 3 - who
            status.config(text="白棋落子" if who == 1 else "黑棋落子")

    cv.bind("<Button-1>", click)
    reset()
    return win


# ================================================================ 应用：密码生成器
def app_pwdgen(desktop, taskbar, shell=None):
    import string
    win = AppWindow(desktop, taskbar, "密码生成器", 420, 320)
    row = tk.Frame(win.body, bg=WIN_BG)
    row.pack(pady=(18, 6))
    tk.Label(row, text="长度", bg=WIN_BG, font=(UI_FONT, px(10))).pack(side="left")
    length = tk.IntVar(value=12)
    tk.Scale(row, from_=6, to=32, orient="horizontal", variable=length,
             bg=WIN_BG, highlightthickness=0, length=180).pack(side="left", padx=6)
    opts = tk.Frame(win.body, bg=WIN_BG)
    opts.pack()
    vars_ = {}
    for key, label, default in (("upper", "大写字母", True), ("digits", "数字", True),
                                ("symbols", "符号", True)):
        v = tk.BooleanVar(value=default)
        vars_[key] = v
        tk.Checkbutton(opts, text=label, variable=v, bg=WIN_BG,
                       font=(UI_FONT, px(10))).pack(side="left", padx=8)
    out = tk.Entry(win.body, font=(MONO_FONT, px(13)), relief="solid", bd=1, justify="center")
    out.pack(fill="x", padx=20, pady=12, ipady=5)
    btns = tk.Frame(win.body, bg=WIN_BG)
    btns.pack()

    def generate():
        pool = string.ascii_lowercase
        must = [random.choice(string.ascii_lowercase)]
        if vars_["upper"].get():
            pool += string.ascii_uppercase
            must.append(random.choice(string.ascii_uppercase))
        if vars_["digits"].get():
            pool += string.digits
            must.append(random.choice(string.digits))
        if vars_["symbols"].get():
            pool += "!@#$%^&*-_=+"
            must.append(random.choice("!@#$%^&*-_=+"))
        n = length.get()
        chars = must + [random.choice(pool) for _ in range(max(0, n - len(must)))]
        random.shuffle(chars)
        out.delete(0, "end")
        out.insert(0, "".join(chars[:n]))

    def copy():
        win.clipboard_clear()
        win.clipboard_append(out.get())

    tk.Button(btns, text="生成", relief="flat", bg=ACCENT, fg="white", bd=0,
              padx=16, pady=4, font=(UI_FONT, px(10)), command=generate).pack(side="left", padx=6)
    tk.Button(btns, text="复制", relief="flat", bg="#e9ecf3", bd=0, padx=16, pady=4,
              font=(UI_FONT, px(10)), command=copy).pack(side="left", padx=6)
    generate()
    return win


# ================================================================ 应用：便签
def app_sticky(desktop, taskbar, shell=None):
    win = AppWindow(desktop, taskbar, "便签", 360, 360)
    bar = tk.Frame(win.body, bg="#e9ecf3")
    bar.pack(fill="x")
    note = tk.Text(win.body, font=(UI_FONT, px(12)), relief="flat",
                   bg="#fff9b1", padx=10, pady=8, wrap="word")
    note.pack(fill="both", expand=True)
    for c in ("#fff9b1", "#ffd6e0", "#d6ecff", "#dcf5d0"):
        tk.Button(bar, bg=c, width=3, relief="flat", bd=1,
                  command=lambda cc=c: note.config(bg=cc)).pack(side="left", padx=3, pady=4)
    tk.Label(bar, text="换个颜色 →", bg="#e9ecf3", fg="#888",
             font=(UI_FONT, px(8))).pack(side="left", padx=4)
    note.insert("1.0", "在这里记点事情…")
    return win


# ================================================================ 应用商店目录
STORE_CATALOG = {
    "terminal":  {"icon": "🖥", "name": "终端", "desc": "模拟命令行：dir / cd / echo / open",
                  "factory": app_terminal},
    "todo":      {"icon": "✅", "name": "待办清单", "desc": "记录并勾选每日任务",
                  "factory": app_todo},
    "game2048":  {"icon": "🔢", "name": "2048", "desc": "经典数字合成游戏，支持触屏方向键",
                  "factory": app_2048},
    "calendar":  {"icon": "📅", "name": "日历", "desc": "月历视图，高亮今天",
                  "factory": app_calendar},
    "stopwatch": {"icon": "⏱", "name": "秒表", "desc": "开始 / 暂停 / 复位",
                  "factory": app_stopwatch},
    "music":     {"icon": "🎵", "name": "音乐播放器", "desc": "模拟播放界面与进度条",
                  "factory": app_music},
    "browser":   {"icon": "🌐", "name": "浏览器", "desc": "官网专用，仅可访问星云 OS 官网",
                  "factory": app_browser},
    "weather":   {"icon": "⛅", "name": "天气", "desc": "演示天气数据（非真实）",
                  "factory": app_weather},
    "unitconv":  {"icon": "📐", "name": "单位换算", "desc": "长度 / 重量 / 温度换算",
                  "factory": app_unitconv},
    "bmi":       {"icon": "⚖", "name": "BMI 计算器", "desc": "身体质量指数与体型判断",
                  "factory": app_bmi},
    "timer":     {"icon": "⏳", "name": "倒计时", "desc": "自定义分秒倒计时提醒",
                  "factory": app_timer},
    "wheel":     {"icon": "🎯", "name": "决定转盘", "desc": "选择困难？随机帮你定",
                  "factory": app_wheel},
    "typing":    {"icon": "⌨", "name": "打字练习", "desc": "测打字速度与正确率",
                  "factory": app_typing},
    "memory":    {"icon": "🃏", "name": "记忆翻牌", "desc": "翻开卡片找出所有配对",
                  "factory": app_memory},
    "snake":     {"icon": "🐍", "name": "贪吃蛇", "desc": "经典贪吃蛇，触屏方向键",
                  "factory": app_snake},
    "gomoku":    {"icon": "⚫", "name": "五子棋", "desc": "双人对弈，五连获胜",
                  "factory": app_gomoku},
    "pwdgen":    {"icon": "🔐", "name": "密码生成器", "desc": "随机强密码，一键复制",
                  "factory": app_pwdgen},
    "sticky":    {"icon": "🗒", "name": "便签", "desc": "四色便签随手记",
                  "factory": app_sticky},
}


# ================================================================ 应用：应用商店
def app_store(shell):
    win = AppWindow(shell.desktop, shell.taskbar, "应用商店", 560, 480)
    tk.Label(win.body, text="🛍 应用商店", bg=WIN_BG,
             font=(UI_FONT, px(14), "bold")).pack(anchor="w", padx=16, pady=(12, 2))
    tk.Label(win.body, text="点击“安装”模拟下载，完成后图标出现在桌面；拖到回收站可卸载。",
             bg=WIN_BG, fg="#888", font=(UI_FONT, px(9))).pack(anchor="w", padx=16)
    # 可滚动列表（应用较多，支持滚轮 / 拖动滚动条）
    wrap = tk.Frame(win.body, bg=WIN_BG)
    wrap.pack(fill="both", expand=True, padx=12, pady=8)
    cv = tk.Canvas(wrap, bg=WIN_BG, highlightthickness=0)
    sb = tk.Scrollbar(wrap, orient="vertical", command=cv.yview, width=16)
    cv.configure(yscrollcommand=sb.set)
    sb.pack(side="right", fill="y")
    cv.pack(side="left", fill="both", expand=True)
    area = tk.Frame(cv, bg=WIN_BG)
    area_id = cv.create_window((0, 0), window=area, anchor="nw")
    area.bind("<Configure>", lambda e: cv.configure(scrollregion=cv.bbox("all")))
    cv.bind("<Configure>", lambda e: cv.itemconfig(area_id, width=e.width))

    def wheel(e, direction):
        if cv.winfo_exists():
            cv.yview_scroll(direction * 3, "units")

    win.wheel_handler = wheel   # 由外壳按指针位置分发，多窗口互不干扰

    def make_row(app_id):
        meta = STORE_CATALOG[app_id]
        row = tk.Frame(area, bg="white")
        row.pack(fill="x", pady=3)
        left = tk.Frame(row, bg="white")
        left.pack(side="left", fill="x", expand=True, padx=10, pady=6)
        tk.Label(left, text=f"{meta['icon']}  {meta['name']}", bg="white", anchor="w",
                 font=(UI_FONT, px(11), "bold")).pack(anchor="w")
        tk.Label(left, text=meta["desc"], bg="white", fg="#888", anchor="w",
                 font=(UI_FONT, px(9))).pack(anchor="w")
        act = tk.Frame(row, bg="white")
        act.pack(side="right", padx=10)
        btn = tk.Button(act, text="", relief="flat", bd=0, width=8,
                        font=(UI_FONT, px(9)))
        btn.pack()

        def refresh():
            if app_id in shell.store_installed:
                btn.config(text="打开", bg="#e9ecf3", fg="#222", state="normal",
                           command=lambda: shell.launch(
                               lambda: meta["factory"](shell.desktop, shell.taskbar, shell)))
            elif app_id in shell.removed:
                btn.config(text="还原", bg="#e9ecf3", fg="#222", state="normal",
                           command=lambda: (shell.restore_app(app_id), refresh()))
            else:
                btn.config(text="安装", bg=ACCENT, fg="white", state="normal",
                           command=download)

        def download():
            btn.config(state="disabled", text="下载中")
            pb = ttk.Progressbar(act, length=90, maximum=100)
            pb.pack(pady=(4, 0))
            step = {"v": 0}

            def tick():
                if not win.winfo_exists():
                    return
                step["v"] += random.randint(8, 20)
                pb["value"] = min(100, step["v"])
                if step["v"] >= 100:
                    pb.destroy()
                    shell.install_app(app_id)
                    refresh()
                else:
                    win.after(120, tick)

            tick()

        refresh()

    for app_id in STORE_CATALOG:
        make_row(app_id)
    return win


# ================================================================ 版本历史
VERSION_HISTORY = [
    ("v4.4", "2026-11-29", [
        "全应用字号统一跟随屏幕缩放：记事本/计算器/商店/设置里的文字不再偏小",
        "开始菜单按屏幕宽高自动分列，放不下时自动收掉说明文字（紧凑模式）",
        "菜单项说明过长会自动加省略号，不再被列宽截断",
        "开始菜单弹出时按实际高度校正位置，保证不顶出屏幕上边、不压到任务栏",
    ]),
    ("v4.3", "2026-11-29", [
        "去掉图标背后的深色方框与名称胶囊，改成 1px 文字阴影，干净很多",
        "任务栏改成 Windows 风格：去掉渐变高光和蓝色胶囊，开始键=四格窗标+「开始」",
        "搜索框改为 Win10 样式小圆角深框，放大镜用线条画；托盘/时钟右侧紧凑排列",
        "任务栏窗口按钮改成扁平标签：当前窗口底部一条蓝色指示线",
        "长按桌面图标弹出应用菜单（打开 / 属性 / 移入回收站），长按时图标会先高亮",
        "长按空白桌面仍是桌面菜单（刷新 / 壁纸 / 通知 / 关于）",
    ]),
    ("v4.2", "2026-11-28", [
        "安卓触屏适配：长按 0.48 秒 = 右键菜单，抬手指才弹出，不会误点菜单项",
        "界面比例改按屏幕长边算，手机竖屏 1080×2160 也能拿到 1.69 倍，字和按钮够大",
        "导航栏窄屏自适应：搜索框自动收窄、窄屏隐藏音量图标，时钟不再被挤",
        "竖屏时右下角只显示日期，周几会顶到菜单按钮",
        "桌面图标半透明底板 + 名称胶囊，任何壁纸下都看得清",
        "没有符号字体的安卓机，图标自动改用汉字首字（不再是方块）",
        "窗口默认铺满整屏（Pydroid 不支持真全屏也不会只开小窗）",
    ]),
    ("v4.1", "2026-11-28", [
        "全界面自适应屏幕：以 1280 宽为基准，按屏宽自动放大 1~1.7 倍",
        "标题栏按钮放大：✕/▢/— 各占满一格，整格可点，悬停 ✕ 变红",
        "桌面图标按屏幕重新排布，横屏 3×3、1280 下 2×4、竖屏 2×5",
        "修掉关闭窗口后「像卡死」的问题：关闭动作延后到事件处理完再执行",
        "图标名称加深色胶囊底板，亮壁纸下也看得清",
    ]),
    ("v4.0", "2026-11-28", [
        "全新导航栏：玻璃质感、顶部渐变高光、开始胶囊按钮",
        "导航栏新增应用搜索框，输入即搜，回车直接启动",
        "窗口按钮改为圆角胶囊：悬停高亮、活动窗口描边与状态圆点",
        "窗口标题栏重绘：渐变底色、圆角悬停控件、活动窗口蓝色描边",
        "新增图片壁纸引擎（星云壁纸），自动裁切铺满、明暗与模糊可调",
        "设置页重做：壁纸预览、选择本地图片、暗度/模糊滑块、渐变预设",
        "新增通知中心与气泡提示：安装/卸载/换壁纸都会提示",
        "时钟可点击，弹出迷你日历与当月月历",
        "桌面图标增加文字阴影与悬停底板，壁纸下更清晰",
        "壁纸与外观状态全部写入存档，下次启动原样恢复",
    ]),
    ("v3.2", "2026-11-28", [
        "修复：计算器改用 AST 安全求值，禁止 ** 幂运算资源耗尽",
        "修复：文件管理器拖动/滚动不再误触打开（按下与释放须同行）",
        "修复：键盘/滚轮改为外壳统一分发，消除 bind_all 泄漏与多窗口干扰",
        "修复：快速拖动图标不再中断（拖动期间绑定整个画布）",
        "修复：动态创建的控件点击也能置顶窗口",
        "优化：渐变重绘节流，resize 不再卡顿",
        "调整：关于此系统并入此电脑，不再是桌面独立应用",
        "健壮性：存档颜色校验 / BMI 校验 / 表情字体回退 / 记事本滚动条等",
    ]),
    ("v3.1", "2026-11-28", [
        "开机画面新增进度条动画",
        "浏览器改造为官网专用：仅可访问星云 OS 虚拟官网",
        "新增历史版本页（关于页与官网均可查看）",
        "修复：极限小屏下开始菜单溢出屏幕",
        "修复：关于页内容在小屏窗口中被裁剪（改为可滚动）",
    ]),
    ("v3.0", "2026-11-28", [
        "系统定名星云 OS（Nebula OS），设计渐变四格窗徽标",
        "新增“关于此系统”介绍页",
        "商店新增 12 款应用，共 18 款",
        "商店列表可滚动；开始菜单自适应多列",
    ]),
    ("v2.1", "2026-11-27", [
        "桌面改为渐变壁纸，内置六套预设",
        "开始菜单为每个应用显示一行简介",
        "图标绘制在渐变画布上，透明融合",
    ]),
    ("v2.0", "2026-11-27", [
        "触屏交互：轻触打开、按住拖动图标",
        "新增应用商店与首批 6 款应用",
        "拖到回收站卸载，支持还原与清空",
        "安装状态与壁纸本地存档",
    ]),
    ("v1.0", "2026-11-27", [
        "首个版本：桌面 / 任务栏 / 开始菜单 / 时钟",
        "窗口拖动、缩放、最小化、最大化",
        "内置记事本、计算器、文件管理器、画图、扫雷、设置",
    ]),
]


def app_history(shell):
    win = AppWindow(shell.desktop, shell.taskbar, "历史版本", 480, 440)
    wrap = tk.Frame(win.body, bg=WIN_BG)
    wrap.pack(fill="both", expand=True, padx=10, pady=8)
    cv = tk.Canvas(wrap, bg=WIN_BG, highlightthickness=0)
    sb = tk.Scrollbar(wrap, orient="vertical", command=cv.yview, width=16)
    cv.configure(yscrollcommand=sb.set)
    sb.pack(side="right", fill="y")
    cv.pack(side="left", fill="both", expand=True)
    page = tk.Frame(cv, bg=WIN_BG)
    pid = cv.create_window((0, 0), window=page, anchor="nw")
    page.bind("<Configure>", lambda e: cv.configure(scrollregion=cv.bbox("all")))
    cv.bind("<Configure>", lambda e: cv.itemconfig(pid, width=e.width))
    win.wheel_handler = lambda e, d: cv.yview_scroll(d * 3, "units") if cv.winfo_exists() else None

    tk.Label(page, text=f"📜 {OS_NAME} 版本历史", bg=WIN_BG,
             font=(UI_FONT, px(13), "bold")).pack(anchor="w", padx=8, pady=(4, 8))
    for ver, date, changes in VERSION_HISTORY:
        card = tk.Frame(page, bg="white")
        card.pack(fill="x", padx=6, pady=4)
        head = tk.Frame(card, bg="white")
        head.pack(fill="x", padx=10, pady=(8, 2))
        tk.Label(head, text=ver, bg="white", fg="#7b2ff7",
                 font=(UI_FONT, px(12), "bold")).pack(side="left")
        tk.Label(head, text=date, bg="white", fg="#999",
                 font=(UI_FONT, px(9))).pack(side="left", padx=8)
        if ver == OS_VERSION:
            tk.Label(head, text="当前版本", bg="#e8f5e9", fg="#107c10",
                     font=(UI_FONT, px(8)), padx=6).pack(side="left")
        for ch in changes:
            tk.Label(card, text="• " + ch, bg="white", fg="#444", anchor="w",
                     justify="left", wraplength=400,
                     font=(UI_FONT, px(9))).pack(fill="x", padx=14, pady=1)
        tk.Frame(card, bg="white", height=6).pack()
    return win


# ================================================================ 应用：关于此系统
def app_about_system(shell):
    win = AppWindow(shell.desktop, shell.taskbar, "关于此系统", 540, 500)

    # 内容可滚动，小屏窗口也不会裁剪
    wrap = tk.Frame(win.body, bg=WIN_BG)
    wrap.pack(fill="both", expand=True)
    cv = tk.Canvas(wrap, bg=WIN_BG, highlightthickness=0)
    sb = tk.Scrollbar(wrap, orient="vertical", command=cv.yview, width=16)
    cv.configure(yscrollcommand=sb.set)
    sb.pack(side="right", fill="y")
    cv.pack(side="left", fill="both", expand=True)
    page = tk.Frame(cv, bg=WIN_BG)
    pid = cv.create_window((0, 0), window=page, anchor="nw")
    page.bind("<Configure>", lambda e: cv.configure(scrollregion=cv.bbox("all")))
    cv.bind("<Configure>", lambda e: cv.itemconfig(pid, width=e.width))
    win.wheel_handler = lambda e, d: cv.yview_scroll(d * 3, "units") if cv.winfo_exists() else None

    head = tk.Frame(page, bg=WIN_BG)
    head.pack(fill="x", padx=18, pady=(16, 6))
    logo = tk.Canvas(head, width=84, height=84, highlightthickness=0, cursor="hand2")
    logo.pack(side="left")
    draw_logo(logo, 84)
    tap_state = {"n": 0, "t": 0.0}

    def _logo_tap(_e=None):
        now = time.time()
        if now - tap_state["t"] > 0.9:
            tap_state["n"] = 0
        tap_state["n"] += 1
        tap_state["t"] = now
        if tap_state["n"] >= 3:
            tap_state["n"] = 0
            shell.dev_mode = True
            shell.save_state()
            messagebox.showinfo("开发者模式", "开发者模式已开启：设置 → 开发者选项。")
        else:
            messagebox.showinfo("关于此系统", f"再点击 {3 - tap_state['n']} 次系统图标可开启开发者模式。")

    logo.bind("<Button-1>", _logo_tap)
    titles = tk.Frame(head, bg=WIN_BG)
    titles.pack(side="left", padx=14)
    tk.Label(titles, text=OS_NAME, bg=WIN_BG, fg="#222",
             font=(UI_FONT, px(22), "bold")).pack(anchor="w")
    tk.Label(titles, text=f"{OS_NAME_EN} · {OS_VERSION}", bg=WIN_BG, fg="#7b2ff7",
             font=(UI_FONT, px(11))).pack(anchor="w")

    intro = (
        f"{OS_NAME}（{OS_NAME_EN}）是一个用 Python 标准库 tkinter 手工打造的轻量可视化桌面系统："
        "单文件、零第三方依赖，既能跑在 Windows / macOS / Linux 电脑上，也能在手机（Pydroid 3）上横屏运行。"
        "它复刻了桌面系统的核心体验——渐变壁纸、轻触即开的图标、可拖动缩放的窗口、带简介的开始菜单、"
        "任务栏与实时时钟；内置应用商店可一键“下载安装”应用，把图标拖进回收站即可卸载，"
        "安装状态与壁纸都会自动存档，下次开机原样恢复。"
    )
    intro_lb = tk.Label(page, text=intro, bg=WIN_BG, fg="#444", justify="left",
                        wraplength=460, font=(UI_FONT, px(10)))
    intro_lb.pack(anchor="w", padx=18, pady=6)
    # 窗口缩放时简介文本动态重排，小屏不溢出
    cv.bind("<Configure>", lambda e: (cv.itemconfig(pid, width=e.width),
                                      intro_lb.config(wraplength=max(220, e.width - 44))), add="+")

    info = tk.Frame(page, bg="white")
    info.pack(fill="x", padx=18, pady=8)
    rows = [
        ("系统名称", f"{OS_NAME}（{OS_NAME_EN}）"),
        ("版本", OS_VERSION),
        ("内核", "Python 3 + tkinter（标准库）"),
        ("第三方依赖", "无 · 单文件即整个系统"),
        ("应用生态", f"系统应用 {len(shell.apps)} 款 + 商店应用 {len(STORE_CATALOG)} 款"),
        ("运行平台", "Windows / macOS / Linux / Android(Pydroid 3)"),
    ]
    for i, (k, v) in enumerate(rows):
        tk.Label(info, text=k, bg="white", fg="#888", anchor="w", width=12,
                 font=(UI_FONT, px(9))).grid(row=i, column=0, padx=(10, 4), pady=3, sticky="w")
        tk.Label(info, text=v, bg="white", fg="#222", anchor="w",
                 font=(UI_FONT, px(9))).grid(row=i, column=1, pady=3, sticky="w")

    feats = ("✦ 图片壁纸 / 渐变预设    ✦ 导航栏搜索与通知中心\n"
             "✦ 窗口拖动 / 缩放 / 最小化 / 最大化    ✦ 应用商店 + 回收站卸载还原\n"
             "✦ 开始菜单应用简介    ✦ 本地存档，开机恢复")
    tk.Label(page, text=feats, bg=WIN_BG, fg="#555", justify="left",
             font=(UI_FONT, px(9))).pack(anchor="w", padx=18, pady=4)

    foot = tk.Frame(page, bg=WIN_BG)
    foot.pack(fill="x", padx=18, pady=10)
    tk.Button(foot, text="🛍 应用商店", relief="flat", bg=ACCENT, fg="white",
              bd=0, padx=12, pady=5, font=(UI_FONT, px(10)),
              command=lambda: shell.launch(lambda: app_store(shell))).pack(side="left")
    tk.Button(foot, text="📜 历史版本", relief="flat", bg="#e9ecf3",
              bd=0, padx=12, pady=5, font=(UI_FONT, px(10)),
              command=lambda: shell.launch(lambda: app_history(shell))).pack(side="left", padx=8)
    tk.Button(foot, text="🌐 访问官网", relief="flat", bg="#e9ecf3",
              bd=0, padx=12, pady=5, font=(UI_FONT, px(10)),
              command=lambda: shell.launch(lambda: app_browser(shell.desktop, shell.taskbar, shell))).pack(side="left")
    tk.Label(page, text="用 Python 构建 · 仅供学习与娱乐", bg=WIN_BG, fg="#999",
             font=(UI_FONT, px(8))).pack(anchor="w", padx=18, pady=(0, 10))
    return win


# ================================================================ 导航栏：窗口按钮
class TaskChip(tk.Canvas):
    """导航栏上的窗口按钮：圆角胶囊、悬停高亮、活动窗口带描边"""

    def __init__(self, master, win, title):
        self.win = win
        self.title_text = title
        self.active = False
        self.hover = False
        self._font = tkfont.Font(family=UI_FONT, size=px(9))
        self.h = px(46)
        w = min(px(200), max(px(104), self._font.measure(title) + px(48)))
        super().__init__(master, width=w, height=self.h, bg=TASKBAR_BG,
                         highlightthickness=0, cursor="hand2")
        self.bind("<Button-1>", lambda e: self.win._task_click())
        self.bind("<Enter>", lambda e: self._set_hover(True))
        self.bind("<Leave>", lambda e: self._set_hover(False))
        self._draw()

    def _draw(self):
        self.delete("all")
        w = int(self["width"])
        h = self.h
        if self.active:
            self.create_rectangle(0, px(4), w, h - px(1), fill="#1e2b3f", outline="")
            self.create_rectangle(px(6), h - px(4), w - px(6), h - px(1),
                                  fill="#4a9eff", outline="")
            fg = "#f2f7ff"
        elif self.hover:
            self.create_rectangle(0, px(4), w, h - px(1), fill="#182334", outline="")
            fg = "#dbe6f7"
        else:
            fg = "#a9b8cc"
        self.create_text(px(12), h / 2, text=_ellipsis(self.title_text, w - px(24)),
                         anchor="w", fill=fg, font=self._font)

    def set_active(self, on):
        if on != self.active:
            self.active = on
            self._draw()

    def _set_hover(self, on):
        self.hover = on
        self._draw()

    def set_title(self, text):
        self.title_text = text
        self._draw()


# ================================================================ 导航栏（任务栏）
class NavBar(tk.Frame):
    """v4 导航栏：渐变高光、开始胶囊、应用搜索、窗口胶囊、系统托盘与时钟"""

    def __init__(self, master, shell):
        super().__init__(master, bg=TASKBAR_BG, height=px(68))
        self.pack_propagate(False)
        self.shell = shell
        self._start_hover = False
        self._badge = 0

        # 顶部一条细分割线（Windows 任务栏就是这个味道）
        self.topline = tk.Canvas(self, height=1, bg="#243146", highlightthickness=0)
        self.topline.pack(side="top", fill="x")

        row = tk.Frame(self, bg=TASKBAR_BG)
        row.pack(side="top", fill="both", expand=True)

        # ---------- 开始按钮
        self.start_canvas = tk.Canvas(row, width=px(96), height=px(48), bg=TASKBAR_BG,
                                      highlightthickness=0, cursor="hand2")
        self.start_canvas.pack(side="left", padx=(px(4), px(6)), pady=px(7))
        self.start_canvas.bind("<Button-1>", lambda e: self.shell.toggle_start_menu())
        self.start_canvas.bind("<Enter>", lambda e: self._start_hover_set(True))
        self.start_canvas.bind("<Leave>", lambda e: self._start_hover_set(False))
        self._paint_start()

        # ---------- 搜索框
        self.search = tk.Canvas(row, width=px(240), height=px(48), bg=TASKBAR_BG,
                                highlightthickness=0)
        self.search.pack(side="left", padx=(px(2), px(10)), pady=px(8))
        self.query = tk.StringVar()
        self.entry = tk.Entry(self.search, textvariable=self.query, bd=0, relief="flat",
                              bg="#132038", fg="#e6efff", insertbackground="#8fc2ff",
                              font=(UI_FONT, px(9)), highlightthickness=0)
        self.entry.place(x=px(34), y=px(10), width=px(190), height=px(24))
        self.placeholder = tk.Label(self.search, text="搜索应用、功能…", bg="#132038",
                                    fg="#66799a", font=(UI_FONT, px(9)))
        self.placeholder.place(x=px(35), y=px(12))
        self.placeholder.bind("<Button-1>", lambda e: self.entry.focus_set())
        self.entry.bind("<KeyRelease>", self._on_key)
        self.entry.bind("<FocusIn>", lambda e: self.placeholder.place_forget())
        self.entry.bind("<FocusOut>", self._on_focus_out)
        self.entry.bind("<Return>", lambda e: self.shell.search_enter())
        self._search_w = 240
        self._paint_search()

        # ---------- 窗口胶囊区
        self.tasks = tk.Frame(row, bg=TASKBAR_BG)
        self.tasks.pack(side="left", fill="both", expand=True, padx=(0, 2))

        # ---------- 系统托盘
        tray = tk.Frame(row, bg=TASKBAR_BG)
        tray.pack(side="right", padx=(4, 8), pady=6)

        self.net = self._icon(tray, self._paint_wifi,
                              lambda: self.shell.notify("已连接：星云 Wi-Fi · 信号良好", "📶"))
        self.vol = self._icon(tray, self._paint_vol,
                              lambda: self.shell.notify("音量 60% · 未静音", "🔊"))
        self.bell = self._icon(tray, self._paint_bell, self.shell.toggle_notifications)

        clock = tk.Frame(tray, bg=TASKBAR_BG, cursor="hand2")
        clock.pack(side="left", padx=(8, 6))
        self.clock_top = tk.Label(clock, text="--:--", bg=TASKBAR_BG, fg="#eaf2ff",
                                  font=(UI_FONT, px(13), "bold"))
        self.clock_top.pack(anchor="e")
        self.clock_bot = tk.Label(clock, text="", bg=TASKBAR_BG, fg="#8fa3c4",
                                  font=(UI_FONT, px(8)))
        self.clock_bot.pack(anchor="e")
        for w in (clock, self.clock_top, self.clock_bot):
            w.bind("<Button-1>", lambda e: self.shell.toggle_calendar())

        self.menu = self._icon(tray, self._paint_menu, self.shell._show_menu_btn)
        self.set_clock()

        # 窄屏（手机竖屏）时自动收窄搜索框、隐藏音量图标，别把时钟挤掉
        self._fit_job = None
        self.bind("<Configure>", self._on_nav_resize)
        self.after(80, self._fit)

    def _on_nav_resize(self, _e=None):
        job = getattr(self, "_fit_job", None)
        if job:
            try:
                self.after_cancel(job)
            except tk.TclError:
                pass
        self._fit_job = self.after(120, self._fit)

    def _fit(self):
        self._fit_job = None
        w = self.winfo_width()
        if w < 80:
            return
        d = w / max(0.1, UI_SCALE)          # 换算到 1280 基准的设计宽度
        sw = max(72, min(240, int(d - 486)))   # 留给开始键/任务区/托盘
        if d < 600:
            if self.vol.winfo_manager():
                self.vol.pack_forget()
        elif not self.vol.winfo_manager():
            self.vol.pack(side="left", padx=px(1), before=self.bell)
        if sw == self._search_w:
            return
        self._search_w = sw
        try:
            self.search.configure(width=px(sw))
            self.entry.place_configure(width=px(max(18, sw - 48)))
            self._paint_search()
        except tk.TclError:
            pass

    # ---------- 开始按钮
    def _start_hover_set(self, on):
        self._start_hover = on
        self._paint_start()

    def _paint_start(self):
        cv = self.start_canvas
        cv.delete("all")
        w, h = px(96), px(48)
        if self._start_hover:
            _round_rect(cv, px(1), px(4), w - px(1), h - px(4), px(5),
                        fill="#1b2636", outline="")
        # 四格窗标（全部画出来，不依赖字体符号）
        ls = px(15)
        gap = px(2)
        lx, ly = px(12), (h - ls * 2 - gap) / 2
        for r in range(2):
            for c in range(2):
                x0 = lx + c * (ls + gap)
                y0 = ly + r * (ls + gap)
                cv.create_rectangle(x0, y0, x0 + ls, y0 + ls,
                                    fill="#4a9eff", outline="")
        cv.create_text(lx + ls * 2 + gap + px(12), h / 2, text="开始", anchor="w",
                       fill="#eef4ff" if not self._start_hover else "#ffffff",
                       font=(UI_FONT, px(10)))

    # ---------- 搜索框
    def _paint_search(self):
        cv = self.search
        cv.delete("all")
        w, h = px(getattr(self, "_search_w", 240)), px(50)
        _round_rect(cv, px(2), px(7), w - px(2), h - px(7), px(4),
                    fill="#0b1119", outline="#2b3a52", width=1)
        # 放大镜用线条画，不依赖表情字体
        cx, cy = px(18), h / 2
        r = px(5)
        cv.create_oval(cx - r, cy - r, cx + r, cy + r, outline="#8fa6c6", width=1)
        cv.create_line(cx + r * 0.7, cy + r * 0.7, cx + r * 1.9, cy + r * 1.9,
                       fill="#8fa6c6", width=1)

    def _on_key(self, e):
        if e.keysym == "Escape":
            self.clear_search()
            return
        q = self.query.get()
        self.placeholder.place_forget() if q else self.placeholder.place(x=px(35), y=px(12))
        self.shell.search_as_you_type(q)

    def _on_focus_out(self, _e):
        if not self.query.get():
            self.placeholder.place(x=px(35), y=px(12))

    def clear_search(self):
        self.query.set("")
        self.placeholder.place(x=px(35), y=px(12))
        self.shell._hide_search()

    # ---------- 托盘图标
    def _icon(self, parent, painter, cmd):
        cv = tk.Canvas(parent, width=px(40), height=px(46), bg=TASKBAR_BG,
                       highlightthickness=0, cursor="hand2")
        cv.pack(side="left", padx=px(1))

        def draw(hover):
            cv.delete("all")
            if hover:
                _round_rect(cv, 1, 6, 35, 43, 9, fill="#182643", outline="")
            painter(cv, hover)

        cv._redraw = draw
        cv.bind("<Button-1>", lambda e: cmd())
        cv.bind("<Enter>", lambda e: draw(True))
        cv.bind("<Leave>", lambda e: draw(False))
        draw(False)
        return cv

    def _paint_wifi(self, cv, hover):
        fg = "#eaf2ff" if hover else "#9db0d2"
        for r, wd in ((4.5, 2), (8.5, 1), (12.5, 1)):
            pts = []
            for deg in range(35, 146, 8):
                a = math.radians(deg)
                pts.extend([18 + r * math.cos(a), 31 - r * math.sin(a)])
            cv.create_line(*pts, smooth=True, width=wd, fill=fg)
        cv.create_oval(16, 28, 20, 32, fill=fg, outline="")

    def _paint_vol(self, cv, hover):
        fg = "#eaf2ff" if hover else "#9db0d2"
        cv.create_polygon(7, 19, 12, 19, 18, 13, 18, 33, 12, 27, 7, 27,
                          fill=fg, outline=fg)
        for r, wd in ((6.5, 2), (10.5, 1)):
            pts = []
            for deg in range(-42, 43, 8):
                a = math.radians(deg)
                pts.extend([18 + r * math.cos(a), 23 + r * math.sin(a) * 0.95])
            cv.create_line(*pts, smooth=True, width=wd, fill=fg)

    def _paint_bell(self, cv, hover):
        fg = "#eaf2ff" if hover else "#9db0d2"
        cv.create_polygon(11, 30, 12, 17, 14, 11, 22, 11, 24, 17, 25, 30,
                          smooth=True, fill=fg, outline=fg)
        cv.create_polygon(7, 30, 29, 30, 29, 33, 7, 33, fill=fg, outline=fg)
        cv.create_oval(15, 33, 21, 39, fill=fg, outline="")
        if self._badge > 0:
            cv.create_oval(23, 5, 36, 18, fill="#ff5f5f", outline="")
            cv.create_text(29.5, 11.5, text=str(self._badge) if self._badge < 10 else "9+",
                           fill="white", font=("Segoe UI", px(7), "bold"))

    def _paint_menu(self, cv, hover):
        fg = "#eaf2ff" if hover else "#9db0d2"
        for i in range(3):
            cv.create_line(10, 17 + i * 6, 26, 17 + i * 6, fill=fg, width=2)

    # ---------- 对外接口
    def set_badge(self, n):
        self._badge = max(0, int(n))
        self.bell._redraw(getattr(self.bell, "_hover", False))

    def set_clock(self, top=None, bottom=None):
        if top is not None:
            self.clock_top.config(text=top)
        if bottom is not None:
            self.clock_bot.config(text=bottom)

    def add_task(self, win, title):
        chip = TaskChip(self.tasks, win, title)
        chip.pack(side="left", padx=2, pady=2)
        self.refresh_active()
        return chip

    def refresh_active(self):
        active = AppWindow._active
        for widget in self.tasks.winfo_children():
            if isinstance(widget, TaskChip):
                try:
                    widget.set_active(active is widget.win and not widget.win.minimized)
                except tk.TclError:
                    pass


# ================================================================ 系统外壳
class WinShell:
    def __init__(self, root):
        self.root = root

        # ---- 壁纸状态
        builtin = find_builtin_wallpaper()
        self.wall_mode = "image" if builtin else "gradient"
        self.wall_image = builtin
        self.wall_colors = list(DEFAULT_WALLPAPER)
        self.wall_dark = 0.30
        self.wall_blur = 0.0
        self._wall_photo = None
        self._wall_key = None
        self._wall_job = None

        # ---- 通知 / 弹层状态
        self.notifications = []
        self._unread = 0
        self._toasts = []
        self._popup = None
        self._popup_kind = None
        self._search_panel = None
        self._search_matches = []

        root.title(f"{OS_NAME} · {OS_NAME_EN} {OS_VERSION}")
        sw, sh = root.winfo_screenwidth(), root.winfo_screenheight()
        # 先按整屏尺寸摆好，再试真全屏；安卓/Pydroid 上 -fullscreen 未必支持，
        # 但 geometry 铺满同样能占满整块屏幕，不会只开个 800 高的小窗。
        try:
            root.geometry(f"{sw}x{sh}+0+0")
        except tk.TclError:
            pass
        try:
            root.attributes("-fullscreen", True)
        except tk.TclError:
            pass
        root.minsize(320, 240)
        root.bind("<Escape>", self._escape)

        # ---- 导航栏（先 pack，桌面占剩余空间）
        self.taskbar = NavBar(root, self)
        self.taskbar.pack(side="bottom", fill="x")

        # ---- 桌面画布
        self.desktop = tk.Frame(root, bg="#071425")
        self.desktop.pack(side="top", fill="both", expand=True)
        self.bg = tk.Canvas(self.desktop, highlightthickness=0, bd=0, bg="#0a1d3a")
        self.bg.place(relx=0, rely=0, relwidth=1, relheight=1)
        self.bg.bind("<Button-1>", self._desktop_click)
        self.bg.bind("<Button-3>", self._desktop_menu)
        self.bg.bind("<Configure>", lambda e: self._on_desktop_resize())

        # ---- 触屏长按 = 右键菜单（安卓没有鼠标右键，按住 0.48 秒弹出）
        self._lp = None
        self._lp_job = None
        self._lp_fired = False
        self.bg.bind("<ButtonPress-1>", self._lp_press, add="+")
        self.bg.bind("<B1-Motion>", self._lp_motion, add="+")
        self.bg.bind("<ButtonRelease-1>", self._lp_release, add="+")

        # ---- 全局事件分发（只注册一次）
        root.bind_all("<Button-1>", self._focus_dispatch, add="+")
        root.bind_all("<KeyPress>", self._key_dispatch)
        root.bind_all("<MouseWheel>", self._wheel_dispatch)
        root.bind_all("<Button-4>", lambda e: self._wheel_dispatch(e, -1))
        root.bind_all("<Button-5>", lambda e: self._wheel_dispatch(e, 1))

        # ---- 应用注册表（核心应用不可卸载）
        self.apps = [
            ("💻", "此电脑", lambda: app_computer(self.desktop, self.taskbar, shell=self)),
            ("📝", "记事本", lambda: app_notepad(self.desktop, self.taskbar)),
            ("🧮", "计算器", lambda: app_calculator(self.desktop, self.taskbar)),
            ("🎨", "画图", lambda: app_paint(self.desktop, self.taskbar)),
            ("💣", "扫雷", lambda: app_minesweeper(self.desktop, self.taskbar)),
            ("⚙", "设置", lambda: app_settings(self.desktop, self.taskbar, self)),
            ("🛍", "应用商店", lambda: app_store(self)),
            ("🗑", "回收站", lambda: app_recycle(self)),
            ("🗓", "日历", lambda: app_calendar(self.desktop, self.taskbar, self)),
        ]
        self.core_names = {name for _, name, _ in self.apps}

        # ---- 商店应用安装状态（本地存档）
        self._state_path = os.path.join(os.path.expanduser("~"), ".fang_windows_state.json")
        self.store_installed = []
        self.removed = []
        self.dev_mode = False
        self._load_state()
        for app_id in self.store_installed:
            if app_id in STORE_CATALOG and app_id not in self.removed:
                self._register_store_app(app_id)

        self._drag = None
        self._icons = []
        self._icon_map = {}
        self._draw_wallpaper()
        self._make_icons()

        # ---- 开始菜单
        self.start_menu = tk.Frame(self.desktop, bg=PANEL_BG, bd=0,
                                   highlightbackground=PANEL_LINE, highlightthickness=1)
        self._rebuild_start_menu()

        # ---- 右键菜单
        self.ctx = tk.Menu(root, tearoff=0, font=(UI_FONT, px(9)),
                           bg="#101a2e", fg="#e8f0ff",
                           activebackground="#27406b", activeforeground="white", bd=0)
        self.ctx.add_command(label="刷新桌面", command=self._refresh_desktop)
        self.ctx.add_command(label="壁纸设置…", command=self._open_settings)
        self.ctx.add_command(label="通知中心", command=self.toggle_notifications)
        self.ctx.add_separator()
        self.ctx.add_command(label="关于此系统", command=self._about)

        # ---- 开机画面
        self._boot_screen()
        self.root.after(900, lambda: self.notify("欢迎回来，壁纸与布局已恢复", "🪐"))

    # ---------------------------------------------------------- 存档
    def _load_state(self):
        try:
            with open(self._state_path, "r", encoding="utf-8") as f:
                data = json.load(f)
            self.store_installed = [a for a in data.get("installed", []) if a in STORE_CATALOG]
            self.removed = [a for a in data.get("removed", []) if a in STORE_CATALOG]
            self.dev_mode = bool(data.get("dev_mode", False))

            w = data.get("wallpaper", DEFAULT_WALLPAPER)
            if isinstance(w, str):
                w = [w, _shade(w)]
            if (isinstance(w, (list, tuple)) and len(w) == 2
                    and all(isinstance(c, str) and re.fullmatch(r"#[0-9a-fA-F]{6}", c) for c in w)):
                self.wall_colors = list(w)

            mode = data.get("wall_mode")
            img = data.get("wall_image", "")
            if mode in ("image", "gradient"):
                self.wall_mode = mode
            if isinstance(img, str) and img:
                self.wall_image = img
            dark = data.get("wall_dark")
            if isinstance(dark, (int, float)):
                self.wall_dark = max(0.0, min(0.85, float(dark)))
            blur = data.get("wall_blur")
            if isinstance(blur, (int, float)):
                self.wall_blur = max(0.0, min(1.2, float(blur)))
            if self.wall_mode == "image" and not os.path.isfile(self.wall_image):
                self.wall_mode = "gradient"
        except (OSError, ValueError, TypeError):
            pass

    def save_state(self):
        try:
            with open(self._state_path, "w", encoding="utf-8") as f:
                json.dump({"installed": self.store_installed,
                           "removed": self.removed,
                           "wallpaper": self.wall_colors,
                           "wall_mode": self.wall_mode,
                           "wall_image": self.wall_image,
                           "wall_dark": self.wall_dark,
                           "wall_blur": self.wall_blur,
                           "dev_mode": bool(getattr(self, "dev_mode", False))}, f, ensure_ascii=False)
        except OSError:
            pass

    # ---------------------------------------------------------- 商店应用
    def _register_store_app(self, app_id):
        meta = STORE_CATALOG[app_id]
        self.apps.append((meta["icon"], meta["name"],
                          lambda a=app_id: STORE_CATALOG[a]["factory"](
                              self.desktop, self.taskbar, self)))

    def _rebuild_desktop(self):
        self._make_icons()
        self._rebuild_start_menu()

    def install_app(self, app_id):
        if app_id not in self.store_installed:
            self.store_installed.append(app_id)
        if app_id in self.removed:
            self.removed.remove(app_id)
        if not any(name == STORE_CATALOG[app_id]["name"] for _, name, _ in self.apps):
            self._register_store_app(app_id)
        self._rebuild_desktop()
        self.save_state()
        self.notify(f"已安装：{STORE_CATALOG[app_id]['name']}", STORE_CATALOG[app_id]["icon"])

    def uninstall_app(self, app_id):
        if app_id in self.store_installed:
            self.store_installed.remove(app_id)
        if app_id not in self.removed:
            self.removed.append(app_id)
        name = STORE_CATALOG[app_id]["name"]
        self.apps = [a for a in self.apps if a[1] != name]
        self._rebuild_desktop()
        self.save_state()
        self.notify(f"已移入回收站：{name}", "🗑")

    def restore_app(self, app_id):
        if app_id in self.removed:
            self.removed.remove(app_id)
        self.install_app(app_id)

    # ---------------------------------------------------------- 壁纸
    def _draw_wallpaper(self):
        self._wall_job = None
        w, h = self.bg.winfo_width(), self.bg.winfo_height()
        if w < 50 or h < 50:
            w = self.root.winfo_screenwidth()
            h = self.root.winfo_screenheight() - 70
        self.bg.delete("wall")
        if self.wall_mode == "image" and self.wall_image \
                and os.path.isfile(self.wall_image) and self._render_image_wall(w, h):
            return
        self._draw_gradient(w, h)

    def _draw_gradient(self, w, h):
        c1, c2 = self.wall_colors
        for y in range(0, h, 2):
            self.bg.create_line(0, y, w, y, width=2,
                                fill=_mix_color(c1, c2, y / max(1, h)), tags="wall")
        self.bg.tag_lower("wall")
        self.bg.config(bg=c1)
        self.desktop.config(bg=c1)

    def _draw_scrim(self, w, h):
        self.bg.create_rectangle(0, 0, 176, h, fill="#06101f", outline="",
                                 stipple="gray12", tags="wall")
        self.bg.create_rectangle(0, 0, 74, h, fill="#040c19", outline="",
                                 stipple="gray25", tags="wall")

    def _render_image_wall(self, w, h):
        path = self.wall_image
        if _PIL_OK:
            try:
                mtime = os.path.getmtime(path)
            except OSError:
                return False
            key = (path, w, h, round(self.wall_dark, 2), round(self.wall_blur, 2), mtime)
            if key != self._wall_key or self._wall_photo is None:
                try:
                    im = Image.open(path).convert("RGB")
                except Exception:
                    return False
                s = max(w / im.width, h / im.height)
                nw, nh = max(w, int(im.width * s) + 1), max(h, int(im.height * s) + 1)
                im = im.resize((nw, nh), Image.LANCZOS)
                left, top = (nw - w) // 2, (nh - h) // 2
                im = im.crop((left, top, left + w, top + h))
                if self.wall_blur > 0:
                    im = im.filter(ImageFilter.GaussianBlur(radius=self.wall_blur * 14))
                if self.wall_dark > 0:
                    im = Image.blend(im, Image.new("RGB", im.size, DARK_SCRIM), self.wall_dark)
                # 左侧柔和暗角（代替点阵遮罩，图标更清晰）
                gw = max(2, int(w * 0.22))
                strip = Image.new("L", (gw, 1))
                for x in range(gw):
                    strip.putpixel((x, 0), int(150 * (1 - x / (gw - 1)) ** 1.7))
                strip = strip.resize((gw, h))
                mask = Image.new("L", (w, h), 0)
                mask.paste(strip, (0, 0))
                im = Image.composite(Image.new("RGB", (w, h), (4, 11, 24)), im, mask)
                try:
                    self._wall_photo = ImageTk.PhotoImage(im)
                except Exception:
                    return False
                self._wall_key = key
            self.bg.create_image(0, 0, image=self._wall_photo, anchor="nw", tags="wall")
            self.bg.tag_lower("wall")
            return True

        # tkinter 原生方案（需要 PNG；同目录的 _wide/_tall 版本用于铺满屏幕）
        p = path
        root_noext, ext = os.path.splitext(p)
        if ext.lower() in (".jpg", ".jpeg", ".webp", ".bmp"):
            pick = root_noext + ("_wide.png" if w >= h else "_tall.png")
            if not os.path.isfile(pick):
                pick = root_noext + ".png"
            if not os.path.isfile(pick):
                return False
            p = pick
        try:
            img = tk.PhotoImage(file=p)
        except tk.TclError:
            return False
        key = (p, w, h)
        if key != self._wall_key or self._wall_photo is None:
            z = 1
            while z < 5 and (img.width() * z < w or img.height() * z < h):
                z += 1
            if z > 1:
                img = img.zoom(z, z)
            self._wall_photo = img
            self._wall_key = key
        self.bg.create_image(w // 2, h // 2, image=self._wall_photo, anchor="center", tags="wall")
        self._draw_scrim(w, h)
        self.bg.tag_lower("wall")
        return True

    def redraw_wallpaper(self):
        if self._wall_job:
            try:
                self.root.after_cancel(self._wall_job)
            except tk.TclError:
                pass
        self._wall_job = self.root.after(60, self._draw_wallpaper)

    def set_wallpaper(self, colors):
        if isinstance(colors, str):
            colors = [colors, _shade(colors)]
        self.wall_colors = list(colors)
        self.wall_mode = "gradient"
        self._draw_wallpaper()
        self.save_state()

    def set_wallpaper_image(self, path):
        if not os.path.isfile(path):
            self.notify("找不到这张图片", "⚠")
            return
        self.wall_image = path
        self.wall_mode = "image"
        self._wall_key = None
        self._draw_wallpaper()
        self.save_state()
        self.notify(f"壁纸已更换：{os.path.basename(path)}", "🖼")

    def use_builtin_wallpaper(self):
        p = find_builtin_wallpaper()
        if not p:
            self.notify("没有找到内置壁纸（wallpapers 文件夹）", "⚠")
            return
        self.set_wallpaper_image(p)

    def set_wall_dark(self, v):
        self.wall_dark = max(0.0, min(0.85, float(v)))
        self.redraw_wallpaper()
        self.save_state()

    def set_wall_blur(self, v):
        self.wall_blur = max(0.0, min(1.2, float(v)))
        self.redraw_wallpaper()
        self.save_state()

    def wallpaper_summary(self):
        if self.wall_mode == "image" and self.wall_image:
            name = os.path.basename(self.wall_image)
            return f"图片壁纸 · {name}（暗度 {int(self.wall_dark * 100)}%）"
        for name, c1, c2 in GRADIENT_PRESETS:
            if [c1, c2] == self.wall_colors:
                return f"渐变壁纸 · {name}"
        return "渐变壁纸 · 自定义配色"

    def draw_wall_thumb(self, cv, w, h):
        """在画布上画当前壁纸的缩略预览（图片优先，失败则渐变）"""
        cv.delete("all")
        if self.wall_mode == "image" and self.wall_image and _PIL_OK:
            try:
                im = Image.open(self.wall_image).convert("RGB")
                s = max(w / im.width, h / im.height)
                nw, nh = max(w, int(im.width * s) + 1), max(h, int(im.height * s) + 1)
                im = im.resize((nw, nh), Image.LANCZOS)
                left, top = (nw - w) // 2, (nh - h) // 2
                im = im.crop((left, top, left + w, top + h))
                if self.wall_dark:
                    im = Image.blend(im, Image.new("RGB", im.size, DARK_SCRIM), self.wall_dark)
                photo = ImageTk.PhotoImage(im)
                cv.thumb = photo
                cv.create_image(w / 2, h / 2, image=photo)
                cv.create_rectangle(0, 0, w - 1, h - 1, outline="#33507f")
                return
            except Exception:
                pass
        c1, c2 = self.wall_colors
        if self.wall_mode == "image":
            c1, c2 = DEFAULT_WALLPAPER
        for y in range(0, h, 2):
            cv.create_line(0, y, w, y, width=2, fill=_mix_color(c1, c2, y / max(1, h)))
        cv.create_rectangle(0, 0, w - 1, h - 1, outline="#33507f")

    # ---------------------------------------------------------- 全局事件
    def _escape(self, e=None):
        self.hide_start_menu()
        self._hide_search()
        self._close_popup()

    def _desktop_click(self, e=None):
        self.hide_start_menu()
        self._hide_search()
        self._close_popup()
        if e is not None:
            d = self._icon_at(e.x, e.y)
            if d is not None:
                self._icon_press(e, d)

    def _icon_at(self, x, y):
        """按手指位置就近命中桌面图标，命中范围比图标本身大一圈。"""
        for d in getattr(self, "_icons", []):
            if abs(x - d["cx"]) <= px(56) and -px(34) <= (y - d["cy"]) <= px(62):
                return d
        return None
    def _on_desktop_resize(self):
        job = getattr(self, "_grad_job", None)
        if job:
            try:
                self.root.after_cancel(job)
            except tk.TclError:
                pass
        self._grad_job = self.root.after(150, self._after_resize)
        self._layout_icons()

    def _after_resize(self):
        self._grad_job = None
        w, h = self.bg.winfo_width(), self.bg.winfo_height()
        if w >= 50 and h >= 50:
            self._draw_wallpaper()

    def _focus_dispatch(self, e):
        w = getattr(e, "widget", None)
        while w is not None and not isinstance(w, AppWindow):
            w = getattr(w, "master", None)
        if isinstance(w, AppWindow):
            try:
                if w.winfo_exists():
                    w.focus_win()
            except tk.TclError:
                pass

    def _key_dispatch(self, e):
        w = AppWindow._active
        if w is not None and w.key_handler:
            try:
                if w.winfo_exists():
                    w.key_handler(e)
            except tk.TclError:
                pass

    def _wheel_dispatch(self, e, direction=None):
        if direction is None:
            direction = -1 if getattr(e, "delta", 0) > 0 else 1
        try:
            w = self.root.winfo_containing(e.x_root, e.y_root)
        except (tk.TclError, KeyError):
            return
        while w is not None and not isinstance(w, AppWindow):
            w = getattr(w, "master", None)
        if isinstance(w, AppWindow) and w.wheel_handler:
            try:
                if w.winfo_exists():
                    w.wheel_handler(e, direction)
            except tk.TclError:
                pass

    # ---------------------------------------------------------- 桌面图标
    def _make_icons(self):
        self.bg.delete("icon")
        self._icons = []
        self._icon_map = {}
        for icon, name, launcher in self.apps:
            d = {"name": name, "launcher": launcher, "cx": 0, "cy": 0, "hover": False}
            d["plate"] = self.bg.create_rectangle(0, 0, 0, 0, fill="#0f2540",
                                                  outline="", stipple="gray12",
                                                  state="hidden", tags=("icon",))
            glyph = icon if HAS_EMOJI_FONT else name[0]
            gfont = (EMOJI_FONT, px(26)) if HAS_EMOJI_FONT else (UI_FONT, px(17), "bold")
            d["sh1"] = self.bg.create_text(0, 0, text=glyph, fill="#000000",
                                           stipple="gray50", font=gfont,
                                           tags=("icon",))
            d["ic"] = self.bg.create_text(0, 0, text=glyph, fill="#ffffff",
                                          font=gfont, tags=("icon",))
            d["lb2"] = self.bg.create_text(0, 0, text=name, fill="#000d1a",
                                           font=(UI_FONT, px(10), "bold"),
                                           tags=("icon",))
            d["lb"] = self.bg.create_text(0, 0, text=name, fill="#ffffff",
                                          font=(UI_FONT, px(10), "bold"),
                                          tags=("icon",))
            for item in ("ic", "lb", "sh1"):
                self.bg.tag_bind(d[item], "<Button-3>", self._desktop_menu)
                self.bg.tag_bind(d[item], "<Enter>",
                                 lambda e, dd=d: self._icon_hover(dd, True))
                self.bg.tag_bind(d[item], "<Leave>",
                                 lambda e, dd=d: self._icon_hover(dd, False))
            self._icons.append(d)
            self._icon_map[name] = d
        self._layout_icons()

    def _icon_hover(self, d, on):
        d["hover"] = on      # 只做状态记录：图标背后不再画任何底板/方框

    def _place_icon(self, d):
        cx, cy = d["cx"], d["cy"]
        self.bg.coords(d["plate"], cx - px(46), cy - px(32), cx + px(46), cy + px(52))
        self.bg.coords(d["ic"], cx, cy)
        self.bg.coords(d["sh1"], cx + px(1), cy + px(1))
        self.bg.coords(d["lb2"], cx + px(1), cy + px(41))
        self.bg.coords(d["lb"], cx, cy + px(40))
        for k in ("plate", "sh1", "ic", "lb2", "lb"):
            self.bg.tag_raise(d[k])

    def _icon_press(self, e, d):
        self.hide_start_menu()
        self._hide_search()
        self._close_popup()
        self._drag = {"icon": d, "sx": e.x, "sy": e.y, "moved": False,
                      "cx0": d["cx"], "cy0": d["cy"]}
        self.bg.bind("<B1-Motion>", lambda ev, dd=d: self._icon_motion(ev, dd), add="+")
        self.bg.bind("<ButtonRelease-1>", lambda ev, dd=d: self._icon_release(ev, dd), add="+")

    def _icon_motion(self, e, d):
        g = self._drag
        if not g or g["icon"] is not d:
            return
        if not g["moved"] and abs(e.x - g["sx"]) + abs(e.y - g["sy"]) < 12:
            return
        g["moved"] = True
        d["cx"] = g["cx0"] + (e.x - g["sx"])
        d["cy"] = g["cy0"] + (e.y - g["sy"])
        self._place_icon(d)

    def _icon_release(self, e, d):
        self.bg.unbind("<B1-Motion>")
        self.bg.unbind("<ButtonRelease-1>")
        g = self._drag
        self._drag = None
        if getattr(self, "_lp_fired", False):   # 刚才是长按弹菜单，不算点开
            return
        if not g or g["icon"] is not d:
            return
        if not g["moved"]:
            self.launch(d["launcher"])
            return
        rb = self._icon_map.get("回收站")
        if rb is not None and rb is not d:
            b1 = self.bg.bbox(rb["ic"])
            b2 = self.bg.bbox(rb["lb"])
            if b1 and b2:
                x1 = min(b1[0], b2[0]); y1 = min(b1[1], b2[1])
                x2 = max(b1[2], b2[2]); y2 = max(b1[3], b2[3])
                if x1 - 8 <= e.x <= x2 + 8 and y1 - 8 <= e.y <= y2 + 8:
                    self._drop_on_recycle(d["name"])
        self._layout_icons()

    def _drop_on_recycle(self, name):
        if name in self.core_names:
            messagebox.showinfo("回收站", f"“{name}”是系统应用，不能卸载。")
            return
        app_id = next((a for a, m in STORE_CATALOG.items() if m["name"] == name), None)
        if app_id and messagebox.askyesno("卸载", f"将“{name}”移入回收站？\n之后可在回收站还原。"):
            self.uninstall_app(app_id)

    def _layout_icons(self):
        if not getattr(self, "_icons", None):
            return
        h = self.bg.winfo_height()
        if h < 50:
            h = self.root.winfo_screenheight() - px(70)
        w = self.bg.winfo_width()
        if w < 50:
            w = self.root.winfo_screenwidth()
        step = px(108)
        max_cols = max(1, int((w - px(24)) // px(116)))
        raw = max(1, (h - px(20)) // step)
        # 竖屏/高屏不必把图标拉成一整条长列：多开一列、每列 6 行更匀称
        soft = 6 if max_cols >= 2 else raw
        n = max(1, len(self._icons))
        cols = max(1, -(-n // raw), -(-n // soft))
        cols = min(cols, max_cols, n)
        per_col = -(-n // cols)
        for i, d in enumerate(self._icons):
            if self._drag and self._drag.get("moved") and self._drag["icon"] is d:
                continue
            col, row = divmod(i, per_col)
            d["cx"] = px(20) + col * px(116) + px(44)
            d["cy"] = px(14) + row * step + px(26)
            self._place_icon(d)

    # ---------------------------------------------------------- 开始菜单
    def _rebuild_start_menu(self):
        for w in self.start_menu.winfo_children():
            w.destroy()

        head = tk.Frame(self.start_menu, bg=PANEL_BG)
        head.pack(fill="x", padx=px(14), pady=(px(12), px(8)))
        logo = tk.Canvas(head, width=px(40), height=px(40), bg=PANEL_BG, highlightthickness=0)
        logo.pack(side="left")
        draw_logo(logo, px(40))
        titles = tk.Frame(head, bg=PANEL_BG)
        titles.pack(side="left", padx=px(10))
        tk.Label(titles, text="星云工作台", bg=PANEL_BG, fg="#edf4ff",
                 font=(UI_FONT, px(12), "bold")).pack(anchor="w")
        tk.Label(titles, text=f"{OS_NAME} {OS_VERSION} · 共 {len(self.apps)} 个应用",
                 bg=PANEL_BG, fg="#8ea3c6",
                 font=(UI_FONT, px(8))).pack(anchor="w")

        tk.Frame(self.start_menu, bg=PANEL_LINE, height=1).pack(fill="x", padx=px(12), pady=(px(2), px(4)))
        tk.Label(self.start_menu, text="所有应用", bg=PANEL_BG, fg="#8ea3c6",
                 font=(UI_FONT, px(8)), anchor="w", padx=px(14)).pack(fill="x", pady=(px(4), px(2)))

        n = len(self.apps)
        dw = self.desktop.winfo_width()
        dh = self.desktop.winfo_height()
        if dw < 50:
            dw = self.root.winfo_screenwidth()
        if dh < 50:
            dh = self.root.winfo_screenheight() - px(70)

        # ---- 先算清楚放不放得下：列宽、列数、是否要收掉说明文字
        cw = px(200)                       # 每列目标宽度
        chrome = px(146)                   # 页眉 + “所有应用” + 页脚 + 分割线
        max_cols = max(2, min(6, int((dw - px(20)) // cw)))
        rows_full = max(3, int((dh - chrome) // px(52)))
        cols_n = max(2, min(max_cols, math.ceil(n / rows_full)))
        compact = math.ceil(n / cols_n) * px(52) + chrome > dh - px(8)
        if compact:                        # 空间不够就只显示应用名，不显示说明
            rows_comp = max(3, int((dh - chrome) // px(34)))
            cols_n = max(2, min(max_cols, math.ceil(n / rows_comp)))
        self._menu_cols = cols_n
        self._menu_cw = cw

        cols = tk.Frame(self.start_menu, bg=PANEL_BG)
        cols.pack(fill="x", padx=px(4))
        frames = []
        for _ in range(cols_n):
            f = tk.Frame(cols, bg=PANEL_BG, width=cw)
            f.pack(side="left", fill="both", expand=True)
            f.pack_propagate(True)
            frames.append(f)
        per = max(1, math.ceil(n / cols_n))
        for i, (icon, name, launcher) in enumerate(self.apps):
            desc = APP_DESC.get(name)
            if not desc:
                meta = next((mm for mm in STORE_CATALOG.values() if mm["name"] == name), None)
                desc = meta["desc"] if meta else ""
            self._menu_item(icon, name, desc, launcher,
                            parent=frames[min(i // per, cols_n - 1)],
                            compact=compact, width=cw)

        tk.Frame(self.start_menu, bg=PANEL_LINE, height=1).pack(fill="x", padx=12, pady=(8, 6))
        foot = tk.Frame(self.start_menu, bg=PANEL_BG)
        foot.pack(fill="x", padx=px(12), pady=(0, px(10)))
        self._menu_item("⏻", "关机", "关闭本系统", self._shutdown,
                        fg="#ff9a9a", parent=foot, flat=True)
        tk.Label(foot, text=OS_VERSION, bg=PANEL_BG, fg="#5d6f8f",
                 font=(UI_FONT, px(8))).pack(side="right", padx=6)

    def _menu_item(self, icon, name, desc, cmd, fg=TASKBAR_FG, parent=None, flat=False,
                   compact=False, width=None):
        parent = parent or self.start_menu
        row = tk.Frame(parent, bg=PANEL_BG, cursor="hand2")
        row.pack(fill="x", padx=4, pady=0)
        if flat:
            t1 = tk.Label(row, text=f"{icon}  {name}", bg=PANEL_BG, fg=fg,
                          anchor="w", padx=px(10), pady=px(6),
                          font=(UI_FONT, px(9), "bold"))
            t1.pack(fill="x")
            widgets = (row, t1)
        else:
            t1 = tk.Label(row, text=f"{icon}  {name}", bg=PANEL_BG, fg=fg,
                          anchor="w", padx=px(10), font=(UI_FONT, px(9), "bold"))
            t1.pack(fill="x", pady=(px(3), 0))
            widgets = (row, t1)
            if not compact:
                if width:
                    desc = _ellipsis(desc, max(px(40), width - px(34)))
                t2 = tk.Label(row, text=desc, bg=PANEL_BG, fg="#8ea3c6",
                              anchor="w", padx=px(10), font=(UI_FONT, px(8)))
                t2.pack(fill="x", pady=(0, px(3)))
                widgets = (row, t1, t2)
            else:
                t1.pack_configure(pady=(px(4), px(4)))

        def enter(_e):
            for w in widgets:
                w.config(bg="#1a2a47")

        def leave(_e):
            for w in widgets:
                w.config(bg=PANEL_BG)

        for w in widgets:
            w.bind("<Enter>", enter)
            w.bind("<Leave>", leave)
            w.bind("<Button-1>", lambda e: self.launch(cmd))

    def toggle_start_menu(self):
        if self.start_menu.winfo_ismapped():
            self.hide_start_menu()
            return
        dw = self.desktop.winfo_width()
        if dw < 50:
            dw = self.root.winfo_screenwidth()
        want = getattr(self, "_menu_cols", 2) * getattr(self, "_menu_cw", px(200)) + px(20)
        self._close_popup()
        width = int(min(want, max(px(240), dw - px(14))))
        self.start_menu.place(x=px(6), rely=1.0, y=-px(6), anchor="sw", width=width)
        self.start_menu.update_idletasks()
        dh = self.desktop.winfo_height()
        if dh > 50:
            h = self.start_menu.winfo_reqheight()
            if h > dh - px(8):          # 实在放不下：贴顶放，至少从第一条开始能看全
                self.start_menu.place(x=px(6), y=px(4), rely=0, anchor="nw")
        self.start_menu.lift()

    def hide_start_menu(self):
        self.start_menu.place_forget()

    def launch(self, launcher):
        self.hide_start_menu()
        self._hide_search()
        self._close_popup()
        launcher()

    def _refresh_desktop(self):
        self._make_icons()
        self.redraw_wallpaper()
        self.notify("桌面已刷新", "↻")

    def _open_settings(self):
        self.launch(lambda: app_settings(self.desktop, self.taskbar, self))

    # ---------------------------------------------------------- 弹层 / 搜索
    def _close_popup(self):
        if self._popup is not None:
            try:
                self._popup.destroy()
            except tk.TclError:
                pass
        self._popup = None
        self._popup_kind = None

    def _new_popup(self, kind, width=None, anchor_x=-14):
        self._close_popup()
        panel = tk.Frame(self.desktop, bg=PANEL_BG, bd=0,
                         highlightbackground=PANEL_LINE, highlightthickness=1)
        panel.place(relx=1.0, rely=1.0, x=anchor_x, y=-px(12), anchor="se", width=width)
        panel.lift()
        self._popup = panel
        self._popup_kind = kind
        return panel

    # ---- 搜索
    def search_as_you_type(self, q):
        q = (q or "").strip().lower()
        if not q:
            self._hide_search()
            return
        self._search_matches = [(i, n, l) for i, n, l in self.apps if q in n.lower()][:8]
        try:
            self.taskbar.placeholder.place_forget()
            box_q = self.taskbar.query.get().strip().lower()
            if box_q != q:                     # 代码里调用时同步到输入框
                self.taskbar.entry.delete(0, "end")
                self.taskbar.entry.insert(0, q)
        except Exception:
            pass
        if self._search_panel is None:
            self._search_panel = tk.Frame(self.desktop, bg=PANEL_BG, bd=0,
                                          highlightbackground=PANEL_LINE, highlightthickness=1)
        box = self.taskbar.search
        try:
            bx = box.winfo_rootx() - self.desktop.winfo_rootx()
            bw = max(200, box.winfo_width())
        except tk.TclError:
            bx, bw = 150, 272
        self._search_panel.place(x=bx, rely=1.0, y=-10, anchor="sw", width=bw)
        for w in self._search_panel.winfo_children():
            w.destroy()
        if not self._search_matches:
            tk.Label(self._search_panel, text="没有匹配的应用", bg=PANEL_BG, fg="#8ea3c6",
                     font=(UI_FONT, px(9)), pady=10).pack(fill="x", padx=12)
            return
        tk.Label(self._search_panel, text="搜索结果", bg=PANEL_BG, fg="#7c90b3",
                 font=(UI_FONT, px(8)), anchor="w",
                 padx=12, pady=4).pack(fill="x")
        for icon, name, launcher in self._search_matches:
            row = tk.Frame(self._search_panel, bg=PANEL_BG, cursor="hand2")
            row.pack(fill="x", padx=6, pady=1)
            lb = tk.Label(row, text=f"{icon}   {name}", bg=PANEL_BG, fg="#e8f0ff",
                          anchor="w", padx=8, pady=6,
                          font=(UI_FONT, px(9)))
            lb.pack(fill="x")

            def enter(_e, rr=row, ll=lb):
                rr.config(bg="#1a2a47"); ll.config(bg="#1a2a47")

            def leave(_e, rr=row, ll=lb):
                rr.config(bg=PANEL_BG); ll.config(bg=PANEL_BG)

            def click(_e, lc=launcher):
                self.taskbar.clear_search()
                self.launch(lc)

            for w in (row, lb):
                w.bind("<Enter>", enter)
                w.bind("<Leave>", leave)
                w.bind("<Button-1>", click)
        self._search_panel.lift()

    def _hide_search(self):
        if self._search_panel is not None:
            try:
                self._search_panel.destroy()
            except tk.TclError:
                pass
        self._search_panel = None
        self._search_matches = []

    def search_enter(self):
        if self._search_matches:
            launcher = self._search_matches[0][2]
            self.taskbar.clear_search()
            self.launch(launcher)

    # ---- 通知
    def notify(self, text, icon="✦"):
        self.notifications.insert(0, (icon, text, time.strftime("%H:%M")))
        del self.notifications[24:]
        self._unread += 1
        self.taskbar.set_badge(self._unread)
        self._toast(icon, text)

    def _toast(self, icon, text):
        if len(self._toasts) >= 3:
            old = self._toasts.pop(0)
            try:
                old.destroy()
            except tk.TclError:
                pass
        f = tk.Frame(self.desktop, bg="#0f1a2e", highlightbackground="#2c4370",
                     highlightthickness=1)
        row = tk.Frame(f, bg="#0f1a2e")
        row.pack(fill="x", padx=12, pady=8)
        tk.Label(row, text=icon, bg="#0f1a2e", fg="#8fc2ff",
                 font=(EMOJI_FONT, px(11))).pack(side="left")
        tk.Label(row, text=text, bg="#0f1a2e", fg="#e8f1ff", justify="left",
                 wraplength=230, font=(UI_FONT, px(9))).pack(side="left", padx=8)
        self._toasts.append(f)
        self._reflow_toasts()
        self.root.after(3300, lambda: self._kill_toast(f))

    def _kill_toast(self, f):
        if f in self._toasts:
            self._toasts.remove(f)
        try:
            f.destroy()
        except tk.TclError:
            pass
        self._reflow_toasts()

    def _reflow_toasts(self):
        for i, f in enumerate(reversed(self._toasts)):
            try:
                f.place(relx=1.0, rely=1.0, x=-16, y=-14 - i * 62, anchor="se")
            except tk.TclError:
                pass

    def toggle_notifications(self):
        if self._popup_kind == "notify":
            self._close_popup()
            return
        self._unread = 0
        self.taskbar.set_badge(0)
        panel = self._new_popup("notify", width=px(320), anchor_x=-px(12))

        def clear_all():
            self.notifications.clear()
            self.taskbar.set_badge(0)
            self._close_popup()
            self.toggle_notifications()

        head = tk.Frame(panel, bg=PANEL_BG)
        head.pack(fill="x", padx=12, pady=(10, 4))
        tk.Label(head, text="通知中心", bg=PANEL_BG, fg="#edf4ff",
                 font=(UI_FONT, px(11), "bold")).pack(side="left")
        tk.Button(head, text="清空", relief="flat", bd=0, bg=PANEL_BG, fg="#8ea3c6",
                  highlightthickness=0,
                  activebackground="#1a2a47", activeforeground="#e8f0ff",
                  font=(UI_FONT, px(8)), cursor="hand2",
                  command=clear_all).pack(side="right")
        tk.Frame(panel, bg=PANEL_LINE, height=1).pack(fill="x", padx=10)
        body = tk.Frame(panel, bg=PANEL_BG)
        body.pack(fill="both", expand=True, padx=8, pady=6)
        if not self.notifications:
            tk.Label(body, text="暂无通知", bg=PANEL_BG, fg="#65799c",
                     font=(UI_FONT, px(9))).pack(pady=18)
        for icon, text, t in self.notifications[:6]:
            row = tk.Frame(body, bg=PANEL_BG)
            row.pack(fill="x", pady=3)
            tk.Label(row, text=icon, bg=PANEL_BG, fg="#8fc2ff",
                     font=(EMOJI_FONT, px(10))).pack(side="left", anchor="n")
            box = tk.Frame(row, bg=PANEL_BG)
            box.pack(side="left", fill="x", expand=True, padx=6)
            tk.Label(box, text=text, bg=PANEL_BG, fg="#dbe6fa", justify="left",
                     wraplength=220, anchor="w",
                     font=(UI_FONT, px(9))).pack(fill="x")
            tk.Label(box, text=t, bg=PANEL_BG, fg="#5f7295",
                     font=(UI_FONT, px(7)), anchor="w").pack(fill="x")

    # ---- 时钟 / 日历
    def toggle_calendar(self):
        if self._popup_kind == "cal":
            self._close_popup()
            return
        now = time.localtime()
        state = {"y": now.tm_year, "m": now.tm_mon}
        panel = self._new_popup("cal", width=px(330), anchor_x=-px(12))

        head = tk.Frame(panel, bg=PANEL_BG)
        head.pack(fill="x", padx=14, pady=(10, 2))
        tk.Label(head, text=time.strftime("%H:%M"), bg=PANEL_BG, fg="#ffffff",
                 font=("Segoe UI", px(18), "bold")).pack(anchor="w")
        tk.Label(head, text=time.strftime("%Y 年 %m 月 %d 日  星期") +
                 "一二三四五六日"[now.tm_wday], bg=PANEL_BG, fg="#9db2d4",
                 font=(UI_FONT, px(9))).pack(anchor="w")

        bar = tk.Frame(panel, bg=PANEL_BG)
        bar.pack(fill="x", padx=10, pady=(6, 2))
        title = tk.Label(bar, text="", bg=PANEL_BG, fg="#e8f0ff",
                         font=(UI_FONT, px(10), "bold"))
        grid = tk.Frame(panel, bg=PANEL_BG)
        grid.pack(padx=10, pady=(2, 8))

        def shift(delta):
            m = state["m"] + delta
            state["y"] += (m - 1) // 12
            state["m"] = (m - 1) % 12 + 1
            render()

        def nav_btn(txt, cmd):
            b = tk.Button(bar, text=txt, relief="flat", bd=0, bg=PANEL_BG, fg="#9db2d4",
                          activebackground="#1a2a47", activeforeground="white",
                          font=("Segoe UI", px(11)), cursor="hand2", command=cmd, padx=8)
            b.pack(side="left")

        nav_btn("‹", lambda: shift(-1))
        title.pack(side="left", expand=True)
        nav_btn("›", lambda: shift(1))

        def render():
            title.config(text=f"{state['y']} 年 {state['m']} 月")
            for w in grid.winfo_children():
                w.destroy()
            for c, name in enumerate(("一", "二", "三", "四", "五", "六", "日")):
                tk.Label(grid, text=name, bg=PANEL_BG, fg="#7288ab", width=4,
                         font=(UI_FONT, px(8), "bold")).grid(row=0, column=c, pady=2)
            today = time.localtime()
            for r, week in enumerate(cal_mod.monthcalendar(state["y"], state["m"]), start=1):
                for c, day in enumerate(week):
                    is_today = (day == today.tm_mday and state["m"] == today.tm_mon
                                and state["y"] == today.tm_year)
                    cell = tk.Label(grid, text=str(day) if day else "", width=4, height=1,
                                    bg=ACCENT if is_today else PANEL_BG,
                                    fg="#ffffff" if is_today else "#c6d4ea",
                                    font=(UI_FONT, px(9)))
                    cell.grid(row=r, column=c, padx=1, pady=1)

        render()
        tk.Button(panel, text="打开日历应用", relief="flat", bd=0, bg=PANEL_BG,
                  highlightthickness=0,
                  fg="#8fc2ff", activebackground="#1a2a47", activeforeground="white",
                  font=(UI_FONT, px(9)), cursor="hand2", pady=6,
                  command=lambda: self.launch(
                      lambda: app_calendar(self.desktop, self.taskbar, self))).pack(fill="x", padx=10, pady=(0, 8))

    # ---------------------------------------------------------- 时钟
    def _tick(self):
        now = time.localtime()
        try:
            # 窄屏（手机竖屏）只显示日期，周几会顶到菜单图标
            w = self.desktop.winfo_width()
            narrow = (w > 40 and w / max(0.1, UI_SCALE) < 660)
            date = time.strftime("%m/%d", now)
            if not narrow:
                date += " 周" + "一二三四五六日"[now.tm_wday]
            self.taskbar.set_clock(time.strftime("%H:%M", now), date)
        except tk.TclError:
            return
        self.root.after(1000, self._tick)

    # ---------------------------------------------------------- 菜单 / 关机
    # ---------------------------------------------------------- 触屏长按
    def _lp_press(self, e):
        self._lp_cancel()
        self._lp_fired = False
        self._lp = {"x": e.x, "y": e.y}
        self._lp_job = self.root.after(
            LONG_PRESS_MS, lambda x=e.x, y=e.y: self._lp_arm(x, y))

    def _lp_arm(self, x, y):
        """按够时间了：记下位置，等手指抬起再弹菜单。
        抬手指那一刻就弹会被同一次抬起当成选择，误点菜单第一项。"""
        self._lp_job = None
        self._lp = None
        self._lp_armed = True
        self._lp_at = (x, y)
        d = self._icon_at(x, y)
        if d is not None:                    # 按住图标时先给它底板高亮
            self._lp_icon = d
            self._icon_hover(d, True)

    def _lp_motion(self, e):
        lp = self._lp
        if lp is None:
            return
        if abs(e.x - lp["x"]) + abs(e.y - lp["y"]) > 14:
            self._lp_cancel()

    def _lp_release(self, _e=None):
        armed = getattr(self, "_lp_armed", False)
        at = getattr(self, "_lp_at", (0, 0))
        icon = getattr(self, "_lp_icon", None)
        self._lp_icon = None
        self._lp_cancel()
        if icon is not None:
            self._icon_hover(icon, False)
        if not armed:
            return
        self._lp_fired = True          # 别让这次抬起再去点开图标
        d = self._icon_at(at[0], at[1])
        if d is not None:
            self._icon_menu(d, at[0], at[1])
        else:
            self._lp_menu(at[0], at[1])

    def _lp_cancel(self):
        job = self._lp_job
        self._lp_job = None
        self._lp = None
        self._lp_armed = False
        if job:
            try:
                self.root.after_cancel(job)
            except tk.TclError:
                pass

    def _icon_menu(self, d, x, y):
        """长按桌面图标弹出的应用菜单（打开 / 属性 / 移入回收站）。"""
        self.hide_start_menu()
        self._hide_search()
        self._close_popup()
        m = tk.Menu(self.root, tearoff=0, bg="#131c2c", fg="#e8f0ff",
                    activebackground="#2f6be0", activeforeground="#ffffff",
                    bd=0, relief="flat", font=(UI_FONT, px(10)))
        m.add_command(label=f"打开「{d['name']}」",
                      command=lambda: self.launch(d["launcher"]))
        m.add_command(label="属性", command=lambda: self._icon_props(d))
        if d["name"] not in getattr(self, "core_names", ()):
            m.add_separator()
            m.add_command(label="移入回收站",
                          command=lambda: self._drop_on_recycle(d["name"]))
        rx, ry = self.bg.winfo_rootx() + x, self.bg.winfo_rooty() + y
        try:
            mw, mh = m.winfo_reqwidth(), m.winfo_reqheight()
            rx = min(rx, max(0, self.root.winfo_screenwidth() - mw - px(6)))
            ry = min(ry, max(0, self.root.winfo_screenheight() - mh - px(6)))
        except tk.TclError:
            pass
        try:
            m.tk_popup(max(0, rx + px(62)), max(0, ry + px(2)))
        finally:
            m.grab_release()

    def _icon_props(self, d):
        app_id = next((a for a, mm in STORE_CATALOG.items()
                       if mm["name"] == d["name"]), None)
        kind = "系统内置" if d["name"] in getattr(self, "core_names", ()) else "商店安装"
        desc = STORE_CATALOG[app_id]["desc"] if app_id else "星云 OS 内置应用"
        messagebox.showinfo("应用属性",
                            f"名称：{d['name']}\n类型：{kind}\n版本：{OS_VERSION}\n说明：{desc}")

    def _lp_menu(self, x, y):
        """在手指位置弹出桌面菜单（长按触发，等价于右键）。"""
        self.hide_start_menu()
        self._hide_search()
        self._close_popup()
        rx, ry = self.bg.winfo_rootx() + x, self.bg.winfo_rooty() + y
        try:
            mw, mh = self.ctx.winfo_reqwidth(), self.ctx.winfo_reqheight()
            rx = min(rx, max(0, self.root.winfo_screenwidth() - mw - px(8)))
            ry = min(ry, max(0, self.root.winfo_screenheight() - mh - px(8)))
        except tk.TclError:
            pass
        try:
            self.ctx.tk_popup(max(0, rx), max(0, ry))
        finally:
            self.ctx.grab_release()

    def _desktop_menu(self, e):
        self.hide_start_menu()
        self._close_popup()
        try:
            self.ctx.tk_popup(e.x_root, e.y_root)
        finally:
            self.ctx.grab_release()

    def _show_menu_btn(self):
        self.hide_start_menu()
        self._hide_search()
        x = self.taskbar.menu.winfo_rootx()
        y = self.taskbar.menu.winfo_rooty()
        try:
            self.ctx.tk_popup(x, y - 130)
        finally:
            self.ctx.grab_release()

    def _about(self):
        self.launch(lambda: app_about_system(self))

    def _shutdown(self):
        self.hide_start_menu()
        if messagebox.askyesno("关机", f"确定要关闭 {OS_NAME} 吗？"):
            self.root.destroy()

    # ---------------------------------------------------------- 开机画面
    def _boot_screen(self):
        boot = tk.Frame(self.root, bg="#050d1c")
        boot.place(relx=0, rely=0, relwidth=1, relheight=1)
        stage = tk.Canvas(boot, bg="#050d1c", highlightthickness=0)
        stage.place(relx=0, rely=0, relwidth=1, relheight=1)
        logo = tk.Canvas(boot, width=96, height=96, highlightthickness=0, bg="#050d1c")
        logo.place(relx=0.5, rely=0.36, anchor="center")
        draw_logo(logo, 96)
        tk.Label(boot, text=OS_NAME, bg="#050d1c", fg="#f4f9ff",
                 font=(UI_FONT, px(20), "bold")).place(relx=0.5, rely=0.51, anchor="center")
        tk.Label(boot, text=f"{OS_NAME_EN} {OS_VERSION}", bg="#050d1c", fg="#9fc4ef",
                 font=(UI_FONT, px(11))).place(relx=0.5, rely=0.59, anchor="center")
        bar = tk.Canvas(boot, width=240, height=6, highlightthickness=0, bg="#16233c")
        bar.place(relx=0.5, rely=0.68, anchor="center")
        fill = bar.create_rectangle(0, 0, 0, 6, fill="#4f8cff", outline="")
        status = tk.Label(boot, text="正在启动…", bg="#050d1c", fg="#7f93b5",
                          font=(UI_FONT, px(9)))
        status.place(relx=0.5, rely=0.74, anchor="center")
        boot.lift()
        steps = ["正在加载内核…", "正在挂载桌面…", "正在绘制壁纸…", "即将完成…"]
        state = {"p": 0.0}

        def tick():
            if not boot.winfo_exists():
                return
            state["p"] = min(1.0, state["p"] + 0.045)
            bar.coords(fill, 0, 0, 240 * state["p"], 6)
            status.config(text=steps[min(len(steps) - 1, int(state["p"] * len(steps)))])
            if state["p"] >= 1.0:
                boot.destroy()
                self._tick()
            else:
                self.root.after(60, tick)

        tick()


def main():
    global EMOJI_FONT, UI_FONT, MONO_FONT, UI_SCALE, HAS_EMOJI_FONT
    root = tk.Tk()
    try:
        root.iconbitmap(os.path.join(_asset_dir(), "NebulaOS.ico"))
    except Exception:
        pass
    # 界面比例：按屏幕「长边」对 1280 放大，横竖屏都用同一套尺寸，
    # 旋转屏幕时不会突然变身；手机竖屏 1080×2160 也能拿到 1.69 倍。
    sw, sh = root.winfo_screenwidth(), root.winfo_screenheight()
    UI_SCALE = max(1.0, min(1.85, max(sw, sh) / 1280.0))
    fams = set(tkfont.families())

    for f in ("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC",
              "Noto Sans CJK SC", "Source Han Sans SC", "Noto Sans CJK JP",
              "WenQuanYi Micro Hei", "Droid Sans Fallback"):
        if f in fams:
            UI_FONT = f
            break
    else:
        UI_FONT = "TkDefaultFont"

    for f in ("Consolas", "Menlo", "DejaVu Sans Mono", "Courier New"):
        if f in fams:
            MONO_FONT = f
            break
    else:
        MONO_FONT = "TkFixedFont"

    # 只挑单色符号字体：彩色 emoji 位图字体在部分 Tk 8.6 构建上会崩溃
    HAS_EMOJI_FONT = False
    for f in ("Segoe UI Emoji", "Segoe UI Symbol", "Symbola", "Noto Emoji",
              "Noto Sans Symbols2", "Droid Sans", "DejaVu Sans"):
        if f in fams:
            EMOJI_FONT = f
            HAS_EMOJI_FONT = True
            break
    if not HAS_EMOJI_FONT:
        EMOJI_FONT = UI_FONT       # 安卓常见：没有符号字体，图标改用汉字首字

    WinShell(root)
    root.mainloop()


if __name__ == "__main__":
    main()
