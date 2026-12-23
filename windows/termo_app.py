"""Termo S0-40 dla Windows - podgląd z kamer termowizyjnych z rodziny Xtherm/InfiRay (S0-40 i podobne).

Te same funkcje co aplikacja na Androida: temperatury min/max/środek/pod kursorem, obszar, obrót,
palety, emisyjność, migawka, zakres, zrzut (PNG + surowa klatka), nagrywanie MP4.
Obraz surowy daje tylko backend Media Foundation (MSMF) z CONVERT_RGB=0.
Wzory temperatur: ht301_hacklib (stawel, GPL-3). Licencja: GPL-3.0.

Opcje: --index N (wymuś kamerę), --test N (N klatek, zrzut, wyjście - do testów).
"""
import sys, os, time, queue, argparse, subprocess

HERE = os.path.dirname(os.path.abspath(__file__))
for _p in (os.path.join(HERE, "ht301_hacklib-master"), os.path.join(HERE, "..", "ht301_hacklib-master"),
           os.path.join(HERE, "..", "python", "ht301_hacklib-master")):
    if os.path.isdir(_p):
        sys.path.insert(0, _p)
        break

import numpy as np
import cv2
import ht301_hacklib
from thermal_validation import checked_temperatures, palette_values
from PySide6 import QtCore, QtGui, QtWidgets
from termo_ui import LANGS, LANG_NAMES, UI, resolve
from paker_ads import PakerBanner
import paker_icons
from paker_settings import SettingsDialog

APP_NAME = "Termo S0-40 by Paker"
PAGE = "https://pakersoft.com/?app=termo-s0-40#narzedzia"
VERSION = "0.9.10"
ROWS_META = 4
# rozmiar ramki (szer, wys z liniami danych) -> rozmiary, dla których ht301_hacklib ma parametry
FRAME_SIZES = {(240, 184), (256, 196), (384, 292), (640, 516)}
# nazwa produktu USB -> (szer, wys ramki, sprawdzona) - lista z aplikacji QianLi IR (devType 1)
KNOWN = {"S0-40": (256, 196, True), "T2": (256, 196, False), "T2L-A4L": (256, 196, False),
         "T3C": (256, 196, False), "T2-Search": (256, 196, False), "Xtherm-T3S": (384, 292, False)}
PALETTES = [("INFERNO", cv2.COLORMAP_INFERNO), ("JET", cv2.COLORMAP_JET), ("TURBO", cv2.COLORMAP_TURBO),
            ("HOT", cv2.COLORMAP_HOT), ("BONE", cv2.COLORMAP_BONE)]
EMISSIVITY = [("m_skin", 0.98), ("m_paint", 0.95), ("m_plastic", 0.93), ("m_concrete", 0.92),
              ("m_wood", 0.90), ("m_water", 0.96), ("m_metal_ox", 0.80), ("m_metal_matte", 0.50),
              ("m_metal_shiny", 0.20)]

# Tłumaczenia interfejsu: polski, angielski, chiński (uproszczony). Logi diagnostyczne zostają po polsku.
LANG = "en"
TR = {
    "title": ("kamera termowizyjna", "thermal camera", "热像仪"),
    "shutter": ("Migawka", "Shutter", "快门"),
    "rotate": ("Obrót", "Rotate", "旋转"),
    "palette": ("Paleta", "Palette", "调色板"),
    "emissivity": ("Emisyjność", "Emissivity", "发射率"),
    "area": ("Obszar", "Area", "区域"),
    "record": ("● Nagraj", "● Record", "● 录像"),
    "stop": ("■ Stop", "■ Stop", "■ 停止"),
    "snapshot": ("Zrzut", "Snapshot", "截图"),
    "range": ("Zakres", "Range", "量程"),
    "range_high_btn": ("Zakres: wysoki", "Range: high", "量程：高温"),
    "log": ("Log", "Log", "日志"),
    "folder": ("Folder", "Folder", "文件夹"),
    "hint": ("Mysz: temperatura w punkcie.\nObszar: przeciągnij myszą.",
             "Mouse: temperature at the point.\nArea: drag with the mouse.",
             "鼠标：显示该点温度。\n区域：用鼠标拖动。"),
    "searching": ("Szukam kamery termowizyjnej…", "Searching for a thermal camera…", "正在搜索热像仪…"),
    "no_camera": ("Brak kamery – podłącz kamerę termowizyjną do USB", "No camera – connect a thermal camera to USB",
                  "未检测到相机 – 请将热像仪连接到 USB"),
    "invalid_frame": ("Nieprawidłowa klatka – pomiar niedostępny", "Invalid frame – measurement unavailable", "无效帧 – 测量不可用"),
    "waiting": ("Czekam na obraz…", "Waiting for the image…", "等待图像…"),
    "experimental": ("{}: obsługa eksperymentalna – sprawdź temperatury i zgłoś wynik na GitHubie",
                     "{}: experimental support – check the temperatures and report the result on GitHub",
                     "{}：实验性支持 – 请核对温度并在 GitHub 上反馈结果"),
    "exp_short": (" (eksp.)", " (exp.)", "（实验）"),
    "rotate_msg": ("Obrót {}°", "Rotation {}°", "旋转 {}°"),
    "material": ("Materiał (teraz {:.2f}):", "Material (now {:.2f}):", "材料（当前 {:.2f}）："),
    "saved": ("Zapisano {}", "Saved {}", "已保存 {}"),
    "rec_fail": ("Nie udało się rozpocząć nagrywania.", "Could not start recording.", "无法开始录像。"),
    "range_high": ("zakres WYSOKI", "HIGH range", "高温档"),
    "range_normal": ("zakres normalny", "normal range", "常温档"),
    "min": ("min", "min", "最低"), "max": ("max", "max", "最高"), "avg": ("śr", "avg", "平均"),
    "center": ("środek", "center", "中心"), "core": ("rdzeń", "core", "机芯"),
    "m_skin": ("Skóra", "Skin", "皮肤"),
    "m_paint": ("Matowa farba, papier", "Matte paint, paper", "哑光漆、纸"),
    "m_plastic": ("Plastik, guma", "Plastic, rubber", "塑料、橡胶"),
    "m_concrete": ("Beton, cegła, tynk", "Concrete, brick, plaster", "混凝土、砖、灰泥"),
    "m_wood": ("Drewno", "Wood", "木材"),
    "m_water": ("Woda, lód", "Water, ice", "水、冰"),
    "m_metal_ox": ("Metal utleniony / malowany", "Oxidized / painted metal", "氧化或涂漆金属"),
    "m_metal_matte": ("Metal matowy", "Matte metal", "哑光金属"),
    "m_metal_shiny": ("Metal błyszczący (pomiar niepewny)", "Shiny metal (unreliable)", "光亮金属（测量不可靠）"),
}


