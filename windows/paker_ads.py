"""Native Qt port of Paker's common banner contract (GPL-3.0, © 2026 PakerSoft (pakersoft.com)).
Only the public catalog and its graphics are fetched; no camera data is transmitted.
"""
import json
from pathlib import Path
from urllib.parse import urlencode, urljoin, urlsplit
from urllib.request import build_opener, HTTPRedirectHandler
from PySide6 import QtCore, QtGui, QtWidgets

# Obecny adres strony; stary (github.io) przekierowuje, a pobieranie celowo nie idzie za przekierowaniami.
SITE = "https://pakersoft.com/"
HOSTS = ("pakersoft.com", "jkusa87-art.github.io")
ME = "termo-s0-40"
HERE = Path(__file__).resolve().parent
FEEDBACK = {
    'pl': 'Prześlij uwagi',
    'en': 'Send feedback',
    'de': 'Feedback senden',
    'fr': 'Envoyer un avis',
    'es': 'Enviar comentarios',
    'it': 'Invia feedback',
    'pt': 'Enviar comentários',
    'nl': 'Feedback sturen',
    'cs': 'Poslat připomínky',
    'sk': 'Poslať pripomienky',
    'uk': 'Надіслати відгук',
    'ru': 'Отправить отзыв',
    'tr': 'Geri bildirim gönder',
    'zh': '发送反馈',
}


def safe(url):
    try:
        p = urlsplit(url)
        return p.scheme == "https" and p.hostname in HOSTS and p.port in (None, 443) and p.username is None
    except ValueError:
        return False


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def download(url, limit):
    if not safe(url):
        raise ValueError("outside catalog origin")
    with build_opener(NoRedirect()).open(url, timeout=4) as response:
        data = response.read(limit + 1)
        if len(data) > limit:
            raise ValueError("catalog size limit exceeded")
        return data


def pick(data, turn):
    choices = [x for x in data["banners"] if x.get("id") and x["id"] != ME
               and "windows" in x.get("platforms", []) and safe(x.get("url", ""))]
    return choices[turn % len(choices)] if choices else None

SEE_AT = {"pl": "Zobacz na PakerSoft.com", "en": "See on PakerSoft.com", "de": "Auf PakerSoft.com ansehen", "fr": "Voir sur PakerSoft.com", "es": "Ver en PakerSoft.com", "it": "Vedi su PakerSoft.com", "pt": "Ver em PakerSoft.com", "nl": "Bekijk op PakerSoft.com", "cs": "Zobrazit na PakerSoft.com", "sk": "Zobraziť na PakerSoft.com", "uk": "Переглянути на PakerSoft.com", "ru": "Открыть на PakerSoft.com", "tr": "PakerSoft.com’da gör", "zh": "在 PakerSoft.com 查看"}


class Fetch(QtCore.QThread):
    result = QtCore.Signal(object, bytes)

    def __init__(self, turn, fallback, parent):
        super().__init__(parent)
        self.turn, self.fallback = turn, fallback

    def run(self):
        item = self.fallback
        try:
            item = pick(json.loads(download(SITE + "banners.json", 250_000)), self.turn)
        except Exception:
            pass
        image = b""
        if item:
            try:
                url = urljoin(SITE, item.get("icon", ""))
                if safe(url) and urlsplit(url).path.lower().endswith(".png"):
                    image = download(urljoin(SITE, urlsplit(url).path), 200_000)
            except Exception:
                pass
        self.result.emit(item, image)


