# -*- coding: utf-8 -*-
"""星云 OS · Nebula OS  v0.1 内测版（Kivy / GPU 渲染）
桌面 · 任务栏 · 图标 · 长按菜单 · 开始菜单 · 计算器 / 记事本窗口
"""
import os
import time

from kivy.app import App
from kivy.clock import Clock
from kivy.core.text import LabelBase
from kivy.core.window import Window
from kivy.graphics import Color, Rectangle, RoundedRectangle, Line, Ellipse
from kivy.metrics import dp, sp
from kivy.uix.floatlayout import FloatLayout
from kivy.uix.gridlayout import GridLayout
from kivy.uix.image import Image
from kivy.uix.label import Label
from kivy.uix.textinput import TextInput
from kivy.uix.widget import Widget

HERE = os.path.dirname(os.path.abspath(__file__))
FONT_FILE = os.path.join(HERE, "assets", "cjk.ttf")
if os.path.isfile(FONT_FILE):
    LabelBase.register(name="CJK", fn_regular=FONT_FILE)
    FONT = "CJK"
else:
    FONT = "Roboto"

TASKBAR = "#0d1420"
PANEL = "#0e1728"
ACCENT = "#4a9eff"
LINE = "#243146"
TEXT = "#e8f0ff"
MUTED = "#9fb0c8"

APPS = [
    ("此电脑", "文件管理器", "explorer"),
    ("记事本", "编辑与保存文本", "notepad"),
    ("计算器", "四则运算", "calc"),
    ("画图", "自由绘画", "paint"),
    ("扫雷", "经典小游戏", "mine"),
    ("设置", "壁纸与信息", "settings"),
    ("应用商店", "安装新应用", "store"),
    ("回收站", "已卸载应用", "trash"),
    ("日历", "月历视图", "calendar"),
]


def rgba(hexs, a=1.0):
    hexs = hexs.lstrip("#")
    r, g, b = (int(hexs[i:i + 2], 16) / 255.0 for i in (0, 2, 4))
    return (r, g, b, a)


def label(text, size=12, color=TEXT, bold=False, **kw):
    return Label(text=text, font_name=FONT, font_size=sp(size),
                 color=rgba(color), bold=bold, **kw)


# ---------------------------------------------------------------- 桌面图标
def _mix(hexs, a=1.0):
    return rgba(hexs, a)


