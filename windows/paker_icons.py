"""Flagi i ikony wspólnego paska Paker, rysowane kodem (odpowiednik FlagButtons.cs i paker-theme.js).

GPL-3.0, © 2026 PakerSoft (pakersoft.com)
"""
import math
from PySide6 import QtCore, QtGui

C = QtGui.QColor
P = QtCore.QPointF


def _flag(p, code):
    """Flaga w układzie 60×40; w kole widać środek 10…50."""
    def rect(col, x, y, w, h):
        p.fillRect(QtCore.QRectF(x, y, w, h), C(col))

    def rows(a, b, c):
        rect(a, 0, 0, 60, 14), rect(b, 0, 13, 60, 14), rect(c, 0, 26, 60, 14)

    def cols(a, b, c):
        rect(a, 0, 0, 21, 40), rect(b, 20, 0, 21, 40), rect(c, 39, 0, 21, 40)

    def shape(col, *pts):
        p.setPen(QtCore.Qt.NoPen), p.setBrush(C(col))
        p.drawPolygon(QtGui.QPolygonF([P(*q) for q in pts]))

    def disc(col, x, y, r):
        p.setPen(QtCore.Qt.NoPen), p.setBrush(C(col))
        p.drawEllipse(P(x, y), r, r)

    def line(col, w, *xy):
        p.setPen(QtGui.QPen(C(col), w, QtCore.Qt.SolidLine, QtCore.Qt.FlatCap))
        p.drawLine(P(*xy[:2]), P(*xy[2:]))

    def star(x, y, r, col):
        pts = []
        for i in range(10):
            a, rr = -math.pi / 2 + i * math.pi / 5, r * (0.4 if i % 2 else 1)
            pts.append((x + rr * math.cos(a), y + rr * math.sin(a)))
        shape(col, *pts)

    if code == "pl":
        rect("#ffffff", 0, 0, 60, 20), rect("#dc143c", 0, 20, 60, 20)
    elif code == "en":
        rect("#012169", 0, 0, 60, 40)
        for col, w in (("#ffffff", 8), ("#c8102e", 3)):
            line(col, w, 0, 0, 60, 40), line(col, w, 60, 0, 0, 40)
        for col, w in (("#ffffff", 13), ("#c8102e", 7)):
            line(col, w, 30, 0, 30, 40), line(col, w, 0, 20, 60, 20)
    elif code == "de":
        rows("#000000", "#dd0000", "#ffce00")
    elif code == "fr":
        cols("#0055a4", "#ffffff", "#ef4135")
    elif code == "es":
        rect("#c60b1e", 0, 0, 60, 40), rect("#ffc400", 0, 10, 60, 20)
    elif code == "it":
        cols("#009246", "#ffffff", "#ce2b37")
    elif code == "pt":
        rect("#ff0000", 0, 0, 60, 40), rect("#006600", 0, 0, 24, 40)
        disc("#ffd400", 24, 20, 7), disc("#ffffff", 24, 20, 4)
    elif code == "nl":
        rows("#ae1c28", "#ffffff", "#21468b")
    elif code == "cs":
        rect("#ffffff", 0, 0, 60, 20), rect("#d7141a", 0, 20, 60, 20)
        shape("#11457e", (0, 0), (34, 20), (0, 40))
    elif code == "sk":
        rows("#ffffff", "#0b4ea2", "#ee1c25")
        shape("#ffffff", (19, 8), (33, 8), (33, 22.5), (26, 31.5), (19, 22.5))
        shape("#ee1c25", (20, 9), (32, 9), (32, 22), (26, 30), (20, 22))
        line("#ffffff", 2.2, 26, 12, 26, 25), line("#ffffff", 2.2, 22, 17, 30, 17)
    elif code == "uk":
        rect("#0057b7", 0, 0, 60, 20), rect("#ffd700", 0, 20, 60, 20)
    elif code == "ru":
        rows("#ffffff", "#0039a6", "#d52b1e")
    elif code == "tr":
        rect("#e30a17", 0, 0, 60, 40)
        disc("#ffffff", 27, 20, 10), disc("#e30a17", 30, 20, 8), star(38, 20, 5, "#ffffff")
    elif code == "zh":
        rect("#de2910", 0, 0, 60, 40)
        for x, y, r in ((22, 13, 7), (33, 5, 2.2), (37, 11, 2.2), (37, 18, 2.2), (33, 24, 2.2)):
            star(x, y, r, "#ffde00")
    else:
        rect("#888888", 0, 0, 60, 40)


