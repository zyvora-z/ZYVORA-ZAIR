from kivy.app import App
from kivy.core.window import Window
from kivy.graphics import Color, Line, Ellipse, RoundedRectangle
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.button import Button
from kivy.uix.widget import Widget
from kivy.uix.label import Label
from kivy.uix.popup import Popup
from kivy.uix.textinput import TextInput
from kivy.metrics import dp, sp
from kivy.utils import get_color_from_hex
from kivy.clock import Clock
from pathlib import Path
from datetime import datetime

BG = "#080D18"
PANEL = "#111B2B"
CYAN = "#35E4F2"
VIOLET = "#876BFF"
WHITE = "#EAF7FF"

class DrawingArea(Widget):
    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self.tool = "draw"
        self.brush = 5
        self.ink = get_color_from_hex(CYAN)
        self.strokes = []
        self.redo_stack = []
        self.current = None
        with self.canvas.before:
            Color(*get_color_from_hex("#0B1422"))
            self.bg = RoundedRectangle(pos=self.pos, size=self.size, radius=[dp(22)])
        self.bind(pos=self._sync_bg, size=self._sync_bg)

    def _sync_bg(self, *_):
        self.bg.pos, self.bg.size = self.pos, self.size

    def on_touch_down(self, touch):
        if not self.collide_point(*touch.pos):
            return super().on_touch_down(touch)
        touch.grab(self)
        color = get_color_from_hex("#0B1422") if self.tool == "erase" else self.ink
        width = self.brush * (3.0 if self.tool == "erase" else 1.0)
        self.current = {"points": [touch.x, touch.y], "color": color, "width": width}
        with self.canvas:
            Color(*color)
            self.current["line"] = Line(points=self.current["points"], width=width, cap="round", joint="round")
        self.strokes.append(self.current)
        self.redo_stack.clear()
        return True

    def on_touch_move(self, touch):
        if touch.grab_current is not self or not self.current:
            return super().on_touch_move(touch)
        self.current["points"].extend([touch.x, touch.y])
        self.current["line"].points = self.current["points"]
        return True

    def on_touch_up(self, touch):
        if touch.grab_current is self:
            touch.ungrab(self)
            self.current = None
            return True
        return super().on_touch_up(touch)

    def undo(self):
        if self.strokes:
            self.redo_stack.append(self.strokes.pop())
            self.redraw()

    def redo(self):
        if self.redo_stack:
            self.strokes.append(self.redo_stack.pop())
            self.redraw()

    def clear(self):
        self.strokes.clear()
        self.redo_stack.clear()
        self.canvas.clear()
        with self.canvas.before:
            Color(*get_color_from_hex("#0B1422"))
            self.bg = RoundedRectangle(pos=self.pos, size=self.size, radius=[dp(22)])

    def redraw(self):
        self.canvas.clear()
        with self.canvas:
            for stroke in self.strokes:
                Color(*stroke["color"])
                Line(points=stroke["points"], width=stroke["width"], cap="round", joint="round")
        with self.canvas.before:
            Color(*get_color_from_hex("#0B1422"))
            self.bg = RoundedRectangle(pos=self.pos, size=self.size, radius=[dp(22)])