class DeskIcon(FloatLayout):
    """一个桌面图标：矢量小图标 + 名称，轻点打开 / 长按菜单"""

    def __init__(self, name, desc, key, opener, on_long, **kw):
        super().__init__(size_hint=(None, None), size=(dp(88), dp(108), ), **kw)
        self.app_name, self.app_desc, self.key = name, desc, key
        self.opener, self.on_long = opener, on_long
        self._lp = None
        self._fired = False
        self._start = (0, 0)
        self.tile = Widget(size_hint=(None, None), size=(dp(56), dp(56)))
        self.caption = label(name, 12, "#ffffff", bold=True,
                             size_hint=(None, None), halign="center")
        self.add_widget(self.tile)
        self.add_widget(self.caption)
        self._key = key
        self.bind(pos=self._place, size=self._place)
        self._place()

    # ---- 图标矢量绘制
    def _paint(self):
        key = self._key
        cv = self.tile.canvas
        cv.clear()
        w = dp(56)
        f = w / 56.0
        with cv:
            tile = self.tile

            def R(x, y, ww, hh, r=0, col="#4a9eff", a=1.0):
                Color(*rgba(col, a))
                if r:
                    RoundedRectangle(pos=(tile.x + x * f, tile.y + y * f),
                                     size=(ww * f, hh * f), radius=[r * f])
                else:
                    Rectangle(pos=(tile.x + x * f, tile.y + y * f),
                              size=(ww * f, hh * f))

            def L(pts, width=1.2, col="#4a9eff", a=1.0):
                Color(*rgba(col, a))
                Line(points=[c for p in pts for c in (tile.x + p[0] * f, tile.y + p[1] * f)],
                     width=width * f, close=False)

            def E(cx, cy, rx, ry, col="#4a9eff", a=1.0):
                Color(*rgba(col, a))
                Ellipse(pos=(tile.x + (cx - rx) * f, tile.y + (cy - ry) * f),
                        size=(2 * rx * f, 2 * ry * f))

            # 底板
            R(2, 2, 52, 52, r=11, col="#152238", a=0.92)
            Color(*rgba("#5aa9ff", 0.55))
            Line(rectangle=(tile.x + 2 * f, tile.y + 2 * f, 52 * f, 52 * f),
                 width=1.0 * f)

            if key == "explorer":                       # 显示器 + 底座
                R(13, 30, 30, 19, r=3, col="#7fb6ff", a=0.95)
                R(17, 34, 22, 11, r=1, col="#0f1b2d", a=1)
                R(25, 24, 6, 6, col="#7fb6ff", a=0.95)
                R(18, 19, 20, 4, r=2, col="#7fb6ff", a=0.95)
            elif key == "notepad":                      # 纸张 + 文字行
                R(16, 13, 24, 30, r=3, col="#e8f0ff", a=0.95)
                for i, yy in enumerate((35, 29, 23)):
                    R(20, yy, 16 if i < 2 else 10, 2, r=1, col="#2f6be0", a=0.9)
            elif key == "calc":                         # 屏幕 + 键盘点阵
                R(14, 36, 28, 10, r=2, col="#0f1b2d", a=1)
                R(18, 39, 18, 4, col="#9ad1ff", a=0.9)
                for cx in (19, 28, 37):
                    for cy in (27, 19):
                        R(cx - 3, cy - 3, 6, 6, r=1, col="#7fb6ff", a=0.9)
            elif key == "paint":                        # 画笔 + 色点
                L([(16, 18), (38, 38)], 5, "#7fb6ff", 0.95)
                L([(38, 38), (42, 42)], 3, "#c9e3ff", 1)
                E(17, 40, 5, 5, "#7fb6ff", 0.35)
                E(24, 14, 3, 3, "#9ad1ff", 0.8)
            elif key == "mine":                         # 地雷
                E(28, 28, 9, 9, "#0f1b2d", 1)
                E(28, 28, 7, 7, "#7fb6ff", 0.95)
                for a, b in (((28, 41), (28, 45)), ((28, 15), (28, 11)),
                             ((41, 28), (45, 28)), ((15, 28), (11, 28))):
                    L([a, b], 2, "#7fb6ff", 0.9)
            elif key == "settings":                     # 齿轮（圆 + 齿）
                E(28, 28, 9, 9, "#7fb6ff", 0.95)
                E(28, 28, 4, 4, "#152238", 1)
                for ang in range(0, 360, 45):
                    import math
                    x1 = 28 + 11 * math.cos(math.radians(ang))
                    y1 = 28 + 11 * math.sin(math.radians(ang))
                    x2 = 28 + 14 * math.cos(math.radians(ang))
                    y2 = 28 + 14 * math.sin(math.radians(ang))
                    L([(x1, y1), (x2, y2)], 2, "#7fb6ff", 0.9)
            elif key == "store":                        # 购物袋
                R(15, 16, 26, 24, r=3, col="#7fb6ff", a=0.95)
                for xx in (22, 34):
                    L([(xx, 16), (xx, 34)], 1.0, "#152238", 0.55)
            elif key == "trash":                        # 回收站
                R(18, 20, 20, 24, r=2, col="#7fb6ff", a=0.9)
                R(15, 15, 26, 4, r=2, col="#9ad1ff", a=0.95)
                for xx in (23, 28, 33):
                    L([(xx, 23), (xx, 40)], 1.0, "#152238", 0.6)
            elif key == "calendar":                     # 日历
                R(13, 14, 30, 28, r=3, col="#e8f0ff", a=0.95)
                R(13, 34, 30, 8, r=2, col="#2f6be0", a=0.95)
                for xx in (20, 27, 34):
                    R(xx, 20, 4, 4, r=1, col="#2f6be0", a=0.55)
                R(20, 27, 4, 4, r=1, col="#2f6be0", a=0.55)
                R(27, 27, 4, 4, r=1, col="#2f6be0", a=0.55)
            else:
                R(16, 16, 24, 24, r=4, col="#7fb6ff", a=0.95)


    def _place(self, *a):
        if not hasattr(self, "tile"):
            return
        t = dp(56)
        self.tile.size = (t, t)
        self.tile.pos = (self.x + (self.width - t) / 2.0, self.y + dp(38))
        self._paint()
        self.caption.size = (self.width, dp(24))
        self.caption.pos = (self.x, self.y + dp(10))
        self.caption.text_size = (self.width, dp(24))

    def on_size(self, *a):
        if hasattr(self, "tile"):
            self._place()

    def on_touch_down(self, touch):
        if not self.collide_point(*touch.pos):
            return False
        self._start = touch.pos
        self._fired = False
        self._lp = Clock.schedule_once(lambda dt: self._fire(touch), 0.48)
        return True

    def on_touch_move(self, touch):
        if self._lp and abs(touch.x - self._start[0]) + abs(touch.y - self._start[1]) > dp(14):
            self._cancel()
        return True

    def on_touch_up(self, touch):
        fired = self._fired
        self._cancel()
        if not fired:
            self.opener()
        return True

    def _fire(self, touch):
        self._lp = None
        self._fired = True
        self.on_long(self, touch.pos)

    def _cancel(self):
        if self._lp:
            self._lp.cancel()
            self._lp = None


