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

    def test_catalog(self):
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