def _canvas(size, draw):
    """Rysunek w siatce 24×24, w kilku gęstościach - ostry także przy skalowaniu Windows."""
    icon = QtGui.QIcon()
    for ratio in (1, 1.5, 2, 3):
        side = round(size * ratio)
        pix = QtGui.QPixmap(side, side)
        pix.fill(QtCore.Qt.transparent)
        p = QtGui.QPainter(pix)
        p.setRenderHint(QtGui.QPainter.Antialiasing)
        p.scale(side / 24, side / 24)
        draw(p)
        p.end()
        pix.setDevicePixelRatio(ratio)
        icon.addPixmap(pix)
    return icon


def flag(code, ink, size=32):
    """Okrągła flaga; kod „auto” to globus dla pozycji „Język systemu”."""
    def draw(p):
        if code == "auto":
            p.setPen(QtGui.QPen(C(ink), 1.8))
            p.drawEllipse(P(12, 12), 9, 9)
            p.drawEllipse(P(12, 12), 4, 9)
            p.drawLine(P(3, 12), P(21, 12))
            return
        circle = QtGui.QPainterPath()
        circle.addEllipse(P(12, 12), 11.6, 11.6)
        p.save()
        p.setClipPath(circle)
        p.scale(24 / 40, 24 / 40)
        p.translate(-10, 0)
        _flag(p, code)
        p.restore()
        p.setPen(QtGui.QPen(C(127, 127, 127, 150), 0.8))
        p.setBrush(QtCore.Qt.NoBrush)
        p.drawEllipse(P(12, 12), 11.5, 11.5)
    return _canvas(size, draw)


def theme(mode, ink, size=20):
    def draw(p):
        p.setPen(QtGui.QPen(C(ink), 1.8, QtCore.Qt.SolidLine, QtCore.Qt.RoundCap))
        if mode == "light":
            for i in range(8):
                a = i * math.pi / 4
                p.drawLine(P(12 + 7 * math.cos(a), 12 + 7 * math.sin(a)), P(12 + 10 * math.cos(a), 12 + 10 * math.sin(a)))
            p.setBrush(C(ink))
            p.drawEllipse(P(12, 12), 4, 4)
        elif mode == "dark":
            moon, cut = QtGui.QPainterPath(), QtGui.QPainterPath()
            moon.addEllipse(QtCore.QRectF(4, 4, 16, 16))
            cut.addEllipse(QtCore.QRectF(9, 1.5, 15, 15))
            p.fillPath(moon.subtracted(cut), C(ink))
        else:
            p.drawEllipse(P(12, 12), 9, 9)
            p.setBrush(C(ink))
            p.drawPie(QtCore.QRectF(3, 3, 18, 18), 90 * 16, 180 * 16)
    return _canvas(size, draw)


def gear(ink, size=20):
    def draw(p):
        pts = []
        for i in range(8):
            a = i * math.pi / 4
            for r, d in ((7.9, -0.30), (10.5, -0.19), (10.5, 0.19), (7.9, 0.30)):
                pts.append(P(12 + r * math.cos(a + d), 12 + r * math.sin(a + d)))
        path = QtGui.QPainterPath()
        path.addPolygon(QtGui.QPolygonF(pts))
        path.closeSubpath()
        path.addEllipse(P(12, 12), 3.6, 3.6)
        p.fillPath(path, C(ink))
    return _canvas(size, draw)