# ---------------------------------------------------------------- 窗口
class AppWindow(FloatLayout):
    TITLE_H = dp(34)

    def __init__(self, title, w, h, **kw):
        super().__init__(size_hint=(None, None), size=(w, h), **kw)
        self._drag = None
        with self.canvas.before:
            Color(*rgba("#0e1728", 1.0))
            self._bg = RoundedRectangle(radius=[dp(10)])
            Color(*rgba("#1b2942", 1.0))
            self._band = RoundedRectangle(radius=[dp(10), dp(10), 0, 0])
            Color(*rgba("#2a3b57"))
            self._line = Line(width=1)
        self.bind(pos=self._redraw, size=self._redraw)
        self.title = label(title, 13, TEXT, bold=True, size_hint=(None, None),
                           pos_hint={"top": 1, "x": 0}, halign="left", valign="middle")
        self.btn_close = label("×", 18, TEXT, size_hint=(None, None),
                               pos_hint={"top": 1, "right": 1})
        self.btn_close.bind(on_touch_down=self._tap_close)
        self.body = FloatLayout(size_hint=(1, None), pos_hint={"x": 0, "y": 0})
        self.add_widget(self.body)
        self.add_widget(self.title)
        self.add_widget(self.btn_close)
        self.bind(pos=self._place, size=self._place)
        self._place()
        self._redraw()

    def _place(self, *a):
        self.title.size = (self.width - dp(56), self.TITLE_H)
        self.title.text_size = (self.width - dp(56), self.TITLE_H)
        self.title.pos = (self.x + dp(12), (self.y + self.height) - self.TITLE_H)
        self.btn_close.size = (dp(40), self.TITLE_H)
        self.btn_close.text_size = (dp(40), self.TITLE_H)
        self.btn_close.pos = ((self.x + self.width) - dp(40), (self.y + self.height) - self.TITLE_H)
        self.body.size = (self.width, self.height - self.TITLE_H)
        self.body.pos = (self.x, self.y)

    def _redraw(self, *a):
        self._bg.pos, self._bg.size = self.pos, self.size
        self._band.pos = (self.x, self.y + self.height - self.TITLE_H)
        self._band.size = (self.width, self.TITLE_H)
        self._line.points = [self.x, self.y + self.height - self.TITLE_H,
                             self.x + self.width, self.y + self.height - self.TITLE_H]

    def _tap_close(self, *a):
        return True

    def on_touch_down(self, touch):
        if self.btn_close.collide_point(*touch.pos):
            self.dismiss()
            return True
        if touch.y > (self.y + self.height) - self.TITLE_H and self.collide_point(*touch.pos):
            self._drag = (touch.x - self.x, touch.y - self.y)
            return True
        return super().on_touch_down(touch)

    def on_touch_move(self, touch):
        if self._drag:
            x = touch.x - self._drag[0]
            y = touch.y - self._drag[1]
            self.x = min(max(x, 0), Window.width - self.width)
            self.y = min(max(y, 0), Window.height - self.height)
            return True
        return super().on_touch_move(touch)

    def on_touch_up(self, touch):
        self._drag = None
        return super().on_touch_up(touch)

    def dismiss(self):
        if self.parent:
            self.parent.remove_widget(self)


