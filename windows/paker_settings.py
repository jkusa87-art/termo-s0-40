"""Standardowe okno ustawień Paker (odpowiednik SettingsForm.cs i paker-theme.js): tryb, język, strona programu, wersja."""
from PySide6 import QtCore, QtGui, QtWidgets

import paker_icons

SYSTEM = {"pl": "System", "en": "System", "zh": "系统", "de": "System", "fr": "Système", "es": "Sistema", "it": "Sistema", "pt": "Sistema",
          "nl": "Systeem", "cs": "Systém", "sk": "Systém", "uk": "Система", "ru": "Система", "tr": "Sistem"}

FOLDER = {'en': ('Save folder', 'Change', 'Default'), 'pl': ('Folder zapisu', 'Zmień', 'Domyślny'), 'de': ('Speicherordner', 'Ändern', 'Standard'), 'fr': ('Dossier d’enregistrement', 'Modifier', 'Par défaut'), 'es': ('Carpeta de guardado', 'Cambiar', 'Predeterminada'), 'it': ('Cartella di salvataggio', 'Cambia', 'Predefinita'), 'pt': ('Pasta de gravação', 'Alterar', 'Predefinida'), 'nl': ('Opslagmap', 'Wijzigen', 'Standaard'), 'cs': ('Složka pro ukládání', 'Změnit', 'Výchozí'), 'sk': ('Priečinok na ukladanie', 'Zmeniť', 'Predvolený'), 'uk': ('Папка збереження', 'Змінити', 'Типова'), 'ru': ('Папка сохранения', 'Изменить', 'По умолчанию'), 'tr': ('Kayıt klasörü', 'Değiştir', 'Varsayılan'), 'zh': ('保存文件夹', '更改', '默认')}

HOW = {'pl': 'Jak to działa', 'en': 'How it works', 'de': 'So funktioniert es', 'fr': 'Comment ça marche', 'es': 'Cómo funciona', 'it': 'Come funziona', 'pt': 'Como funciona', 'nl': 'Zo werkt het', 'cs': 'Jak to funguje', 'sk': 'Ako to funguje', 'uk': 'Як це працює', 'ru': 'Как это работает', 'tr': 'Nasıl çalışır', 'zh': '使用方法'}  # instrukcja: pakersoft.com/pomoc