def t(key, *args):
    d = UI.get(key, {})
    v = d.get(LANG) or d.get("en") or TR.get(key, (key,) * 3)[{"pl":0, "zh":2}.get(LANG,1)]
    return v.format(*args) if args else v


def flag_pixmap(lang, w=26, h=17, selected=False):
    """Mała flaga do przełączania języka (rysowana, bez plików graficznych)."""
    import math
    pm = QtGui.QPixmap(w, h)
    pm.fill(QtCore.Qt.transparent)
    p = QtGui.QPainter(pm)
    p.setRenderHint(QtGui.QPainter.Antialiasing)
    p.setPen(QtCore.Qt.NoPen)
    if lang == "pl":
        p.fillRect(0, 0, w, h // 2, QtGui.QColor("white"))
        p.fillRect(0, h // 2, w, h - h // 2, QtGui.QColor(220, 20, 60))
    elif lang == "zh":
        p.fillRect(0, 0, w, h, QtGui.QColor(238, 28, 37))
        p.setBrush(QtGui.QColor(255, 222, 0))
        def star(cx, cy, r):
            pts = [QtCore.QPointF(cx + (r if i % 2 == 0 else r * 0.4) * math.cos(math.radians(-90 + 36 * i)),
                                  cy + (r if i % 2 == 0 else r * 0.4) * math.sin(math.radians(-90 + 36 * i))) for i in range(10)]
            p.drawPolygon(QtGui.QPolygonF(pts))
        star(w * 5 / 30, h * 5 / 20, h * 3 / 20)
        for x, y in ((10, 2), (12, 4), (12, 7), (10, 9)):
            star(w * x / 30, h * y / 20, h / 20)
    else:   # uproszczona flaga Wielkiej Brytanii
        p.fillRect(0, 0, w, h, QtGui.QColor(1, 33, 105))
        for width, col in ((0.2, "white"), (0.08, QtGui.QColor(200, 16, 46))):
            p.setPen(QtGui.QPen(QtGui.QColor(col), h * width))
            p.drawLine(0, 0, w, h); p.drawLine(0, h, w, 0)
        for width, col in ((0.33, "white"), (0.2, QtGui.QColor(200, 16, 46))):
            p.setPen(QtGui.QPen(QtGui.QColor(col), h * width))
            p.drawLine(w // 2, 0, w // 2, h); p.drawLine(0, h // 2, w, h // 2)
    p.setBrush(QtCore.Qt.NoBrush)
    p.setPen(QtGui.QPen(QtGui.QColor("white" if selected else "gray"), 2 if selected else 1))
    p.drawRect(QtCore.QRectF(0.5, 0.5, w - 1, h - 1))
    p.end()
    if not selected:
        faded = QtGui.QPixmap(w, h); faded.fill(QtCore.Qt.transparent)
        q = QtGui.QPainter(faded); q.setOpacity(0.45); q.drawPixmap(0, 0, pm); q.end()
        return faded
    return pm


class Motion:
    """Animacja „szukam kamery”: klatki wygładzone do rozmiaru ekranu (także przy skalowaniu 125–200%), łagodnie przechodzące w siebie."""
    HOLD, FADE = 700, 500   # ms

    def __init__(self, path, still):
        reader = QtGui.QImageReader(path)
        self.source = []
        while reader.canRead():
            img = reader.read()
            if img.isNull():
                break
            self.source.append(img)
        # ostatnia klatka to zielony znak „gotowe”: przy szukaniu kamery byłaby myląca
        self.source = self.source[:4] or [still.toImage()]
        self.key, self.frames = None, []
        self.clock = QtCore.QElapsedTimer(); self.clock.start()

    def draw(self, p, x, y, side, ratio, ms=None):
        px = max(1, round(side * ratio))
        if self.key != px:
            self.key, self.frames = px, []
            for img in self.source:
                pm = QtGui.QPixmap.fromImage(img.scaled(px, px, QtCore.Qt.KeepAspectRatio, QtCore.Qt.SmoothTransformation))
                pm.setDevicePixelRatio(px / side)
                self.frames.append(pm)
        ms = self.clock.elapsed() if ms is None else ms
        n, rest = divmod(ms, self.HOLD + self.FADE)
        now, following = self.frames[n % len(self.frames)], self.frames[(n + 1) % len(self.frames)]
        p.drawPixmap(QtCore.QPointF(x, y), now)
        if rest > self.HOLD and following is not now:
            p.save(); p.setOpacity((rest - self.HOLD) / self.FADE); p.drawPixmap(QtCore.QPointF(x, y), following); p.restore()


def camera_names():
    """Nazwy kamer w Windows (do rozpoznania modelu po nazwie USB)."""
    try:
        out = subprocess.run(
            ["powershell", "-NoProfile", "-Command",
             "Get-PnpDevice -Class Camera,Image -PresentOnly | ForEach-Object { $_.FriendlyName }"],
            capture_output=True, text=True, timeout=10, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        return [x.strip() for x in out.stdout.splitlines() if x.strip()]
    except Exception:
        return []


# ---------------------------------------------------------------- wątek kamery
class CameraWorker(QtCore.QThread):
    frame = QtCore.Signal(object)
    status = QtCore.Signal(str)
    log = QtCore.Signal(str)

    def __init__(self, force_index=None):
        super().__init__()
        self.force_index = force_index
        self.cmds = queue.Queue()
        self.running = True
        self.cam = None
        self.model = "?"
        self.verified = False
        self.emissivity = 0.98
        self.emissivity_sent = False

    def command(self, name, *args):
        self.cmds.put((name, args))

    def stop(self):
        self.running = False
        self.wait(3000)

    def _scan(self):
        names = camera_names()
        known = [n for n in names if n in KNOWN]
        self.log.emit("kamery w systemie: " + (", ".join(names) or "brak"))
        indices = [self.force_index] if self.force_index is not None else range(8)
        for idx in indices:
            vc = cv2.VideoCapture(idx, cv2.CAP_MSMF)
            if not vc.isOpened():
                vc.release()
                continue
            vc.set(cv2.CAP_PROP_CONVERT_RGB, 0)
            w, h = int(vc.get(cv2.CAP_PROP_FRAME_WIDTH)), int(vc.get(cv2.CAP_PROP_FRAME_HEIGHT))
            self.log.emit(f"kamera {idx}: {w}x{h}")
            if (w, h) not in FRAME_SIZES:
                vc.release()
                continue
            try:
                cam = ht301_hacklib.Camera(vc)
            except Exception as e:
                self.log.emit(f"kamera {idx}: {e}")
                vc.release()
                continue
            match = [n for n in known if KNOWN[n][:2] == (w, h)]
            self.model = match[0] if match else f"kamera {w}x{h - ROWS_META}"
            self.verified = len(names) == 1 and len(match) == 1 and KNOWN[match[0]][2]
            self.log.emit(f"wybrano kamerę {idx}: {self.model} ({'sprawdzona' if self.verified else 'eksperymentalna'})")
            self.cam = cam
            self.emissivity_sent = False
            return True
        return False

    def _release(self):
        if self.cam is not None:
            try:
                self.cam.release()
            except Exception:
                pass
        self.cam = None

    def _do_commands(self):
        while not self.cmds.empty():
            name, args = self.cmds.get()
            if self.cam is None:
                continue
            try:
                if name == "shutter":
                    self.cam.calibrate()
                elif name == "range_high":
                    self.cam.temperature_range_high()
                elif name == "range_normal":
                    self.cam.temperature_range_normal()
                elif name == "emissivity":
                    self.emissivity = args[0]
                    self.emissivity_sent = False
                self.log.emit(f"komenda: {name} {args or ''}")
            except Exception as e:
                self.log.emit(f"komenda {name}: {e}")

    def run(self):
        fails = 0
        invalid = False
        while self.running:
            if self.cam is None:
                self.status.emit("searching")
                if not self._scan():
                    self.status.emit("no_camera")
                    for _ in range(20):
                        if not self.running:
                            return
                        time.sleep(0.1)
                    continue
                skip = 10        # pierwsze klatki mogą być jeszcze w trybie nie-surowym
            self._do_commands()
            try:
                ret, raw = self.cam.read()
                if not ret or raw is None:
                    raise RuntimeError("brak klatki")
                fails = 0
            except Exception as e:
                fails += 1
                if fails == 1:
                    self.status.emit("invalid_frame")
                if fails > 10:
                    self.log.emit(f"kamera przestała odpowiadać ({e}) - szukam ponownie")
                    self._release()
                    fails = 0
                time.sleep(0.05)
                continue
            if skip > 0:
                skip -= 1
                continue
            raw = raw & 0x3FFF
            try:
                info, lut = self.cam.info()
                T = checked_temperatures(raw, lut, self.cam.width, self.cam.height)
            except Exception as e:
                if not invalid:
                    self.log.emit(f"info: {e}")
                    self.status.emit("invalid_frame")
                invalid = True
                continue
            invalid = False
            if not self.emissivity_sent:
                self.emissivity_sent = True
                if abs(float(info["emissivity"]) - self.emissivity) > 0.004:
                    self.log.emit(f"emisyjność w kamerze {float(info['emissivity']):.3f} -> {self.emissivity:.2f}")
                    self.cam.set_emissivity(self.emissivity)
            self.frame.emit({"raw": raw, "T": T, "info": info, "source": self.cam.frame_raw_u16.copy(),
                             "w": self.cam.width, "h": self.cam.height, "model": self.model,
                             "verified": self.verified})
        self._release()


# ---------------------------------------------------------------- widok obrazu
class ThermalView(QtWidgets.QWidget):
    def __init__(self):
        super().__init__()
        self.setMouseTracking(True)
        self.setMinimumSize(280, 220)
        self.data = None
        self.palette = 0
        self.rotation = 0          # 0..3, co 90° w prawo
        self.area_mode = False
        self.area = None           # (x0, y0, x1, y1) we współrzędnych obrazu po obrocie
        self.drag = None
        self.hover = None
        self.dst = QtCore.QRectF()
        self.status_text = ""
        self.on_drawn = None
        self.empty_logo = QtGui.QPixmap(os.path.join(HERE, "termo_logo.png"))
        self.motion = Motion(os.path.join(HERE, "termo_motion.webp"), self.empty_logo)
        self.motion_timer = QtCore.QTimer(self)
        self.motion_timer.timeout.connect(lambda: self.update() if self.data is None and self.isVisible() else None)
        self.motion_timer.start(40)
        self.fill = False          # pełny ekran: obraz rozciągnięty na cały widok
        self.capture_height = 0    # wysokość zwykłego widoku: napisy w zrzucie/filmie nie zależą od pełnego ekranu

    def resizeEvent(self, e):
        super().resizeEvent(e)
        if not self.fill:
            self.capture_height = self.height()

    # dane po obrocie
    def rotated(self):
        d = self.data
        k = -self.rotation
        return np.rot90(d["T"], k), np.rot90(d["raw"], k)

    def set_frame(self, d):
        if self.data is not None and self.data["T"].shape != d["T"].shape:
            self.area = self.hover = self.drag = None
        self.data = d
        self.update()

    def _image(self, T):
        n8 = palette_values(T)
        rgb = cv2.cvtColor(cv2.applyColorMap(n8, PALETTES[self.palette][1]), cv2.COLOR_BGR2RGB)
        rgb = np.ascontiguousarray(rgb)
        return QtGui.QImage(rgb.data, rgb.shape[1], rgb.shape[0], rgb.strides[0], QtGui.QImage.Format_RGB888).copy()

    def _to_img(self, pos, clamp):
        if self.data is None or self.dst.width() <= 0:
            return None
        T, _ = self.rotated()
        h, w = T.shape
        x = int((pos.x() - self.dst.left()) / self.dst.width() * w)
        y = int((pos.y() - self.dst.top()) / self.dst.height() * h)
        if clamp:
            return min(max(x, 0), w - 1), min(max(y, 0), h - 1)
        return (x, y) if 0 <= x < w and 0 <= y < h else None

    def mousePressEvent(self, e):
        if self.area_mode:
            self.drag = self._to_img(e.position(), True)
            self.area = None

    def mouseMoveEvent(self, e):
        if self.area_mode and self.drag is not None and e.buttons():
            p = self._to_img(e.position(), True)
            self.area = (min(self.drag[0], p[0]), min(self.drag[1], p[1]), max(self.drag[0], p[0]), max(self.drag[1], p[1]))
        self.hover = self._to_img(e.position(), False)
        self.update()

    def mouseReleaseEvent(self, e):
        if self.area_mode and self.area is not None:
            a = self.area
            if a[2] - a[0] < 2 and a[3] - a[1] < 2:
                self.area = None
        self.drag = None
        self.update()

    def leaveEvent(self, e):
        self.hover = None
        self.update()

    def paintEvent(self, e):
        p = QtGui.QPainter(self)
        p.fillRect(self.rect(), QtCore.Qt.black)
        if self.data is None:
            p.fillRect(self.rect(), self.palette_for_empty())
            p.setPen(self.parentWidget().palette().color(QtGui.QPalette.WindowText))
            side = max(72, min(220, self.height() // 2 - 40))
            self.motion.draw(p, (self.width() - side) // 2, max(0, self.height() // 2 - side - 10), side, self.devicePixelRatioF())
            body = QtCore.QRect(14, self.height() // 2 + 5, max(1, self.width() - 28), max(1, self.height() // 2 - 5))
            p.drawText(body, QtCore.Qt.AlignHCenter | QtCore.Qt.AlignTop | QtCore.Qt.TextWordWrap, self.status_text or t("waiting"))
            return
        self.dst = self.render_to(p, self.width(), self.height(), 1.0, False, hover=True, stretch=self.fill)
        p.end()
        if self.on_drawn:
            self.on_drawn()

    def palette_for_empty(self):
        return self.parentWidget().palette().color(QtGui.QPalette.Window)

    def render_to(self, p, W, H, k, show_status, hover=False, stretch=False):
        """Rysuje obraz z markerami na dowolnym QPainter (okno, zrzut, film). Zwraca prostokąt obrazu."""
        T, raw = self.rotated()
        h, w = T.shape
        p.setRenderHint(QtGui.QPainter.SmoothPixmapTransform)
        p.setRenderHint(QtGui.QPainter.Antialiasing)
        status_h = 26 * k if show_status else 0
        bar_w = 70 * k
        aw, ah = W - bar_w, H - status_h
        s = min(aw / w, ah / h)
        dst = QtCore.QRectF((aw - w * s) / 2, (ah - h * s) / 2, w * s, h * s)
        if stretch:
            dst = QtCore.QRectF(0, 0, W, ah)
        p.drawImage(dst, self._image(T))

        def scr(x, y, c=0.5):
            return QtCore.QPointF(dst.left() + (x + c) * dst.width() / w, dst.top() + (y + c) * dst.height() / h)

        label_right = W - bar_w if stretch else dst.right()    # etykiety nie wchodzą na skalę kolorów
        font = QtGui.QFont("Segoe UI", max(7, int(11 * k)))
        font.setBold(True)
        p.setFont(font)

        def label(pt, text, color):
            fm = p.fontMetrics()
            tw = fm.horizontalAdvance(text)
            x, y = pt.x() + 10 * k, pt.y() - 10 * k
            if x + tw > label_right:
                x = min(pt.x() - 10 * k, label_right) - tw
            if y - fm.ascent() < dst.top():
                y = pt.y() + 10 * k + fm.ascent()
            path = QtGui.QPainterPath()
            path.addText(x, y, font, text)
            p.strokePath(path, QtGui.QPen(QtCore.Qt.black, 4 * k))
            p.fillPath(path, QtGui.QColor(color))

        def marker(x, y, color, t):
            c = scr(x, y)
            r = 9 * k
            for pen in (QtGui.QPen(QtCore.Qt.black, 5 * k), QtGui.QPen(QtGui.QColor(color), 2.5 * k)):
                p.setPen(pen)
                p.drawLine(QtCore.QPointF(c.x() - r, c.y()), QtCore.QPointF(c.x() + r, c.y()))
                p.drawLine(QtCore.QPointF(c.x(), c.y() - r), QtCore.QPointF(c.x(), c.y() + r))
            label(c, f"{t:.1f}°C", color)

        if self.area is not None:
            x0, y0, x1, y1 = self.area
            sub = T[y0:y1 + 1, x0:x1 + 1]
            a, b = scr(x0, y0, 0), scr(x1 + 1, y1 + 1, 0)
            rect = QtCore.QRectF(a, b)
            p.setBrush(QtCore.Qt.NoBrush)
            p.setPen(QtGui.QPen(QtCore.Qt.black, 4 * k)); p.drawRect(rect)
            p.setPen(QtGui.QPen(QtGui.QColor("#00ff00"), 2 * k)); p.drawRect(rect)
            label(QtCore.QPointF(rect.left() - 10 * k, rect.top() + 4 * k),
                  f"{t('max')} {sub.max():.1f}  {t('min')} {sub.min():.1f}  {t('avg')} {sub.mean():.1f}°C", "#00ff00")

        iy, ix = np.unravel_index(np.argmax(T), T.shape)
        marker(ix, iy, "#ff3030", float(T[iy, ix]))
        iy, ix = np.unravel_index(np.argmin(T), T.shape)
        marker(ix, iy, "#00a0ff", float(T[iy, ix]))
        marker(w // 2, h // 2, "#ffffff", float(T[h // 2, w // 2]))
        if hover and self.hover is not None and not self.area_mode:
            hx, hy = self.hover
            marker(hx, hy, "#00ff00", float(T[hy, hx]))

        # pasek kolorów
        tmin, tmax = float(T.min()), float(T.max())
        bar = cv2.applyColorMap(np.linspace(255, 0, 256).astype(np.uint8).reshape(-1, 1), PALETTES[self.palette][1])
        bar = np.ascontiguousarray(cv2.cvtColor(bar, cv2.COLOR_BGR2RGB))
        qbar = QtGui.QImage(bar.data, 1, 256, bar.strides[0], QtGui.QImage.Format_RGB888).copy()
        bx = W - bar_w + 8 * k
        bar_rect = dst.adjusted(0, 16 * k, 0, -16 * k) if stretch else dst
        p.drawImage(QtCore.QRectF(bx, bar_rect.top(), 16 * k, bar_rect.height()), qbar)
        small = QtGui.QFont("Segoe UI", max(6, int(9 * k)))
        p.setFont(small)
        p.setPen(QtCore.Qt.white)
        for i in range(5):
            f = i / 4
            y = bar_rect.top() + f * bar_rect.height()
            y = min(max(y + 4 * k, bar_rect.top() + 10 * k), bar_rect.bottom())
            value = f"{tmax - f * (tmax - tmin):.1f}"
            if stretch:              # skala leży na obrazie - czarny obrys dla czytelności
                path = QtGui.QPainterPath()
                path.addText(bx + 20 * k, y, small, value)
                p.strokePath(path, QtGui.QPen(QtCore.Qt.black, 3 * k))
                p.fillPath(path, QtCore.Qt.white)
            else:
                p.drawText(QtCore.QPointF(bx + 20 * k, y), value)
        if show_status:
            p.setFont(QtGui.QFont("Segoe UI", max(7, int(10 * k))))
            p.drawText(QtCore.QPointF(8 * k, H - 8 * k), self.status_text)
        return dst

    def render_image(self, W, H, show_status=True):
        img = QtGui.QImage(W, H, QtGui.QImage.Format_RGB888)
        img.fill(QtCore.Qt.black)
        p = QtGui.QPainter(img)
        k = H / max(self.capture_height or self.height(), 1)
        self.render_to(p, W, H, k, show_status)
        p.end()
        return img


# ---------------------------------------------------------------- okno główne
class MainWindow(QtWidgets.QMainWindow):
    def __init__(self, args):
        super().__init__()
        self.settings = QtCore.QSettings("TermoS040", "TermoS040")
        self.view = ThermalView()
        self.view.palette = int(self.settings.value("palette", 0)) % len(PALETTES)
        self.view.rotation = int(self.settings.value("rotation", 0)) % 4
        self.high_range = False
        self.writer = None
        self.rec_name = ""
        self.fps = 0.0
        self._n = 0
        self._t0 = time.time()
        self.test_frames = args.test
        self.frames_seen = 0
        self.warned = False
        self.last_status_key = "no_camera"
        self.theme = self.settings.value("theme", "system")
        self.test_no_camera = getattr(args, "no_camera", False)

        self.set_folder(self.settings.value("save_dir", "") or "")

        side = QtWidgets.QWidget()
        grid = QtWidgets.QGridLayout(side)
        self.tr_buttons = []
        def btn(key, fn, r, c, span=1):
            b = QtWidgets.QPushButton()
            self.tr_buttons.append((b, key))
            b.setMinimumHeight(38)
            b.clicked.connect(lambda checked=False: fn())
            grid.addWidget(b, r, c, 1, span)
            return b
        btn("shutter", lambda: self.worker.command("shutter"), 0, 0)
        btn("rotate", self.rotate, 0, 1)
        btn("palette", self.next_palette, 1, 0)
        btn("emissivity", self.choose_emissivity, 1, 1)
        self.btn_area = btn("area", self.toggle_area, 2, 0)
        self.btn_rec = btn("record", self.toggle_rec, 2, 1)
        btn("snapshot", self.snapshot, 3, 0)
        self.btn_range = btn("range", self.toggle_range, 3, 1)
        btn("log", self.toggle_log, 4, 0)
        btn("folder", self.open_folder, 4, 1)
        btn("fullscreen", lambda: self.enter_fullscreen(True), 5, 0, 2)
        grid.setRowStretch(6, 1)
        self.hint = hint = QtWidgets.QLabel()
        hint.setWordWrap(True)
        grid.addWidget(hint, 7, 0, 1, 2)

        # Obraz, dziennik i pasek stanu leżą w wewnętrznym oknie, a baner pod nim - zawsze na samym dole.
        self.body = QtWidgets.QMainWindow()
        self.body.setWindowFlags(QtCore.Qt.Widget)
        self.page = QtWidgets.QWidget()
        layout = QtWidgets.QVBoxLayout(self.page)
        layout.setContentsMargins(8, 8, 8, 4)
        self.head = QtWidgets.QWidget()
        head = QtWidgets.QHBoxLayout(self.head)
        head.setContentsMargins(0, 0, 4, 0)      # razem z marginesem strony: 8 px od góry, 12 px od prawej
        head.setSpacing(8)
        self.brand = QtWidgets.QLabel(APP_NAME)
        head.addWidget(self.brand, 1)
        self.settings_button = QtWidgets.QToolButton()
        self.settings_button.setFixedSize(36, 36)
        self.settings_button.setCursor(QtCore.Qt.PointingHandCursor)
        head.addWidget(self.settings_button)
        self.settings_button.clicked.connect(self.choose_settings)
        layout.addWidget(self.head)
        content = QtWidgets.QHBoxLayout()
        content.addWidget(self.view, 1)
        scroll = QtWidgets.QScrollArea()
        scroll.setWidgetResizable(True)
        scroll.setWidget(side)
        scroll.setMinimumWidth(250)
        scroll.setMaximumWidth(360)
        content.addWidget(scroll)
        self.scroll = scroll
        self.fullscreen = False
        self.exit_button = QtWidgets.QToolButton(self.view)
        self.exit_button.setText("✕")
        self.exit_button.setFixedSize(44, 44)
        self.exit_button.move(16, 12)
        self.exit_button.setStyleSheet("QToolButton { background: rgba(0,0,0,150); color: white; border: none; border-radius: 22px; font-size: 18px; }")
        self.exit_button.clicked.connect(lambda: self.enter_fullscreen(False))
        self.exit_button.hide()
        QtGui.QShortcut(QtGui.QKeySequence("F11"), self, activated=lambda: self.enter_fullscreen(not self.fullscreen))
        QtGui.QShortcut(QtGui.QKeySequence("Esc"), self, activated=lambda: self.enter_fullscreen(False))
        layout.addLayout(content, 1)
        self.banner = PakerBanner(self.settings, t, online=not self.test_no_camera, version=VERSION)
        self.body.setCentralWidget(self.page)
        central = QtWidgets.QWidget()
        outer = QtWidgets.QVBoxLayout(central)
        outer.setContentsMargins(0, 0, 0, 0)
        outer.setSpacing(0)
        outer.addWidget(self.body, 1)
        outer.addWidget(self.banner)
        self.setCentralWidget(central)
        self.logbox = QtWidgets.QPlainTextEdit(readOnly=True)
        self.logbox.setMaximumBlockCount(300)
        self.logdock = QtWidgets.QDockWidget("Log", self.body)
        self.logdock.setWidget(self.logbox)
        self.body.addDockWidget(QtCore.Qt.BottomDockWidgetArea, self.logdock)
        self.logdock.hide()
        self.view.setFocusPolicy(QtCore.Qt.ClickFocus)
        self.view.setFocus()

        self.status = QtWidgets.QLabel("Start…")
        self.body.statusBar().addWidget(self.status, 1)
        self.body.statusBar().setSizeGripEnabled(False)   # róg okna należy do banera
        self.resize(1100, 690)
        global LANG
        saved = self.settings.value("lang", None)
        LANG = resolve(saved, QtCore.QLocale.system().name()[:2])
        if args.lang in LANGS:
            LANG = args.lang
        self.apply_theme()
        self.apply_texts()
        self.on_status("no_camera")
        self.worker = CameraWorker(args.index)
        self.worker.emissivity = float(self.settings.value("emissivity", 0.98))
        self.worker.frame.connect(self.on_frame)
        self.worker.status.connect(self.on_status)
        self.worker.log.connect(self.on_log)
        if not self.test_no_camera:
            self.worker.start()

    # ---- pełny ekran
    def enter_fullscreen(self, on):
        """Sam obraz na całym ekranie. Wyjście: przycisk ✕, Esc albo F11."""
        if on == self.fullscreen or (on and self.view.data is None):
            return
        self.fullscreen = on
        self.view.fill = on
        if on:
            self._was_maximized = self.isMaximized()
            self._log_visible = self.logdock.isVisible()
        self.head.setVisible(not on)
        self.scroll.setVisible(not on)
        self.body.statusBar().setVisible(not on)
        self.logdock.setVisible(not on and self._log_visible)
        self.banner.suspend(on)
        self.exit_button.setVisible(on)
        self.page.layout().setContentsMargins(*((0, 0, 0, 0) if on else (8, 8, 8, 4)))
        if on:
            self.showFullScreen()
        elif self._was_maximized:
            self.showMaximized()
        else:
            self.showNormal()
        self.view.update()

    # ---- język
    def settings_dialog(self):
        saved = self.settings.value("lang", None)
        return SettingsDialog(self, t, {c: LANG_NAMES[c] for c in LANGS}, saved if saved in LANGS else "auto", PAGE, VERSION, lambda: LANG)

    def choose_settings(self):
        self.settings_dialog().exec()

    def set_language(self, code):
        global LANG
        LANG = resolve(code, QtCore.QLocale.system().name()[:2])
        if code is None:
            self.settings.remove("lang")
        else:
            self.settings.setValue("lang", code)
        self.apply_texts()
        self.view.update()

    def set_theme(self, mode):
        self.theme = mode
        self.settings.setValue("theme", mode)
        self.apply_theme()
        self.apply_texts()

    def apply_theme(self):
        dark = self.theme == "dark"
        if self.theme == "system":
            try:
                import winreg
                with winreg.OpenKey(winreg.HKEY_CURRENT_USER, r"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize") as key:
                    dark = not bool(winreg.QueryValueEx(key, "AppsUseLightTheme")[0])
            except (OSError, ImportError):
                dark = QtWidgets.QApplication.styleHints().colorScheme() == QtCore.Qt.ColorScheme.Dark
        if getattr(self, "_dark", None) == dark:
            return
        self._dark = dark
        pal = QtGui.QPalette()
        for role, col in [(QtGui.QPalette.Window, "#182433" if dark else "#edf2f7"),
                          (QtGui.QPalette.WindowText, "#f1f5f9" if dark else "#142333"),
                          (QtGui.QPalette.Base, "#172231" if dark else "#ffffff"),
                          (QtGui.QPalette.Text, "#f1f5f9" if dark else "#142333"),
                          (QtGui.QPalette.Button, "#253345" if dark else "#ffffff"),
                          (QtGui.QPalette.ButtonText, "#f1f5f9" if dark else "#142333"),
                          (QtGui.QPalette.Highlight, "#ed8a24")]:
            pal.setColor(role, QtGui.QColor(col))
        for role in (QtGui.QPalette.WindowText, QtGui.QPalette.Text, QtGui.QPalette.ButtonText):
            pal.setColor(QtGui.QPalette.Disabled, role, QtGui.QColor("#8795a3"))
        QtWidgets.QApplication.setPalette(pal)
        # Elementy z własnym stylem nie przejmują nowej palety, więc kolor dostają wprost.
        self.ink = ink = "#f1f5f9" if dark else "#142333"
        self.brand.setStyleSheet(f"font-weight: 700; font-size: 15px; color: {ink}")
        self.settings_button.setStyleSheet("QToolButton { border: 2px solid rgba(127,127,127,115); border-radius: 18px; background: transparent; }"
                                           "QToolButton:hover, QToolButton:focus { border-color: #3b9eff; }")
        self.apply_icons()
        self.hint.setStyleSheet("color: " + ("#aab6c3" if dark else "#526273"))
        self.banner.set_ink(ink)
        self.view.update()

    def apply_icons(self):
        """W prawym górnym rogu jest tylko koło zębate; tryb i język są w oknie ustawień."""
        self.settings_button.setIcon(paker_icons.gear(self.ink))
        self.settings_button.setIconSize(QtCore.QSize(20, 20))

    def apply_controls(self):
        ready = self.view.data is not None
        for b, key in self.tr_buttons:
            b.setEnabled(ready or key in ("log", "folder") or (key == "record" and self.writer is not None))
        self.btn_area.setStyleSheet("background: #ed8a24; color: black" if self.view.area_mode else "")
        self.btn_range.setStyleSheet("background: #ed8a24; color: black" if self.high_range else "")

    def apply_texts(self):
        self.setWindowTitle(f"{APP_NAME} {VERSION} – {t('title')}")
        for b, key in self.tr_buttons:
            b.setText(t(key))
            if key == "rotate":
                b.setText(f"{t(key)} {self.view.rotation * 90}°")
            if key == "palette":
                b.setText(f"{t(key)}: {PALETTES[self.view.palette][0]}")
        if self.view.area_mode:
            self.btn_area.setText(t("area") + " ✓")
        if self.writer is not None:
            self.btn_rec.setText(t("stop"))
        if self.high_range:
            self.btn_range.setText(t("range_high"))
        self.hint.setText(t("connect_hint") if self.view.data is None else t("hint"))
        self.apply_icons()
        self.settings_button.setToolTip(t("settings"))
        self.exit_button.setToolTip(t("fullscreen_exit") + " (Esc)")
        self.logdock.setWindowTitle(t("log"))
        self.banner.render(LANG)
        self.apply_controls()
        if self.view.data is None and self.last_status_key:
            self.status.setText(t(self.last_status_key))
            self.view.status_text = t(self.last_status_key) + "\n" + t("connect_hint")
            self.view.update()

    # ---- zdarzenia z kamery
    def on_log(self, s):
        self.logbox.appendPlainText(time.strftime("%H:%M:%S ") + s)

    def on_status(self, key):
        self.last_status_key = key
        s = t(key)
        self.status.setText(s)
        if key in ("searching", "no_camera", "invalid_frame"):
            if self.writer is not None:
                self.toggle_rec()
            self.view.data = self.view.area = self.view.hover = self.view.drag = None
        if self.view.data is None:
            self.view.status_text = s + "\n" + t("connect_hint")
            self.hint.setText(t("connect_hint"))
            self.view.update()
        self.apply_controls()

    def on_frame(self, d):
        first = self.view.data is None
        self.view.set_frame(d)
        if first:
            self.apply_texts()
        self.record_frame()
        self._n += 1
        now = time.time()
        if now - self._t0 >= 1:
            self.fps = self._n / (now - self._t0)
            self._n, self._t0 = 0, now
        T, info = d["T"], d["info"]
        label = d["model"] + ("" if d["verified"] else t("exp_short"))
        txt = (f"{label}   {t('min')} {T.min():.1f}  {t('max')} {T.max():.1f}  {t('avg')} {T.mean():.1f}  "
               f"{t('center')} {T[d['h'] // 2, d['w'] // 2]:.1f} °C"
               f"   ε {float(info['emissivity']):.2f}   {t('range_high' if self.high_range else 'range_normal')}"
               f"   {t('core')} {float(info['temp_core']):.1f}   {self.fps:.0f} fps" + ("   ● REC" if self.writer else ""))
        self.status.setText(txt)
        self.view.status_text = txt
        if not d["verified"] and not self.warned:
            self.warned = True
            self.body.statusBar().showMessage(t("experimental", d["model"]), 10000)
        self.frames_seen += 1
        if self.test_frames and self.frames_seen >= self.test_frames:
            self.snapshot()
            self.grab().save(os.path.join(QtCore.QDir.tempPath(), f"termo_okno_{LANG}.png"))
            if self.writer is None:
                self.toggle_rec()
                QtCore.QTimer.singleShot(3000, lambda: (self.toggle_rec(), self.close()))
            self.test_frames = 0

    # ---- przyciski
    def rotate(self):
        self.view.rotation = (self.view.rotation + 1) % 4
        self.view.area = None
        self.settings.setValue("rotation", self.view.rotation)
        self.body.statusBar().showMessage(t("rotate_msg", self.view.rotation * 90), 2000)
        self.apply_texts()
        self.view.update()

    def next_palette(self):
        self.view.palette = (self.view.palette + 1) % len(PALETTES)
        self.settings.setValue("palette", self.view.palette)
        self.body.statusBar().showMessage(PALETTES[self.view.palette][0], 2000)
        self.apply_texts()
        self.view.update()

    def toggle_area(self):
        self.view.area_mode = not self.view.area_mode
        if not self.view.area_mode:
            self.view.area = None
        self.btn_area.setText(t("area") + (" ✓" if self.view.area_mode else ""))
        self.apply_controls()
        self.view.update()

    def choose_emissivity(self):
        labels = [f"{t(k)} {v:.2f}" for k, v in EMISSIVITY]
        cur = next((i for i, (_, v) in enumerate(EMISSIVITY) if abs(v - self.worker.emissivity) < 0.005), 0)
        item, ok = QtWidgets.QInputDialog.getItem(self, t("emissivity"), t("material", self.worker.emissivity), labels, cur, False)
        if ok:
            v = EMISSIVITY[labels.index(item)][1]
            self.settings.setValue("emissivity", v)
            self.worker.command("emissivity", v)

    def toggle_range(self):
        self.high_range = not self.high_range
        self.worker.command("range_high" if self.high_range else "range_normal")
        self.btn_range.setText(t("range_high") if self.high_range else t("range"))
        self.apply_controls()

    def toggle_log(self):
        self.logdock.setVisible(not self.logdock.isVisible())

    # ---- folder zapisu: domyślnie Pobrane/Paker/Termo, do zmiany w ustawieniach
    def set_folder(self, d):
        down = QtCore.QStandardPaths.writableLocation(QtCore.QStandardPaths.DownloadLocation)
        standard = os.path.normpath(os.path.join(down, "Paker", "Termo"))
        self.folder_standard = not d or os.path.normpath(d) == standard
        self.save_dir = standard if self.folder_standard else os.path.normpath(d)
        self.settings.setValue("save_dir", "" if self.folder_standard else self.save_dir)

    def ready_folder(self):
        try:
            os.makedirs(self.save_dir, exist_ok=True)
        except OSError:  # np. odłączony dysk
            self.set_folder("")
            os.makedirs(self.save_dir, exist_ok=True)
        return self.save_dir

    def open_folder(self):
        QtGui.QDesktopServices.openUrl(QtCore.QUrl.fromLocalFile(self.ready_folder()))

    def stamp(self):
        return "termo_" + time.strftime("%Y%m%d_%H%M%S")

    def snapshot(self):
        d = self.view.data
        if d is None:
            return
        os.makedirs(os.path.join(self.ready_folder(), "dane"), exist_ok=True)
        name = self.stamp()
        png = os.path.join(self.save_dir, name + ".png")
        self.view.render_image(1600, 900).save(png)
        base = os.path.join(self.save_dir, "dane", name)
        d["source"].astype("<u2").tofile(base + ".raw")
        d["T"].astype("<f4").tofile(base + "_C.f32")
        info, T = d["info"], d["T"]
        with open(base + ".txt", "w", encoding="utf-8") as f:
            f.write(f"kamera={d['model']} szer={d['w']} wys={d['h'] + ROWS_META} min={T.min():.3f} max={T.max():.3f} "
                    f"srodek={T[d['h'] // 2, d['w'] // 2]:.3f} srednia={T.mean():.3f} rdzen={float(info['temp_core']):.2f} "
                    f"emis={float(info['emissivity']):.3f} obrot={self.view.rotation * 90}\n")
        self.on_log(f"zrzut: {png}")
        self.body.statusBar().showMessage(t("saved", png), 5000)

    def toggle_rec(self):
        if self.writer is not None:
            self.writer.release()
            self.writer = None
            self.btn_rec.setText(t("record"))
            self.btn_rec.setStyleSheet("")
            self.on_log(f"nagranie zapisane: {self.rec_name}")
            self.body.statusBar().showMessage(t("saved", self.rec_name), 5000)
            return
        if self.view.data is None:
            return
        self.rec_name = os.path.join(self.ready_folder(), self.stamp() + ".mp4")
        # H.264 przez Media Foundation (wbudowane w Windows); zapasowo mp4v przez ffmpeg, jeśli jest
        self.writer = cv2.VideoWriter(self.rec_name, cv2.CAP_MSMF, cv2.VideoWriter_fourcc(*"H264"), 25, (1280, 720))
        if not self.writer.isOpened():
            self.writer = cv2.VideoWriter(self.rec_name, cv2.VideoWriter_fourcc(*"mp4v"), 25, (1280, 720))
        if not self.writer.isOpened():
            self.writer = None
            QtWidgets.QMessageBox.warning(self, APP_NAME, t("rec_fail"))
            return
        self.btn_rec.setText(t("stop"))
        self.btn_rec.setStyleSheet("color: red")
        self.on_log(f"nagrywanie: {self.rec_name}")

    def record_frame(self):
        if self.writer is None or self.view.data is None:
            return
        img = self.view.render_image(1280, 720)
        ptr = img.constBits()
        arr = np.frombuffer(ptr, np.uint8, count=img.bytesPerLine() * img.height()).reshape(img.height(), img.bytesPerLine())
        rgb = arr[:, :img.width() * 3].reshape(img.height(), img.width(), 3)
        self.writer.write(cv2.cvtColor(rgb, cv2.COLOR_RGB2BGR))

    def closeEvent(self, e):
        if self.writer is not None:
            self.toggle_rec()
        if self.worker.isRunning():
            self.worker.stop()
        self.banner.shutdown()
        super().closeEvent(e)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--index", type=int, default=None)
    ap.add_argument("--test", type=int, default=0)
    ap.add_argument("--lang", default=None)
    ap.add_argument("--no-camera", action="store_true", help="Do not enumerate or open camera devices (UI test only)")
    args = ap.parse_args()
    app = QtWidgets.QApplication(sys.argv)
    app.setApplicationName(APP_NAME)
    app.setStyle("Fusion")
    ico = os.path.join(HERE, "termo.ico")
    if os.path.exists(ico):
        app.setWindowIcon(QtGui.QIcon(ico))
    w = MainWindow(args)
    w.show()
    timer = QtCore.QTimer(w)
    timer.timeout.connect(w.apply_theme)
    timer.start(800)
    sys.exit(app.exec())


if __name__ == "__main__":
    main()