# ---------------------------------------------------------------- 计算器
class CalcWindow(AppWindow):
    def __init__(self, **kw):
        super().__init__("计算器", dp(320), dp(420), **kw)
        self.expr = ""
        self.screen = label("0", 22, TEXT, bold=True, halign="right",
                            size_hint=(None, None))
        self.screen.text_size = (dp(300), None)
        self.pad = GridLayout(cols=4, spacing=dp(4), size_hint=(None, None))
        keys = ["C", "←", "%", "÷", "7", "8", "9", "×",
                "4", "5", "6", "-", "1", "2", "3", "+", "(", "0", ")", "="]
        for k in keys:
            b = label(k, 16, TEXT, bold=True)
            b.border = (0, 0, 0, 0)
            b.bind(on_touch_down=lambda inst, t, kk=k: self._key(kk) or True
                   if inst.collide_point(*t.pos) else False)
            self.pad.add_widget(b)
        self.body.add_widget(self.screen)
        self.body.add_widget(self.pad)
        self.bind(pos=self._lay, size=self._lay)

    def _lay(self, *a):
        self.screen.size = (self.width - dp(24), dp(56))
        self.screen.pos = (self.x + dp(12), (self.y + self.height) - dp(34) - dp(60))
        self.pad.size = (self.width - dp(24), self.height - dp(34) - dp(70))
        self.pad.pos = (self.x + dp(12), self.y + dp(10))

    def _key(self, k):
        if k == "C":
            self.expr = ""
        elif k == "⌫":
            self.expr = self.expr[:-1]
        elif k == "=":
            self.expr = self._eval(self.expr)
        else:
            self.expr += {"÷": "/", "×": "*"}.get(k, k)
        self.screen.text = self.expr or "0"

    @staticmethod
    def _eval(s):
        try:
            allowed = set("0123456789+-*/().% ")
            if not set(s) <= allowed or not s:
                return "错误"
            v = eval(s.replace("%", "/100"), {"__builtins__": {}}, {})
            return str(round(v, 8)).rstrip("0").rstrip(".") if isinstance(v, float) else str(v)
        except Exception:
            return "错误"


# ---------------------------------------------------------------- 记事本
class NoteWindow(AppWindow):
    def __init__(self, **kw):
        super().__init__("记事本", dp(360), dp(380), **kw)
        self.input = TextInput(text="", font_name=FONT, font_size=sp(13),
                               background_color=rgba("#ffffff"),
                               foreground_color=rgba("#152238"),
                               cursor_color=rgba("#2f6be0"),
                               size_hint=(None, None))
        self.body.add_widget(self.input)
        self.bind(pos=self._lay, size=self._lay)

    def _lay(self, *a):
        self.input.size = (self.width - dp(16), self.height - dp(34) - dp(16))
        self.input.pos = (self.x + dp(8), self.y + dp(8))