class SettingsDialog(QtWidgets.QDialog):
    """Zmiany działają od razu; okno zamyka OK, Enter, Esc albo X."""

    def __init__(self, owner, t, names, language, page, version, lang):
        super().__init__(owner)
        self.owner, self.t, self.names, self.language, self.lang = owner, t, names, language, lang
        self.setWindowFlag(QtCore.Qt.WindowContextHelpButtonHint, False)
        root = QtWidgets.QVBoxLayout(self)
        root.setContentsMargins(18, 16, 18, 16)
        root.setSpacing(8)
        self.modes, self.langs = {}, {}
        row = QtWidgets.QHBoxLayout()
        row.setSpacing(8)
        for mode in ("system", "light", "dark"):
            row.addWidget(self._button(self.modes, mode, lambda m=mode: self._theme(m)), 1)
        root.addLayout(row)
        self.head = QtWidgets.QLabel()
        self.head.setContentsMargins(0, 8, 0, 0)
        root.addWidget(self.head)
        grid = QtWidgets.QGridLayout()
        grid.setSpacing(8)
        for i, code in enumerate(("auto", *names)):
            grid.addWidget(self._button(self.langs, code, lambda c=code: self._language(c)), i // 2, i % 2)
        root.addLayout(grid)
        self.fhead = QtWidgets.QLabel()
        self.fhead.setContentsMargins(0, 8, 0, 0)
        root.addWidget(self.fhead)
        frow = QtWidgets.QHBoxLayout()
        frow.setSpacing(8)
        self.folder = {}
        for key, action in (("open", owner.open_folder), ("pick", self._pick), ("reset", lambda: self._folder(""))):
            b = self._button(self.folder, key, action)
            b.setCheckable(False)
            b.setMinimumWidth(0)
            frow.addWidget(b, 1 if key == "open" else 0)
        root.addLayout(frow)
        self.how = QtWidgets.QPushButton()
        self.how.setFixedHeight(40)
        self.how.setAutoDefault(False)
        self.how.setCursor(QtCore.Qt.PointingHandCursor)
        self.how.clicked.connect(self._guide)
        root.addSpacing(4)
        root.addWidget(self.how)
        foot = QtWidgets.QHBoxLayout()
        self.link = QtWidgets.QLabel()
        self.link.linkActivated.connect(lambda _: QtGui.QDesktopServices.openUrl(QtCore.QUrl(page)))
        self.link.setTextInteractionFlags(QtCore.Qt.TextBrowserInteraction)
        self.version = version
        self.ok = QtWidgets.QPushButton("OK")
        self.ok.setDefault(True)
        self.ok.setFixedHeight(40)
        self.ok.setMinimumWidth(110)
        self.ok.clicked.connect(self.accept)
        foot.addWidget(self.link, 1)
        foot.addWidget(self.ok)
        root.addSpacing(6)
        root.addLayout(foot)
        self.refresh()

    def _button(self, group, key, action):
        b = QtWidgets.QPushButton()
        b.setFixedHeight(40)
        b.setMinimumWidth(170 if group is self.langs else 130)
        b.setCheckable(True)
        b.setAutoDefault(False)
        b.setCursor(QtCore.Qt.PointingHandCursor)
        b.clicked.connect(lambda checked=False: action())
        group[key] = b
        return b

    def _theme(self, mode):
        self.owner.set_theme(mode)
        self.refresh()

    def _language(self, code):
        self.language = code
        self.owner.set_language(None if code == "auto" else code)
        self.refresh()

    def _guide(self):
        QtGui.QDesktopServices.openUrl(QtCore.QUrl(f"https://pakersoft.com/pomoc/?app=termo-s0-40&lang={self.lang()}&theme={'dark' if self.owner._dark else 'light'}"))

    def _pick(self):
        d = QtWidgets.QFileDialog.getExistingDirectory(self, FOLDER[self.lang()][0], self.owner.ready_folder())
        if d:
            self._folder(d)

    def _folder(self, d):
        self.owner.set_folder(d)
        self.refresh()

    def refresh(self):
        t, o, dark = self.t, self.owner, self.owner._dark
        ink, back, line, on = ("#f1f5f9", "#253345", "#46586d", "#3d2f1e") if dark else ("#142333", "#ffffff", "#c3cdd8", "#fff1e0")
        self.setWindowTitle(t("settings"))
        self.setStyleSheet(
            f"QDialog {{ background: {'#182433' if dark else '#edf2f7'}; }} QLabel {{ color: {ink}; }}"
            f"QPushButton {{ color: {ink}; background: {back}; border: 1px solid {line}; border-radius: 9px; padding: 0 12px; text-align: left; font-size: 13px; }}"
            f"QPushButton:hover, QPushButton:focus {{ border-color: #3b9eff; }} QPushButton:checked {{ background: {on}; border: 2px solid #ed8a24; }}"
            "QPushButton:default { background: #ed8a24; border-color: #ed8a24; color: #1b1206; font-weight: 700; text-align: center; }")
        for mode, b in self.modes.items():
            b.setText(SYSTEM[self.lang()] if mode == "system" else t("theme_" + mode))
            b.setIcon(paker_icons.theme(mode, ink))
            b.setIconSize(QtCore.QSize(20, 20))
            b.setChecked(o.theme == mode)
        for code, b in self.langs.items():
            b.setText(t("language_system") if code == "auto" else self.names[code])
            b.setIcon(paker_icons.flag(code, ink))
            b.setIconSize(QtCore.QSize(24, 24))
            b.setChecked(self.language == code)
        name, change, default = FOLDER[self.lang()]
        self.fhead.setText(f"<b>{name}</b>")
        path = self.folder["open"]
        path.setToolTip(o.save_dir)
        path.setText(path.fontMetrics().elidedText(o.save_dir, QtCore.Qt.ElideMiddle, 250))
        self.folder["pick"].setText(change)
        self.folder["reset"].setText(default)
        self.folder["reset"].setVisible(not o.folder_standard)
        self.how.setText(HOW[self.lang()])
        self.how.setStyleSheet("text-align: center; font-weight: 600;")
        self.head.setText(f"<b>{t('language')}</b>")
        self.link.setText(f"<a href='x' style='color: {'#7dbbff' if dark else '#0b63b8'}'>{t('page')}</a> · {self.version}")