class ZAIRApp(App):
    def build(self):
        self.title = "ZAIR"
        Window.clearcolor = get_color_from_hex(BG)
        root = BoxLayout(orientation="vertical", padding=dp(14), spacing=dp(12))

        header = BoxLayout(size_hint_y=None, height=dp(58), spacing=dp(10))
        mark = Label(text="[b][color=35E4F2]Z[/color][color=876BFF]A[/color][color=35E4F2]IR[/color][/b]",
                     markup=True, font_size=sp(28), halign="left", size_hint_x=1)
        mark.bind(size=lambda w, s: setattr(w, "text_size", s))
        self.state = Label(text="READY  •  TOUCH TO DRAW", color=get_color_from_hex("#91A9C4"),
                           font_size=sp(10), size_hint_x=1.2, halign="right")
        header.add_widget(mark); header.add_widget(self.state)
        root.add_widget(header)

        self.area = DrawingArea()
        root.add_widget(self.area)

        palette = BoxLayout(size_hint_y=None, height=dp(48), spacing=dp(8))
        colors = [("#35E4F2", "CYAN"), ("#876BFF", "VIOLET"), ("#FFFFFF", "WHITE"),
                  ("#FF5C91", "PINK"), ("#FFD166", "GOLD"), ("#71E6A5", "MINT")]
        for hex_color, label in colors:
            b = Button(text="●", color=get_color_from_hex(hex_color), background_normal="",
                       background_color=get_color_from_hex(PANEL), font_size=sp(22))
            b.bind(on_release=lambda _b, c=hex_color: self.set_color(c))
            palette.add_widget(b)
        root.add_widget(palette)

        tools = BoxLayout(size_hint_y=None, height=dp(52), spacing=dp(7))
        for title, action in [("DRAW", self.draw_mode), ("ERASER", self.erase_mode),
                              ("UNDO", self.area.undo), ("REDO", self.area.redo),
                              ("CLEAR", self.confirm_clear)]:
            b = Button(text=title, font_size=sp(11), bold=True, color=get_color_from_hex(WHITE),
                       background_normal="", background_color=get_color_from_hex("#1B2A40"))
            b.bind(on_release=lambda _b, fn=action: fn())
            tools.add_widget(b)
        root.add_widget(tools)

        footer = BoxLayout(size_hint_y=None, height=dp(48), spacing=dp(8))
        save = Button(text="SAVE PNG", bold=True, color=get_color_from_hex("#06131B"),
                      background_normal="", background_color=get_color_from_hex(CYAN))
        save.bind(on_release=self.save_image)
        clear = Button(text="BRUSH SIZE −", background_normal="", background_color=get_color_from_hex(PANEL))
        clear.bind(on_release=lambda *_: self.change_brush(-1))
        plus = Button(text="BRUSH SIZE +", background_normal="", background_color=get_color_from_hex(PANEL))
        plus.bind(on_release=lambda *_: self.change_brush(1))
        footer.add_widget(clear); footer.add_widget(plus); footer.add_widget(save)
        root.add_widget(footer)

        return root

    def set_color(self, value):
        self.area.ink = get_color_from_hex(value)
        self.area.tool = "draw"
        self.state.text = "DRAW MODE"

    def draw_mode(self):
        self.area.tool = "draw"; self.state.text = "DRAW MODE"

    def erase_mode(self):
        self.area.tool = "erase"; self.state.text = "ERASER MODE"

    def change_brush(self, delta):
        self.area.brush = max(1, min(30, self.area.brush + delta))

    def confirm_clear(self, *_):
        content = BoxLayout(orientation="vertical", padding=dp(14), spacing=dp(12))
        content.add_widget(Label(text="Clear the whole canvas?", color=get_color_from_hex(WHITE)))
        row = BoxLayout(size_hint_y=None, height=dp(44), spacing=dp(8))
        popup = Popup(title="ZAIR", content=content, size_hint=(.82, .3))
        yes = Button(text="CLEAR", background_normal="", background_color=get_color_from_hex("#D94D72"))
        no = Button(text="CANCEL", background_normal="", background_color=get_color_from_hex(PANEL))
        yes.bind(on_release=lambda *_: (self.area.clear(), setattr(self.state, "text", "CANVAS CLEARED"), popup.dismiss()))
        no.bind(on_release=popup.dismiss)
        row.add_widget(no); row.add_widget(yes); content.add_widget(row); popup.open()

    def save_image(self, *_):
        folder = Path(self.user_data_dir) / "drawings"
        folder.mkdir(parents=True, exist_ok=True)
        path = folder / ("ZAIR_" + datetime.now().strftime("%Y%m%d_%H%M%S") + ".png")
        self.area.export_to_png(str(path))
        self.state.text = "SAVED: " + path.name
        self.show_saved(str(path))

    def show_saved(self, path):
        Popup(title="ZAIR", content=Label(text="Drawing saved in app storage:\n" + path,
              color=get_color_from_hex(WHITE)), size_hint=(.9, .25)).open()

if __name__ == "__main__":
    ZAIRApp().run()