# ---------------------------------------------------------------- 任务栏
class Taskbar(FloatLayout):
    H = dp(56)

    def __init__(self, shell, **kw):
        super().__init__(size_hint=(1, None), height=self.H, **kw)
        self.shell = shell
        self._start_hover = False
        with self.canvas.before:
            Color(*rgba(TASKBAR))
            self._bg = Rectangle()
            Color(*rgba(LINE))
            self._top = Rectangle()
        self.start_bg = Widget(size_hint=(None, None), size=(dp(84), dp(44)))
        with self.start_bg.canvas:
            Color(*rgba("#1a2740", 0.92))
            self._sbg = RoundedRectangle(radius=[dp(8)])
            Color(*rgba("#4a9eff", 0.45))
            self._sline = Line(width=1)
        self.search_bg = Widget(size_hint=(None, None), size=(dp(250), dp(40)))
        with self.search_bg.canvas:
            Color(*rgba("#131e31", 0.92))
            self._qbg = RoundedRectangle(radius=[dp(10)])
            Color(*rgba("#2a3b57"))
            self._ql = Line(width=1)
            Color(*rgba("#8fa8c8", 0.9))
            self._q1 = Ellipse(size=(dp(9), dp(9)))
            self._q2 = Line(width=1.2)
        self.start_lbl = label("开始", 13, TEXT, bold=True,
                               size_hint=(None, None))
        self.search_lbl = label("搜索应用、功能", 12, MUTED,
                                size_hint=(None, None))
        self.time_lbl = label("--:--", 15, TEXT, bold=True,
                              halign="right", size_hint=(None, None))
        self.date_lbl = label("", 10, MUTED, halign="right",
                              size_hint=(None, None))
        self.menu_lbl = label("☰", 18, TEXT, size_hint=(None, None))
        self.add_widget(self.start_bg)
        self.add_widget(self.search_bg)
        for w in (self.start_lbl, self.search_lbl, self.time_lbl,
                  self.date_lbl, self.menu_lbl):
            self.add_widget(w)
        self.start_lbl.bind(on_touch_down=self._tap_start)
        self.menu_lbl.bind(on_touch_down=lambda i, t: self.shell.toggle_start() or True)
        self.bind(pos=self._lay, size=self._lay)
        self._lay()
        Clock.schedule_interval(self._tick, 1)
        self._tick(0)

    def _lay(self, *a):
        self._bg.pos, self._bg.size = self.pos, self.size
        self._top.pos, self._top.size = (self.x, (self.y + self.height) - dp(1)), (self.width, dp(1))
        h = self.H
        sb = (dp(84), h - dp(12))
        self.start_bg.size = sb
        self.start_bg.pos = (self.x + dp(8), self.y + dp(6))
        self._sbg.pos, self._sbg.size = self.start_bg.pos, sb
        self._sline.points = [self.start_bg.x, self.start_bg.y,
                              self.start_bg.x + sb[0], self.start_bg.y,
                              self.start_bg.x + sb[0], self.start_bg.y + sb[1],
                              self.start_bg.x, self.start_bg.y + sb[1],
                              self.start_bg.x, self.start_bg.y]
        self.start_lbl.size = (dp(84), h)
        self.start_lbl.pos = (self.x + dp(8), self.y)
        qb = (min(dp(260), self.width * 0.34), h - dp(14))
        self.search_bg.size = qb
        self.search_bg.pos = (self.x + dp(100), self.y + dp(7))
        self._qbg.pos, self._qbg.size = self.search_bg.pos, qb
        self._q1.pos = (self.search_bg.x + dp(12), self.search_bg.y + (qb[1] - dp(9)) / 2.0 + dp(1))
        x0 = self.search_bg.x + dp(12) + dp(8)
        y0 = self.search_bg.y + (qb[1] - dp(9)) / 2.0 + dp(2)
        self._q2.points = [x0, y0 - dp(1), x0 + dp(6), y0 - dp(7)]
        self.search_lbl.size = (qb[0] - dp(36), qb[1])
        self.search_lbl.pos = (self.search_bg.x + dp(30), self.search_bg.y)
        self.search_lbl.text_size = (qb[0] - dp(36), qb[1])
        self.search_lbl.valign = "middle"
        self.time_lbl.size = (dp(70), h - dp(6))

        self.time_lbl.pos = ((self.x + self.width) - dp(140), self.y + dp(8))
        self.date_lbl.size = (dp(70), dp(14))
        self.date_lbl.pos = ((self.x + self.width) - dp(140), self.y + dp(4))
        self.menu_lbl.size = (0, 0)
        self.menu_lbl.pos = (-1000, -1000)

    def _tap_start(self, inst, touch):
        if inst.collide_point(*touch.pos):
            self.shell.toggle_start()
            return True
        return False

    def _tick(self, _dt):
        now = time.localtime()
        self.time_lbl.text = time.strftime("%H:%M", now)
        self.date_lbl.text = time.strftime("%m/%d", now)

    def on_touch_down(self, touch):
        return super().on_touch_down(touch)


