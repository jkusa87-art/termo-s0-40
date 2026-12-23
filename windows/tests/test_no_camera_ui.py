"""Actual Qt widgets with no device enumeration. No hardware simulation or measurements."""
import os
os.environ['QT_QPA_PLATFORM'] = 'offscreen'
import unittest
from types import SimpleNamespace
from PySide6 import QtCore, QtWidgets
from termo_app import MainWindow, TR
from termo_ui import LANGS, UI, resolve
from paker_ads import pick, safe, HERE
import json
import tempfile


class TestUi(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.app = QtWidgets.QApplication.instance() or QtWidgets.QApplication([])
        cls.tmp = tempfile.TemporaryDirectory()
        QtCore.QSettings.setDefaultFormat(QtCore.QSettings.IniFormat)
        QtCore.QSettings.setPath(QtCore.QSettings.IniFormat, QtCore.QSettings.UserScope, cls.tmp.name)

    def test_native_widgets_without_camera(self):
        w = MainWindow(SimpleNamespace(test=0, index=None, lang='en', no_camera=True))
        try:
            w.show()
            self.app.processEvents()
            self.assertIsNone(w.view.data)
            self.assertFalse(w.worker.isRunning())
            for code in LANGS:
                w.set_language(code)
                for b, key in w.tr_buttons:
                    self.assertEqual(b.isEnabled(), key in ('log', 'folder'), key)
                    self.assertTrue(b.text())
                self.assertIn('by Paker', w.windowTitle())
                self.assertTrue(w.view.status_text)
            for mode in ('light', 'dark', 'system'):
                w.set_theme(mode)
                self.app.processEvents()
                self.assertEqual(w.settings.value('theme'), mode)
            for state in ('invalid_frame', 'searching', 'no_camera'):
                w.on_status(state)
                self.assertIsNone(w.view.data)
                self.assertFalse(w.btn_rec.isEnabled())
            self.assertIsNone(w.writer)
            self.assertFalse(w.view.empty_logo.isNull())
        finally:
            w.close()

    def test_fullscreen_and_banner(self):
        import numpy as np
        w = MainWindow(SimpleNamespace(test=0, index=None, lang='pl', no_camera=True))
        try:
            w.show()
            self.app.processEvents()
            w.enter_fullscreen(True)
            self.assertFalse(w.fullscreen)       # bez obrazu nie ma pełnego ekranu
            T = np.tile(np.linspace(20, 36, 256, dtype=np.float32), (192, 1))
            w.view.set_frame({'T': T, 'raw': T.astype(np.uint16)})
            w.apply_controls()
            before = w.view.render_image(1600, 900)
            w.enter_fullscreen(True)
            self.app.processEvents()
            self.assertEqual(w.view.size(), w.size())
            shot = w.view.grab()
            self.assertEqual(w.view.dst, QtCore.QRectF(w.view.rect()))
            self.assertEqual(w.view._to_img(QtCore.QPointF(w.view.width() - 1, w.view.height() - 1), False), (255, 191))
            w.banner.received(w.banner.item, b'')
            self.assertFalse(w.banner.isVisible())
            self.assertEqual(before, w.view.render_image(1600, 900))   # zrzut nie zależy od pełnego ekranu
            out = os.environ.get('TERMO_SHOTS')
            if out:
                shot.save(os.path.join(out, 'win_full.png'))
            w.enter_fullscreen(False)
            self.app.processEvents()
            self.assertTrue(w.banner.isVisible() and w.head.isVisible() and w.scroll.isVisible())
            self.assertFalse(w.exit_button.isVisible())
            self.assertEqual(w.banner.height(), 48)
            self.assertFalse(w.banner.icon.isNull())
            self.assertTrue(w.banner.feedback_url().startswith("https://pakersoft.com/feedback/index.html#app=termo-s0-40&version="))
            if out:
                w.grab().save(os.path.join(out, 'win_normal.png'))
        finally:
            w.close()

    def test_theme_contrast_and_banner_at_bottom(self):
        w = MainWindow(SimpleNamespace(test=0, index=None, lang='pl', no_camera=True))
        try:
            w.show()
            for mode in ('light', 'dark', 'light', 'dark'):
                w.set_theme(mode)
                self.app.processEvents()
                shot = w.grab().toImage()
                for x in (w.brand, w.settings_button,
                          w.banner.title, w.banner.sub, w.banner.open, w.banner.feedback, w.status):
                    r = QtCore.QRect(x.mapTo(w, QtCore.QPoint(0, 0)), x.size()).adjusted(8, 5, -8, -5)
                    light = [shot.pixelColor(i, j).lightness() for i in range(r.left(), r.right()) for j in range(r.top(), r.bottom())]
                    if x.text():
                        ink = x.palette().color(x.foregroundRole()).lightness()
                        self.assertGreater(ink, 200) if mode == 'dark' else self.assertLess(ink, 90)
                    self.assertGreater(max(light) - min(light), 100, (mode, x.toolTip() or x.text()))
                out = os.environ.get('TERMO_SHOTS')
                if out:
                    w.grab().save(os.path.join(out, f'win_{mode}.png'))
            # Standard rodziny: w rogu jest tylko koło zębate 36 px, 8 px od góry i 12 px od prawej.
            self.assertEqual(w.head.findChildren(QtWidgets.QToolButton), [w.settings_button])
            r = QtCore.QRect(w.settings_button.mapTo(w, QtCore.QPoint(0, 0)), w.settings_button.size())
            self.assertEqual((r.width(), r.height(), r.y(), w.width() - r.x() - r.width()), (36, 36, 8, 12))
            d = w.settings_dialog()
            d.show()
            self.assertEqual((len(d.modes), len(d.langs)), (3, 15))
            for mode in ('dark', 'light'):
                d.modes[mode].click()
                self.assertEqual((w.theme, d.modes[mode].isChecked(), d.modes['system'].isChecked()), (mode, True, False))
                for code in LANGS:
                    d.langs[code].click()
                    self.app.processEvents()
                    self.assertEqual([c for c, b in d.langs.items() if b.isChecked()], [code])
                    for b in (*d.modes.values(), *d.langs.values(), d.ok):
                        self.assertEqual(b.height(), 40)
                        self.assertLessEqual(b.fontMetrics().horizontalAdvance(b.text()) + (54 if b is not d.ok else 24), b.width(), (code, b.text()))
                    if out and code in ('pl', 'de'):
                        d.grab().save(os.path.join(out, f'win_ustawienia_{mode}_{code}.png'))
            d.langs['auto'].click()
            self.assertIsNone(w.settings.value('lang', None))
            d.ok.click()
            self.assertFalse(d.isVisible())
            for log in (False, True):
                w.logdock.setVisible(log)
                self.app.processEvents()
                bottom = w.banner.mapTo(w, QtCore.QPoint(0, w.banner.height())).y()
                self.assertEqual(bottom, w.height())
                bar = w.body.statusBar()
                self.assertLessEqual(bar.mapTo(w, QtCore.QPoint(0, bar.height())).y(), bottom - w.banner.height())
        finally:
            w.close()

    def test_catalog(self):
        self.assertTrue(safe('https://pakersoft.com/banners.json'))
        self.assertFalse(safe('https://pakersoft.com.evil.test/'))
        self.assertFalse(safe('https://jkusa87-art.github.io.evil.test/'))
        self.assertFalse(safe('http://jkusa87-art.github.io/'))
        self.assertTrue(safe('https://jkusa87-art.github.io/?app=paker#pliki'))
        item = pick(json.loads((HERE / 'banners.json').read_text(encoding='utf-8')), 0)
        self.assertNotEqual(item['id'], 'termo-s0-40')
        self.assertEqual(len(item['titles']), 14)
        self.assertEqual(resolve(None, 'ja'), 'en')
        self.assertTrue(set(TR).issubset(UI))
        for row in UI.values():
            self.assertEqual(set(row), set(LANGS))
            self.assertTrue(all(row.values()))
        self.assertEqual(resolve('pl','de'), 'pl')