class PakerBanner(QtWidgets.QWidget):
    def __init__(self, settings, translate, parent=None, online=True, version=""):
        super().__init__(parent)
        self.version = version
        self.translate = translate
        self.lang = "en"
        self.item = None
        self.icon = QtGui.QPixmap()
        self.suspended = False       # pełny ekran: pasek ukryty także po pobraniu nowej listy
        self.setFixedHeight(48)
        layout = QtWidgets.QHBoxLayout(self)
        layout.setContentsMargins(12, 4, 12, 4)
        layout.setSpacing(10)
        self.image = QtWidgets.QLabel()
        self.image.setFixedSize(32, 32)
        self.title = QtWidgets.QLabel()
        self.sub = QtWidgets.QLabel()
        self.open = QtWidgets.QPushButton()
        self.open.setFixedHeight(28)
        self.open.setCursor(QtCore.Qt.PointingHandCursor)
        # „Prześlij uwagi”: Centrum zgłoszeń, skąd e-mail idzie na pakersoft@gmail.com
        self.feedback = QtWidgets.QPushButton()
        self.feedback.setFixedHeight(28)
        self.feedback.setCursor(QtCore.Qt.PointingHandCursor)
        self.feedback.clicked.connect(self.open_feedback)
        self.set_ink("#142333")
        self.open.clicked.connect(self.open_page)
        layout.addStretch(1)         # wyśrodkowana grupa, jak we wspólnym paker-ads.js
        for w in (self.image, self.title, self.sub, self.open):
            layout.addWidget(w)
        layout.addStretch(1)
        layout.addWidget(self.feedback)
        turn = int(settings.value("bannerTurn", 0))
        settings.setValue("bannerTurn", turn + 1)
        self.item = pick(json.loads((HERE / "banners.json").read_text(encoding="utf-8")), turn)
        self.icon = self.built_in(self.item)
        self.render()
        self.fetch = None
        if online:
            self.fetch = Fetch(turn, self.item, self)
            self.fetch.result.connect(self.received)
            self.fetch.start()

    @staticmethod
    def built_in(item):
        """Ikona z paczki programu - widoczna także bez internetu."""
        name = (item or {}).get("id", "")
        return QtGui.QPixmap(str(HERE / "banner" / f"{name}.png")) if name.replace("-", "").isalnum() else QtGui.QPixmap()

    def set_ink(self, ink):
        """Kolor napisów zgodny z motywem okna."""
        self.title.setStyleSheet(f"font-weight: 600; color: {ink}")
        self.sub.setStyleSheet(f"color: {ink}")
        self.open.setStyleSheet(f"QPushButton {{ border: 2px solid #f08a24; border-radius: 13px; padding: 0 12px; font-weight: 700; background: transparent; color: {ink}; }}")
        self.feedback.setStyleSheet(f"QPushButton {{ border: 1px solid rgba(128,128,128,150); border-radius: 13px; padding: 0 12px; font-weight: 600; background: transparent; color: {ink}; }}")

    def suspend(self, on):
        self.suspended = on
        self.setVisible(self.item is not None and not on)

    def paintEvent(self, event):
        p = QtGui.QPainter(self)
        p.fillRect(0, 0, self.width(), 1, QtGui.QColor(128, 128, 128, 90))

    def received(self, item, image):
        self.item = item
        self.icon = QtGui.QPixmap()
        if not image or not self.icon.loadFromData(image):
            self.icon = self.built_in(item)
        self.render()

    def render(self, language=None):
        if language:
            self.lang = language
        self.setVisible(self.item is not None and not self.suspended)
        if not self.item:
            return
        def local(key):
            d = self.item.get(key, {})
            return d.get(self.lang) or d.get("en", "")
        self.title.setText(local("titles"))
        self.sub.hide()   # sama nazwa i przycisk, bez opisu
        self.open.setText(SEE_AT.get(self.lang, SEE_AT["en"]) if self.width() >= 760 else "PakerSoft.com")
        name = FEEDBACK.get(self.lang, FEEDBACK["en"])
        self.feedback.setText("✉" if self.width() < 640 else "✉  " + name)
        self.feedback.setToolTip(name)
        self.feedback.setAccessibleName(name)
        self.image.setVisible(not self.icon.isNull())
        if not self.icon.isNull():
            self.image.setPixmap(self.icon.scaled(32, 32, QtCore.Qt.KeepAspectRatio, QtCore.Qt.SmoothTransformation))

    def resizeEvent(self, event):
        super().resizeEvent(event)
        w = event.size().width()
        if (w < 640) != (self.feedback.text() == "✉") or (w >= 760) != (self.open.text() != "PakerSoft.com"):
            self.render()

    def feedback_url(self):
        return SITE + "feedback/index.html#" + urlencode({"app": ME, "version": self.version, "platform": "Windows", "lang": "pl" if self.lang == "pl" else "en"})

    def open_feedback(self):
        QtGui.QDesktopServices.openUrl(QtCore.QUrl(self.feedback_url()))

    def open_page(self):
        if self.item:
            url = self.item["url"].replace("#biurowe", "#biuro")
            if safe(url):
                QtGui.QDesktopServices.openUrl(QtCore.QUrl(url))

    def shutdown(self):
        if self.fetch and self.fetch.isRunning():
            self.fetch.wait()