# ---------------------------------------------------------------- 开始菜单
class StartMenu(FloatLayout):
    def __init__(self, shell, **kw):
        super().__init__(size_hint=(None, None), **kw)
        self.shell = shell
        with self.canvas.before:
            Color(*rgba(PANEL, 0.99))
            self._bg = RoundedRectangle(radius=[dp(8)])
            Color(*rgba(LINE))
            self._border = Line(width=1)
        self.head = label("星云工作台", 15, TEXT, bold=True,
                          halign="left", size_hint=(None, None))
        self.sub = label("Nebula OS 0.1 · 内测版", 10, MUTED,
                         halign="left", size_hint=(None, None))
        self.grid = FloatLayout(size_hint=(None, None))
        self.items = []
        for name, desc, key in APPS:
            item = label(name, 12, TEXT, halign="left", valign="middle",
                         size_hint=(None, None))
            item.bind(on_touch_down=lambda inst, t, n=name, k=key:
                      self._launch(inst, t, n, k))
            self.items.append(item)
            self.grid.add_widget(item)
        self.add_widget(self.head)
        self.add_widget(self.sub)
        self.add_widget(self.grid)
        self.bind(pos=self._lay, size=self._lay)
        self._lay()

    def _launch(self, inst, touch, name, key):
        if inst.collide_point(*touch.pos):
            self.shell.hide_start()
            self.shell.open_app(key, name)
            return True
        return False

    def _lay(self, *a):
        self._bg.pos, self._bg.size = self.pos, self.size
        self._border.points = [self.x, self.y, (self.x + self.width), self.y,
                               (self.x + self.width), (self.y + self.height), self.x, (self.y + self.height), self.x, self.y]
        self.head.size = (self.width - dp(24), dp(28))
        self.head.text_size = (self.width - dp(24), dp(28))
        self.head.pos = (self.x + dp(12), (self.y + self.height) - dp(36))
        self.sub.size = (self.width - dp(24), dp(16))
        self.sub.text_size = (self.width - dp(24), dp(16))
        self.sub.pos = (self.x + dp(12), (self.y + self.height) - dp(54))
        self.grid.size = (self.width - dp(20), self.height - dp(66))
        self.grid.pos = (self.x + dp(10), self.y + dp(6))
        n = len(self.items)
        rows = (n + 1) // 2
        colw = (self.grid.width - dp(8)) / 2.0
        rowh = min(dp(36), max(dp(26), self.grid.height / max(1, rows)))
        for i, it in enumerate(self.items):
            c, r = divmod(i, rows)
            it.size = (colw, rowh)
            it.text_size = (colw - dp(6), rowh)
            it.pos = (self.grid.x + c * (colw + dp(8)),
                      self.grid.top - (r + 1) * rowh)


