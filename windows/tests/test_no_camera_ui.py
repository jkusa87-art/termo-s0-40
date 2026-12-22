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
            if out:
                w.grab().save(os.path.join(out, 'win_normal.png'))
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