# ---------------------------------------------------------------- 右键菜单
class CtxMenu(FloatLayout):
    def __init__(self, shell, **kw):
        super().__init__(size_hint=(None, None), size=(dp(170), dp(150)), **kw)
        self.shell = shell
        with self.canvas.before:
            Color(*rgba(PANEL, 0.99))
            self._bg = RoundedRectangle(radius=[dp(6)])
        self.box = GridLayout(cols=1, size_hint=(None, None))
        for text, cb in (("打开", self._open), ("属性", self._prop), ("取消", self.hide_me)):
            b = label(text, 12, TEXT, halign="left")
            b.bind(on_touch_down=lambda inst, t, f=cb:
                    (f() or True) if inst.collide_point(*t.pos) else False)
            self.box.add_widget(b)
        self.add_widget(self.box)
        self.bind(pos=self._lay, size=self._lay)
        self._lay()
        self._icon = None

    def show(self, icon, pos):
        self._icon = icon
        self.pos = (min(pos[0], Window.width - self.width), max(dp(4), pos[1] - self.height))
        self.shell.ctx_layer.clear_widgets()
        self.shell.ctx_layer.add_widget(self)

    def hide_me(self):
        self.shell.ctx_layer.clear_widgets()

    def _open(self):
        if self._icon:
            self.shell.open_app(self._icon.key, self._icon.app_name)
        self.hide_me()

    def _prop(self):
        self.shell.toast(f"{self._icon.app_name} · 内测版暂未实现应用属性")
        self.hide_me()

    def _lay(self, *a):
        self._bg.pos, self._bg.size = self.pos, self.size
        self.box.size = (self.width - dp(8), self.height - dp(8))
        self.box.pos = (self.x + dp(4), self.y + dp(4))


# ---------------------------------------------------------------- 外壳
class Shell(FloatLayout):
    def __init__(self, **kw):
        super().__init__(**kw)
        self.wins = []
        with self.canvas.before:
            Color(*rgba("#071425"))
            Rectangle(size=(Window.width, Window.height))
        self.wall = Image(source=os.path.join(HERE, "assets", "wall.jpg"),
                          allow_stretch=True, keep_ratio=False,
                          size_hint=(1, 1), pos_hint={"x": 0, "y": 0})
        with self.wall.canvas.after:
            Color(0, 0, 0, 0.28)
            self._scrim = Rectangle()
        self.wall.bind(pos=lambda *a: setattr(self._scrim, "pos", self.wall.pos),
                       size=lambda *a: setattr(self._scrim, "size", self.wall.size))
        self.add_widget(self.wall)

        self.icon_layer = FloatLayout(size_hint=(1, 1))
        self.win_layer = FloatLayout(size_hint=(1, 1))
        self.ctx_layer = FloatLayout(size_hint=(1, 1))
        self.add_widget(self.icon_layer)
        self.add_widget(self.win_layer)

        self.icons = []
        for name, desc, key in APPS:
            ic = DeskIcon(name, desc, key, lambda n=name, k=key: self.open_app(k, n),
                          self._icon_long)
            self.icons.append(ic)
            self.icon_layer.add_widget(ic)

        self.taskbar = Taskbar(self, pos_hint={"x": 0, "y": 0})
        self.add_widget(self.taskbar)
        self.add_widget(self.ctx_layer)

        self.start = None
        self.toast_lbl = label("", 12, TEXT, size_hint=(None, None))
        self.add_widget(self.toast_lbl)
        self.bind(size=self._layout, pos=self._layout)
        self._layout()

    # ---- 布局
    def _layout(self, *a):
        tb = self.taskbar
        tb.width, tb.height = self.width, tb.H
        tb.pos = (self.x, self.y)
        desk_h = self.height - tb.H
        self.wall.size = (self.width, desk_h)
        self.wall.pos = (self.x, self.y + tb.H)
        self.icon_layer.size = (self.width, desk_h)
        self.icon_layer.pos = (self.x, self.y + tb.H)
        self._place_icons()

    def _place_icons(self, *a):
        if not self.icons:
            return
        w, h = self.icon_layer.width, self.icon_layer.height
        if w <= 4 or h <= 4:
            return
        iw, ih = self.icons[0].size
        n = len(self.icons)
        cols = max(1, min(6, n, int((w - dp(20)) // iw)))
        rows_avail = max(1, int((h - dp(20)) // ih))
        rows = (n + cols - 1) // cols
        if rows > rows_avail:                       # 行放不下就加列，最多 6 列
            cols = max(1, min(6, n, (n + rows_avail - 1) // rows_avail))
            rows = (n + cols - 1) // cols
        for i, ic in enumerate(self.icons):
            c, r = divmod(i, rows)
            ic.pos = (self.icon_layer.x + dp(10) + c * iw,
                      self.icon_layer.top - dp(10) - (r + 1) * ih)

    # ---- 行为
    def open_app(self, key, name):
        if key == "calc":
            win = CalcWindow()
        elif key == "notepad":
            win = NoteWindow()
        else:
            self.toast(f"{name} · v0.1 内测版，正在迁移中")
            return
        win.pos = (dp(16 + 12 * len(self.wins) % 80),
                   max(dp(12), self.height - self.taskbar.H - win.height - dp(24)))
        self.win_layer.add_widget(win)
        self.wins.append(win)

    def _icon_long(self, icon, pos):
        menu = CtxMenu(self)
        menu.show(icon, pos)

    def toggle_start(self):
        if self.start and self.start.parent:
            self.hide_start()
            return
        self.hide_start()
        tb_h = self.taskbar.H
        rows = (len(APPS) + 1) // 2
        mw = min(dp(300), self.width - dp(16))
        want_h = dp(64) + rows * dp(36) + dp(12)
        mh = min(want_h, self.height - tb_h - dp(24))
        self.start = StartMenu(self, size=(mw, mh),
                               pos=(self.x + dp(6), self.y + tb_h + dp(8)))
        self.add_widget(self.start)

    def hide_start(self):
        if self.start and self.start.parent:
            self.remove_widget(self.start)
        self.start = None

    def toast(self, text):
        self.toast_lbl.text = text
        self.toast_lbl.size = (min(self.width - dp(40), dp(300)), dp(30))
        self.toast_lbl.text_size = self.toast_lbl.size
        self.toast_lbl.pos = (self.x + self.width - self.toast_lbl.width - dp(16),
                              self.y + self.taskbar.H + dp(12))
        Clock.schedule_once(lambda dt: setattr(self.toast_lbl, "text", ""), 2.2)

    def on_touch_down(self, touch):
        if self.start and self.start.parent and not self.start.collide_point(*touch.pos) \
                and touch.y > self.taskbar.top:
            self.hide_start()
        if self.ctx_layer.children:
            hit = any(c.collide_point(*touch.pos) for c in self.ctx_layer.children)
            if not hit:
                self.ctx_layer.clear_widgets()
        return super().on_touch_down(touch)


class NebulaApp(App):
    title = "星云 OS"

    def build(self):
        Window.clearcolor = rgba("#0d1420")
        try:
            Window.orientation = "landscape" if Window.width > Window.height else "portrait"
        except Exception:
            pass
        self.shell = Shell()
        if os.environ.get("NEBULA_SHOT"):
            print("[TEST] autotest scheduled")
            Clock.schedule_once(self._autotest, 2.0)
        return self.shell

    def _autotest(self, dt):
        print("[TEST] autotest running")
        from kivy.input.motionevent import MotionEvent
        out = os.environ.get("NEBULA_SHOT")

        def snap(tag):
            Clock.schedule_once(
                lambda d: Window.screenshot(name=f"{out}_{tag}.png"), 0.6)

        def tap(x, y, hold=0.0):
            me = MotionEvent("mouse", 99, {"x": x, "y": y})
            me.update_time_end() if False else None
            Window.dispatch("on_touch_down", me)
            if hold:
                Clock.schedule_once(lambda d: Window.dispatch("on_touch_up", me.copy()), hold)
            else:
                Window.dispatch("on_touch_up", me)

        snap("desktop")
        Clock.schedule_once(lambda d: self.shell.toggle_start(), 1.2)
        snap("start")
        Clock.schedule_once(lambda d: (self.shell.hide_start(), self.shell.open_app("calc", "计算器")), 2.4)
        snap("calc")
        Clock.schedule_once(lambda d: self.shell.open_app("notepad", "记事本"), 3.4)
        snap("notepad")
        Clock.schedule_once(lambda d: self.shell.toast("测试提示"), 4.4)
        snap("toast")

    def on_pause(self):
        return True


if __name__ == "__main__":
    NebulaApp().run()
