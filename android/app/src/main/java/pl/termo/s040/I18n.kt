package pl.termo.s040

import android.content.SharedPreferences
import java.util.Locale

/** Tłumaczenia interfejsu: polski, angielski, chiński (uproszczony). Logi diagnostyczne zostają po polsku. */
object I18n {
    enum class Lang(val code: String, val label: String, val flag: String) { PL("pl", "Polski", "🇵🇱"), EN("en", "English", "🇬🇧"), ZH("zh", "中文", "🇨🇳"), DE("de", "Deutsch", "🇩🇪"), FR("fr", "Français", "🇫🇷"), ES("es", "Español", "🇪🇸"), IT("it", "Italiano", "🇮🇹"), PT("pt", "Português", "🇵🇹"), NL("nl", "Nederlands", "🇳🇱"), CS("cs", "Čeština", "🇨🇿"), SK("sk", "Slovenčina", "🇸🇰"), UK("uk", "Українська", "🇺🇦"), RU("ru", "Русский", "🇷🇺"), TR("tr", "Türkçe", "🇹🇷") }

    @Volatile var lang = Lang.EN
        private set

    fun init(prefs: SharedPreferences) {
        val saved = prefs.getString("lang", null)
        lang = resolve(saved, Locale.getDefault().language)
    }

    fun resolve(saved: String?, system: String): Lang = Lang.entries.firstOrNull { it.code == saved } ?: Lang.entries.firstOrNull { it.code == system } ?: Lang.EN

    fun set(l: Lang?, prefs: SharedPreferences) {
        lang = resolve(l?.code, Locale.getDefault().language)
        prefs.edit().putString("lang", l?.code).apply()
    }

    fun t(key: String): String = lookup(key, lang)
    fun lookup(key: String, l: Lang): String = UI[key]?.getOrNull(l.ordinal) ?: UI[key]?.getOrNull(1) ?: S[key]?.getOrNull(l.ordinal) ?: S[key]?.getOrNull(1) ?: key
    const val APP_NAME = "Termo S0-40 by Paker"
    fun f(key: String, vararg args: Any?): String = t(key).format(*args)

    private val UI = mapOf(
        "tagline" to arrayOf("Kamera termowizyjna USB", "USB thermal camera", "USB 热像仪", "USB-Wärmebildkamera", "Caméra thermique USB", "Cámara térmica USB", "Termocamera USB", "Câmara térmica USB", "USB-warmtebeeldcamera", "USB termokamera", "USB termokamera", "USB-тепловізор", "USB-тепловизор", "USB termal kamera"),
        "share" to arrayOf("Udostępnij pomiar", "Share measurement", "分享测量", "Messung teilen", "Partager la mesure", "Compartir medición", "Condividi misurazione", "Partilhar medição", "Meting delen", "Sdílet měření", "Zdieľať meranie", "Поділитися вимірюванням", "Поделиться измерением", "Ölçümü paylaş"),
        "share_saved" to arrayOf("Zapisano %s. W przeglądarce naciśnij „Otwórz pomiar” i wskaż ten plik.", "Saved %s. In the browser, tap “Open measurement” and choose this file.", "已保存 %s。在浏览器中点按“打开测量文件”并选择此文件。", "Gespeichert: %s. Im Browser „Messung öffnen“ antippen und diese Datei wählen.", "Enregistré : %s. Dans le navigateur, touchez « Ouvrir une mesure » et choisissez ce fichier.", "Guardado: %s. En el navegador, toca «Abrir medición» y elige este archivo.", "Salvato: %s. Nel browser tocca “Apri misurazione” e scegli questo file.", "Guardado: %s. No navegador, toque em «Abrir medição» e escolha este ficheiro.", "Opgeslagen: %s. Tik in de browser op ‘Meting openen’ en kies dit bestand.", "Uloženo: %s. V prohlížeči klepněte na „Otevřít měření“ a vyberte tento soubor.", "Uložené: %s. V prehliadači klepnite na „Otvoriť meranie“ a vyberte tento súbor.", "Збережено: %s. У браузері натисніть «Відкрити вимірювання» та виберіть цей файл.", "Сохранено: %s. В браузере нажмите «Открыть измерение» и выберите этот файл.", "Kaydedildi: %s. Tarayıcıda “Ölçümü aç”a dokunun ve bu dosyayı seçin."),
        "share_web" to arrayOf("Otwórz w przeglądarce", "Open in browser", "在浏览器中打开", "Im Browser öffnen", "Ouvrir dans le navigateur", "Abrir en el navegador", "Apri nel browser", "Abrir no navegador", "Openen in browser", "Otevřít v prohlížeči", "Otvoriť v prehliadači", "Відкрити у браузері", "Открыть в браузере", "Tarayıcıda aç"),
        "share_send" to arrayOf("Wyślij plik", "Send file", "发送文件", "Datei senden", "Envoyer le fichier", "Enviar archivo", "Invia file", "Enviar ficheiro", "Bestand verzenden", "Odeslat soubor", "Odoslať súbor", "Надіслати файл", "Отправить файл", "Dosyayı gönder"),
        "share_fail" to arrayOf("Nie udało się zapisać pomiaru", "Could not save the measurement", "无法保存测量", "Messung konnte nicht gespeichert werden", "Impossible d’enregistrer la mesure", "No se pudo guardar la medición", "Impossibile salvare la misurazione", "Não foi possível guardar a medição", "Meting kon niet worden opgeslagen", "Měření se nepodařilo uložit", "Meranie sa nepodarilo uložiť", "Не вдалося зберегти вимірювання", "Не удалось сохранить измерение", "Ölçüm kaydedilemedi"),
        "fullscreen" to arrayOf("Pełny ekran", "Full screen", "全屏", "Vollbild", "Plein écran", "Pantalla completa", "Schermo intero", "Ecrã inteiro", "Volledig scherm", "Celá obrazovka", "Celá obrazovka", "На весь екран", "Во весь экран", "Tam ekran"),
        "fullscreen_exit" to arrayOf("Zamknij pełny ekran", "Exit full screen", "退出全屏", "Vollbild beenden", "Quitter le plein écran", "Salir de pantalla completa", "Esci da schermo intero", "Sair do ecrã inteiro", "Volledig scherm sluiten", "Ukončit celou obrazovku", "Ukončiť celú obrazovku", "Вийти з повного екрана", "Выйти из полноэкранного режима", "Tam ekrandan çık"),
        "shutter" to arrayOf("Migawka (kalibracja)", "Shutter (calibration)", "快门校准", "Verschluss (Kalibrierung)", "Obturateur (étalonnage)", "Obturador (calibración)", "Otturatore (calibrazione)", "Obturador (calibração)", "Sluiter (kalibratie)", "Závěrka (kalibrace)", "Uzávierka (kalibrácia)", "Затвор (калібрування)", "Затвор (калибровка)", "Deklanşör (kalibrasyon)"),
        "rotate" to arrayOf("Obrót", "Rotate", "旋转", "Drehen", "Rotation", "Girar", "Ruota", "Rodar", "Draaien", "Otočit", "Otočiť", "Обернути", "Поворот", "Döndür"),
        "palette" to arrayOf("Paleta", "Palette", "调色板", "Palette", "Palette", "Paleta", "Tavolozza", "Paleta", "Palet", "Paleta", "Paleta", "Палітра", "Палитра", "Palet"),
        "emissivity" to arrayOf("Emisyjność", "Emissivity", "发射率", "Emissionsgrad", "Émissivité", "Emisividad", "Emissività", "Emissividade", "Emissiviteit", "Emisivita", "Emisivita", "Випромінювальна здатність", "Излучательная способность", "Emisivite"),
        "area" to arrayOf("Obszar", "Area", "区域", "Bereich", "Zone", "Área", "Area", "Área", "Gebied", "Oblast", "Oblasť", "Область", "Область", "Alan"),
        "record" to arrayOf("● Nagraj", "● Record", "● 录像", "● Aufnahme", "● Enregistrer", "● Grabar", "● Registra", "● Gravar", "● Opnemen", "● Nahrát", "● Nahrávať", "● Запис", "● Запись", "● Kaydet"),
        "stop" to arrayOf("■ Stop", "■ Stop", "■ 停止", "■ Stopp", "■ Arrêter", "■ Detener", "■ Ferma", "■ Parar", "■ Stop", "■ Zastavit", "■ Zastaviť", "■ Стоп", "■ Стоп", "■ Durdur"),
        "snapshot" to arrayOf("Zrzut", "Snapshot", "截图", "Schnappschuss", "Capture", "Captura", "Istantanea", "Captura", "Momentopname", "Snímek", "Snímka", "Знімок", "Снимок", "Anlık görüntü"),
        "range" to arrayOf("Zakres", "Range", "量程", "Messbereich", "Plage", "Rango", "Intervallo", "Faixa", "Meetbereik", "Rozsah", "Rozsah", "Діапазон", "Диапазон", "Aralık"),
        "range_high" to arrayOf("Wysoki zakres", "High range", "高温档", "Hoher Bereich", "Plage haute", "Rango alto", "Intervallo alto", "Faixa alta", "Hoog bereik", "Vysoký rozsah", "Vysoký rozsah", "Високий діапазон", "Высокий диапазон", "Yüksek aralık"),
        "range_normal" to arrayOf("Normalny zakres", "Normal range", "常温档", "Normalbereich", "Plage normale", "Rango normal", "Intervallo normale", "Faixa normal", "Normaal bereik", "Normální rozsah", "Normálny rozsah", "Звичайний діапазон", "Обычный диапазон", "Normal aralık"),
        "log" to arrayOf("Dziennik", "Log", "日志", "Protokoll", "Journal", "Registro", "Registro", "Registo", "Logboek", "Protokol", "Denník", "Журнал", "Журнал", "Günlük"),
        "folder" to arrayOf("Folder", "Folder", "文件夹", "Ordner", "Dossier", "Carpeta", "Cartella", "Pasta", "Map", "Složka", "Priečinok", "Папка", "Папка", "Klasör"),
        "cancel" to arrayOf("Anuluj", "Cancel", "取消", "Abbrechen", "Annuler", "Cancelar", "Annulla", "Cancelar", "Annuleren", "Zrušit", "Zrušiť", "Скасувати", "Отмена", "İptal"),
        "settings" to arrayOf("Ustawienia", "Settings", "设置", "Einstellungen", "Paramètres", "Ajustes", "Impostazioni", "Definições", "Instellingen", "Nastavení", "Nastavenia", "Налаштування", "Настройки", "Ayarlar"),
        "language" to arrayOf("Język", "Language", "语言", "Sprache", "Langue", "Idioma", "Lingua", "Idioma", "Taal", "Jazyk", "Jazyk", "Мова", "Язык", "Dil"),
        "language_system" to arrayOf("Język systemu", "System language", "系统语言", "Systemsprache", "Langue du système", "Idioma del sistema", "Lingua di sistema", "Idioma do sistema", "Systeemtaal", "Jazyk systému", "Jazyk systému", "Мова системи", "Язык системы", "Sistem dili"),
        "theme" to arrayOf("Motyw", "Theme", "主题", "Design", "Thème", "Tema", "Tema", "Tema", "Thema", "Motiv", "Motív", "Тема", "Тема", "Tema"),
        "save_folder" to arrayOf("Folder zapisu", "Save folder", "保存文件夹", "Speicherordner", "Dossier d’enregistrement", "Carpeta de guardado", "Cartella di salvataggio", "Pasta de gravação", "Opslagmap", "Složka pro ukládání", "Priečinok na ukladanie", "Папка збереження", "Папка сохранения", "Kayıt klasörü"),
        "folder_change" to arrayOf("Zmień", "Change", "更改", "Ändern", "Modifier", "Cambiar", "Cambia", "Alterar", "Wijzigen", "Změnit", "Zmeniť", "Змінити", "Изменить", "Değiştir"),
        "folder_default" to arrayOf("Domyślny", "Default", "默认", "Standard", "Par défaut", "Predeterminada", "Predefinita", "Predefinida", "Standaard", "Výchozí", "Predvolený", "Типова", "По умолчанию", "Varsayılan"),
        "theme_system" to arrayOf("System", "System", "系统", "System", "Système", "Sistema", "Sistema", "Sistema", "Systeem", "Systém", "Systém", "Система", "Система", "Sistem"),
        "theme_light" to arrayOf("Jasny", "Light", "浅色", "Hell", "Clair", "Claro", "Chiaro", "Claro", "Licht", "Světlý", "Svetlý", "Світла", "Светлая", "Açık"),
        "theme_dark" to arrayOf("Ciemny", "Dark", "深色", "Dunkel", "Sombre", "Oscuro", "Scuro", "Escuro", "Donker", "Tmavý", "Tmavý", "Темна", "Тёмная", "Koyu"),
        "title" to arrayOf("Kamera termowizyjna USB", "USB thermal camera", "USB 热像仪", "USB-Wärmebildkamera", "Caméra thermique USB", "Cámara térmica USB", "Termocamera USB", "Câmara térmica USB", "USB-warmtebeeldcamera", "USB termokamera", "USB termokamera", "USB-тепловізор", "USB-тепловизор", "USB termal kamera"),
        "no_camera" to arrayOf("Brak kamery USB", "No USB camera", "未连接 USB 相机", "Keine USB-Kamera", "Aucune caméra USB", "Sin cámara USB", "Nessuna termocamera USB", "Sem câmara USB", "Geen USB-camera", "Žádná USB kamera", "Žiadna USB kamera", "Немає USB-камери", "Нет USB-камеры", "USB kamera yok"),
        "connect_hint" to arrayOf("Podłącz kompatybilną kamerę przez USB/OTG. Zezwól na dostęp w oknie systemowym.", "Connect a compatible camera via USB/OTG. Allow access in the system dialog.", "通过 USB/OTG 连接兼容热像仪，并在系统对话框中授权。", "Kompatible Kamera per USB/OTG anschließen und Zugriff im Systemdialog erlauben.", "Branchez une caméra compatible via USB/OTG et autorisez l'accès dans la boîte système.", "Conecta una cámara compatible por USB/OTG y autoriza el acceso en el diálogo del sistema.", "Collega una termocamera compatibile tramite USB/OTG e consenti l'accesso nella finestra di sistema.", "Ligue uma câmara compatível por USB/OTG e autorize o acesso na janela do sistema.", "Sluit een geschikte camera aan via USB/OTG en sta toegang toe in het systeemvenster.", "Připojte kompatibilní kameru přes USB/OTG a povolte přístup v systémovém dialogu.", "Pripojte kompatibilnú kameru cez USB/OTG a povoľte prístup v systémovom dialógu.", "Підключіть сумісну камеру через USB/OTG і дозвольте доступ у системному вікні.", "Подключите совместимую камеру через USB/OTG и разрешите доступ в системном окне.", "Uyumlu kamerayı USB/OTG ile bağlayıp sistem iletişim kutusunda erişime izin verin."),
        "retry" to arrayOf("Połącz / ponów", "Connect / retry", "连接 / 重试", "Verbinden / erneut", "Connecter / réessayer", "Conectar / reintentar", "Connetti / riprova", "Ligar / tentar novamente", "Verbinden / opnieuw", "Připojit / zkusit znovu", "Pripojiť / skúsiť znova", "Підключити / повторити", "Подключить / повторить", "Bağlan / yeniden dene"),
        "waiting" to arrayOf("Czekam na ważną klatkę…", "Waiting for a valid frame…", "等待有效帧…", "Warte auf gültiges Bild…", "En attente d'une image valide…", "Esperando una imagen válida…", "In attesa di un fotogramma valido…", "A aguardar imagem válida…", "Wachten op geldig beeld…", "Čekám na platný snímek…", "Čakám na platnú snímku…", "Очікування дійсного кадру…", "Ожидание действительного кадра…", "Geçerli kare bekleniyor…"),
        "searching" to arrayOf("Szukam kamery…", "Searching for camera…", "正在搜索相机…", "Kamera wird gesucht…", "Recherche de caméra…", "Buscando cámara…", "Ricerca termocamera…", "A procurar câmara…", "Camera zoeken…", "Hledání kamery…", "Hľadanie kamery…", "Пошук камери…", "Поиск камеры…", "Kamera aranıyor…"),
        "permission" to arrayOf("Zezwól na dostęp do USB w oknie systemowym.", "Allow USB access in the system dialog.", "请在系统对话框中允许 USB 访问。", "USB-Zugriff im Systemdialog erlauben.", "Autorisez l'accès USB dans la boîte système.", "Autoriza el acceso USB en el diálogo del sistema.", "Consenti l'accesso USB nella finestra di sistema.", "Autorize o acesso USB na janela do sistema.", "Sta USB-toegang toe in het systeemvenster.", "Povolte přístup USB v systémovém dialogu.", "Povoľte prístup USB v systémovom dialógu.", "Дозвольте доступ USB у системному вікні.", "Разрешите доступ USB в системном окне.", "Sistem iletişim kutusunda USB erişimine izin verin."),
        "denied" to arrayOf("Brak zgody. Ponów połączenie lub sprawdź ustawienia systemu.", "Permission denied. Retry or check system settings.", "权限被拒绝。重试或检查系统设置。", "Zugriff verweigert. Erneut versuchen oder Systemeinstellungen prüfen.", "Accès refusé. Réessayez ou vérifiez les paramètres système.", "Permiso denegado. Reintenta o revisa los ajustes del sistema.", "Permesso negato. Riprova o verifica le impostazioni di sistema.", "Permissão negada. Tente novamente ou verifique as definições do sistema.", "Toegang geweigerd. Probeer opnieuw of controleer de systeeminstellingen.", "Přístup odepřen. Zkuste znovu nebo ověřte nastavení systému.", "Prístup zamietnutý. Skúste znova alebo overte nastavenia systému.", "Доступ відхилено. Повторіть або перевірте налаштування системи.", "Доступ отклонён. Повторите или проверьте настройки системы.", "İzin reddedildi. Tekrar deneyin veya sistem ayarlarını kontrol edin."),
        "invalid_frame" to arrayOf("Nieprawidłowa klatka – pomiar niedostępny", "Invalid frame – measurement unavailable", "无效帧 – 测量不可用", "Ungültiges Bild – keine Messung", "Image invalide – mesure indisponible", "Imagen inválida – medición no disponible", "Fotogramma non valido – misura non disponibile", "Imagem inválida – medição indisponível", "Ongeldig beeld – meting niet beschikbaar", "Neplatný snímek – měření nedostupné", "Neplatná snímka – meranie nedostupné", "Недійсний кадр – вимірювання недоступне", "Недействительный кадр – измерение недоступно", "Geçersiz kare – ölçüm yok"),
        "min" to arrayOf("min", "min", "最低", "min", "min", "mín", "min", "mín", "min", "min", "min", "мін", "мин", "min"),
        "max" to arrayOf("max", "max", "最高", "max", "max", "máx", "max", "máx", "max", "max", "max", "макс", "макс", "maks"),
        "avg" to arrayOf("śr", "avg", "平均", "Ø", "moy", "prom", "media", "média", "gem", "prům", "priem", "сер", "сред", "ort"),
        "center" to arrayOf("środek", "center", "中心", "Mitte", "centre", "centro", "centro", "centro", "midden", "střed", "stred", "центр", "центр", "merkez"),
        "core" to arrayOf("rdzeń", "core", "机芯", "Kern", "cœur", "núcleo", "nucleo", "núcleo", "kern", "jádro", "jadro", "ядро", "ядро", "çekirdek"),
        "page" to arrayOf("Strona programu / aktualizacje", "App page / updates", "应用页面 / 更新", "Programmseite / Updates", "Page / mises à jour", "Página / actualizaciones", "Pagina / aggiornamenti", "Página / atualizações", "App-pagina / updates", "Stránka / aktualizace", "Stránka / aktualizácie", "Сторінка / оновлення", "Страница / обновления", "Uygulama / güncellemeler"),
        "open" to arrayOf("Zobacz", "Open", "打开", "Ansehen", "Voir", "Ver", "Apri", "Ver", "Openen", "Otevřít", "Otvoriť", "Відкрити", "Открыть", "Aç"),
        "about" to arrayOf("O programie", "About", "关于", "Über", "À propos", "Acerca de", "Informazioni", "Sobre", "Over", "O programu", "O programe", "Про програму", "О программе", "Hakkında"),
        "m_skin" to arrayOf("Skóra", "Skin", "皮肤", "Haut", "Peau", "Piel", "Pelle", "Pele", "Huid", "Kůže", "Koža", "Шкіра", "Кожа", "Cilt"),
        "m_paint" to arrayOf("Matowa farba, papier", "Matte paint, paper", "哑光漆、纸", "Matte Farbe, Papier", "Peinture mate, papier", "Pintura mate, papel", "Vernice opaca, carta", "Tinta mate, papel", "Matte verf, papier", "Matná barva, papír", "Matná farba, papier", "Матова фарба, папір", "Матовая краска, бумага", "Mat boya, kâğıt"),
        "m_plastic" to arrayOf("Plastik, guma", "Plastic, rubber", "塑料、橡胶", "Kunststoff, Gummi", "Plastique, caoutchouc", "Plástico, goma", "Plastica, gomma", "Plástico, borracha", "Plastic, rubber", "Plast, pryž", "Plast, guma", "Пластик, гума", "Пластик, резина", "Plastik, kauçuk"),
        "m_concrete" to arrayOf("Beton, cegła, tynk", "Concrete, brick, plaster", "混凝土、砖、灰泥", "Beton, Ziegel, Putz", "Béton, brique, plâtre", "Hormigón, ladrillo, yeso", "Calcestruzzo, mattone, intonaco", "Betão, tijolo, reboco", "Beton, baksteen, pleister", "Beton, cihla, omítka", "Betón, tehla, omietka", "Бетон, цегла, штукатурка", "Бетон, кирпич, штукатурка", "Beton, tuğla, sıva"),
        "m_wood" to arrayOf("Drewno", "Wood", "木材", "Holz", "Bois", "Madera", "Legno", "Madeira", "Hout", "Dřevo", "Drevo", "Дерево", "Дерево", "Ahşap"),
        "m_water" to arrayOf("Woda, lód", "Water, ice", "水、冰", "Wasser, Eis", "Eau, glace", "Agua, hielo", "Acqua, ghiaccio", "Água, gelo", "Water, ijs", "Voda, led", "Voda, ľad", "Вода, лід", "Вода, лёд", "Su, buz"),
        "m_metal_ox" to arrayOf("Metal utleniony / malowany", "Oxidized / painted metal", "氧化或涂漆金属", "Oxidiertes / lackiertes Metall", "Métal oxydé / peint", "Metal oxidado / pintado", "Metallo ossidato / verniciato", "Metal oxidado / pintado", "Geoxideerd / geverfd metaal", "Oxidovaný / lakovaný kov", "Oxidovaný / lakovaný kov", "Окиснений / фарбований метал", "Окисленный / окрашенный металл", "Oksitli / boyalı metal"),
        "m_metal_matte" to arrayOf("Metal matowy", "Matte metal", "哑光金属", "Mattes Metall", "Métal mat", "Metal mate", "Metallo opaco", "Metal mate", "Mat metaal", "Matný kov", "Matný kov", "Матовий метал", "Матовый металл", "Mat metal"),
        "m_metal_shiny" to arrayOf("Metal błyszczący (pomiar niepewny)", "Shiny metal (unreliable)", "光亮金属（测量不可靠）", "Glänzendes Metall (unsicher)", "Métal brillant (mesure incertaine)", "Metal brillante (medición incierta)", "Metallo lucido (misura incerta)", "Metal brilhante (medição incerta)", "Glanzend metaal (onbetrouwbaar)", "Lesklý kov (nejisté měření)", "Lesklý kov (neisté meranie)", "Блискучий метал (неточне вимірювання)", "Блестящий металл (неточное измерение)", "Parlak metal (güvenilmez)"),
        "area_hint" to arrayOf("Przeciągnij palcem po obrazie, aby zaznaczyć obszar", "Drag over the image to select an area", "在图像上拖动以选择区域", "Über das Bild ziehen, um einen Bereich auszuwählen", "Glissez sur l'image pour sélectionner une zone", "Arrastra sobre la imagen para seleccionar un área", "Trascina sull'immagine per selezionare un'area", "Arraste sobre a imagem para selecionar uma área", "Sleep over het beeld om een gebied te kiezen", "Tažením po obraze vyberte oblast", "Potiahnutím po obraze vyberte oblasť", "Перетягніть по зображенню, щоб вибрати область", "Проведите по изображению, чтобы выбрать область", "Alan seçmek için görüntü üzerinde sürükleyin"),
        "camera" to arrayOf("Kamera", "Camera", "相机", "Kamera", "Caméra", "Cámara", "Termocamera", "Câmara", "Camera", "Kamera", "Kamera", "Камера", "Камера", "Kamera"),
        "emis_title" to arrayOf("Emisyjność (teraz %.2f)", "Emissivity (now %.2f)", "发射率（当前 %.2f）", "Emissionsgrad (jetzt %.2f)", "Émissivité (actuelle %.2f)", "Emisividad (actual %.2f)", "Emissività (attuale %.2f)", "Emissividade (atual %.2f)", "Emissiviteit (nu %.2f)", "Emisivita (nyní %.2f)", "Emisivita (teraz %.2f)", "Випромінювальна здатність (зараз %.2f)", "Излучательная способность (сейчас %.2f)", "Emisivite (şimdi %.2f)"),
        "emis_toast" to arrayOf("Emisyjność %.2f", "Emissivity %.2f", "发射率 %.2f", "Emissionsgrad %.2f", "Émissivité %.2f", "Emisividad %.2f", "Emissività %.2f", "Emissividade %.2f", "Emissiviteit %.2f", "Emisivita %.2f", "Emisivita %.2f", "Випромінювальна здатність %.2f", "Излучательная способность %.2f", "Emisivite %.2f"),
        "err_claim" to arrayOf("Nie można przejąć interfejsu USB", "Cannot claim the USB interface", "无法占用 USB 接口", "USB-Schnittstelle kann nicht belegt werden", "Impossible de réserver l'interface USB", "No se puede reclamar la interfaz USB", "Impossibile acquisire l'interfaccia USB", "Não foi possível reservar a interface USB", "Kan USB-interface niet claimen", "Nelze převzít rozhraní USB", "Nemožno prevziať rozhranie USB", "Не вдалося захопити інтерфейс USB", "Не удалось захватить интерфейс USB", "USB arayüzü alınamıyor"),
        "err_no_stream" to arrayOf("Brak strumienia obrazu (iso/bulk)", "No video stream (iso/bulk)", "没有视频流（iso/bulk）", "Kein Videostream (iso/bulk)", "Aucun flux vidéo (iso/bulk)", "Sin flujo de vídeo (iso/bulk)", "Nessun flusso video (iso/bulk)", "Sem fluxo de vídeo (iso/bulk)", "Geen videostream (iso/bulk)", "Chybí obrazový proud (iso/bulk)", "Chýba obrazový prúd (iso/bulk)", "Немає відеопотоку (iso/bulk)", "Нет видеопотока (iso/bulk)", "Video akışı yok (iso/bulk)"),
        "err_not_uvc" to arrayOf("To nie jest kamera UVC", "This is not a UVC camera", "这不是 UVC 相机", "Keine UVC-Kamera", "Ce n'est pas une caméra UVC", "No es una cámara UVC", "Non è una termocamera UVC", "Não é uma câmara UVC", "Dit is geen UVC-camera", "Nejde o kameru UVC", "Nejde o kameru UVC", "Це не UVC-камера", "Это не UVC-камера", "Bu bir UVC kamera değil"),
        "err_open" to arrayOf("Nie można otworzyć urządzenia USB", "Cannot open the USB device", "无法打开 USB 设备", "USB-Gerät kann nicht geöffnet werden", "Impossible d'ouvrir le périphérique USB", "No se puede abrir el dispositivo USB", "Impossibile aprire il dispositivo USB", "Não foi possível abrir o dispositivo USB", "Kan USB-apparaat niet openen", "Nelze otevřít USB zařízení", "Nemožno otvoriť zariadenie USB", "Не вдалося відкрити USB-пристрій", "Не удалось открыть USB-устройство", "USB aygıtı açılamıyor"),
        "err_unsupported" to arrayOf("Kamera nieobsługiwana (brak formatu Xtherm: obraz + 4 linie danych)", "Camera unsupported (no Xtherm format: image + 4 data lines)", "不支持此相机（没有 Xtherm 格式：图像 + 4 行数据）", "Kamera nicht unterstützt (kein Xtherm-Format: Bild + 4 Datenzeilen)", "Caméra non prise en charge (format Xtherm absent : image + 4 lignes de données)", "Cámara no compatible (sin formato Xtherm: imagen + 4 líneas de datos)", "Termocamera non supportata (formato Xtherm assente: immagine + 4 righe di dati)", "Câmara não suportada (sem formato Xtherm: imagem + 4 linhas de dados)", "Camera niet ondersteund (geen Xtherm-formaat: beeld + 4 gegevensregels)", "Kamera není podporována (chybí formát Xtherm: obraz + 4 datové řádky)", "Kamera nie je podporovaná (chýba formát Xtherm: obraz + 4 riadky údajov)", "Камера не підтримується (немає формату Xtherm: зображення + 4 рядки даних)", "Камера не поддерживается (нет формата Xtherm: изображение + 4 строки данных)", "Kamera desteklenmiyor (Xtherm biçimi yok: görüntü + 4 veri satırı)"),
        "exp_short" to arrayOf(" (eksp.)", " (exp.)", "（实验）", " (exp.)", " (exp.)", " (exp.)", " (sper.)", " (exp.)", " (exp.)", " (exp.)", " (exp.)", " (експ.)", " (эксп.)", " (den.)"),
        "experimental" to arrayOf("%s: obsługa eksperymentalna – sprawdź temperatury i zgłoś wynik na GitHubie", "%s: experimental support – check temperatures and report the result on GitHub", "%s：实验性支持 – 请核对温度并在 GitHub 上反馈结果", "%s: experimentelle Unterstützung – Temperaturen prüfen und Ergebnis auf GitHub melden", "%s : prise en charge expérimentale – vérifiez les températures et signalez le résultat sur GitHub", "%s: soporte experimental – comprueba temperaturas e informa del resultado en GitHub", "%s: supporto sperimentale – verifica le temperature e segnala il risultato su GitHub", "%s: suporte experimental – verifique as temperaturas e comunique o resultado no GitHub", "%s: experimentele ondersteuning – controleer temperaturen en meld het resultaat op GitHub", "%s: experimentální podpora – ověřte teploty a nahlaste výsledek na GitHubu", "%s: experimentálna podpora – overte teploty a nahláste výsledok na GitHube", "%s: експериментальна підтримка – перевірте температури та повідомте результат на GitHub", "%s: экспериментальная поддержка – проверьте температуры и сообщите результат на GitHub", "%s: deneysel destek – sıcaklıkları doğrulayın ve sonucu GitHub'da bildirin"),
        "no_cam_perm" to arrayOf("Bez uprawnienia Aparat Android nie da dostępu do kamery USB (UVC)", "Android requires Camera permission to access a USB camera (UVC)", "Android 需要相机权限才能访问 USB 相机（UVC）", "Android benötigt die Kameraberechtigung für den USB-Kamerazugriff (UVC)", "Android exige l'autorisation Caméra pour accéder à la caméra USB (UVC)", "Android requiere permiso de cámara para acceder a la cámara USB (UVC)", "Android richiede il permesso Fotocamera per accedere alla termocamera USB (UVC)", "O Android exige permissão da câmara para aceder à câmara USB (UVC)", "Android vereist cameratoestemming voor toegang tot de USB-camera (UVC)", "Android vyžaduje oprávnění Fotoaparát pro přístup ke kameře USB (UVC)", "Android vyžaduje povolenie Fotoaparát na prístup ku kamere USB (UVC)", "Android потребує дозволу Камера для доступу до USB-камери (UVC)", "Android требует разрешение Камера для доступа к USB-камере (UVC)", "Android USB kameraya (UVC) erişmek için Kamera izni ister"),
        "no_image" to arrayOf("Brak obrazu z kamery", "No image from camera", "没有相机图像", "Kein Kamerabild", "Aucune image de la caméra", "Sin imagen de la cámara", "Nessuna immagine dalla termocamera", "Sem imagem da câmara", "Geen camerabeeld", "Žádný obraz z kamery", "Žiadny obraz z kamery", "Немає зображення з камери", "Нет изображения с камеры", "Kamera görüntüsü yok"),
        "range_high_toast" to arrayOf("Zakres wysoki (-20…450°C)", "High range (-20…450°C)", "高温档（-20…450°C）", "Hoher Bereich (-20…450°C)", "Plage haute (-20…450°C)", "Rango alto (-20…450°C)", "Intervallo alto (-20…450°C)", "Faixa alta (-20…450°C)", "Hoog bereik (-20…450°C)", "Vysoký rozsah (-20…450°C)", "Vysoký rozsah (-20…450°C)", "Високий діапазон (-20…450°C)", "Высокий диапазон (-20…450°C)", "Yüksek aralık (-20…450°C)"),
        "range_normal_toast" to arrayOf("Zakres normalny (-20…120°C)", "Normal range (-20…120°C)", "常温档（-20…120°C）", "Normalbereich (-20…120°C)", "Plage normale (-20…120°C)", "Rango normal (-20…120°C)", "Intervallo normale (-20…120°C)", "Faixa normal (-20…120°C)", "Normaal bereik (-20…120°C)", "Normální rozsah (-20…120°C)", "Normálny rozsah (-20…120°C)", "Звичайний діапазон (-20…120°C)", "Обычный диапазон (-20…120°C)", "Normal aralık (-20…120°C)"),
        "rec_empty" to arrayOf("Nagranie puste", "Recording is empty", "录像为空", "Aufnahme ist leer", "Enregistrement vide", "Grabación vacía", "Registrazione vuota", "Gravação vazia", "Opname is leeg", "Záznam je prázdný", "Záznam je prázdny", "Запис порожній", "Запись пуста", "Kayıt boş"),
        "rec_fail" to arrayOf("Nie udało się rozpocząć nagrywania", "Could not start recording", "无法开始录像", "Aufnahme konnte nicht gestartet werden", "Impossible de démarrer l'enregistrement", "No se pudo iniciar la grabación", "Impossibile avviare la registrazione", "Não foi possível iniciar a gravação", "Opname starten mislukt", "Nelze spustit nahrávání", "Nepodarilo sa spustiť nahrávanie", "Не вдалося почати запис", "Не удалось начать запись", "Kayıt başlatılamadı"),
        "recording" to arrayOf("Nagrywanie…", "Recording…", "正在录像…", "Aufnahme läuft…", "Enregistrement…", "Grabando…", "Registrazione…", "A gravar…", "Opnemen…", "Probíhá nahrávání…", "Prebieha nahrávanie…", "Запис…", "Запись…", "Kaydediliyor…"),
        "rotate_toast" to arrayOf("Obrót %d°", "Rotation %d°", "旋转 %d°", "Drehung %d°", "Rotation %d°", "Giro %d°", "Rotazione %d°", "Rotação %d°", "Rotatie %d°", "Otočení %d°", "Otočenie %d°", "Поворот %d°", "Поворот %d°", "Döndürme %d°"),
        "saved" to arrayOf("Zapisano %s", "Saved %s", "已保存 %s", "Gespeichert: %s", "Enregistré : %s", "Guardado: %s", "Salvato: %s", "Guardado: %s", "Opgeslagen: %s", "Uloženo: %s", "Uložené: %s", "Збережено: %s", "Сохранено: %s", "Kaydedildi: %s"),
        "shutter_toast" to arrayOf("Migawka (kalibracja)", "Shutter (calibration)", "快门校准", "Verschluss (Kalibrierung)", "Obturateur (étalonnage)", "Obturador (calibración)", "Otturatore (calibrazione)", "Obturador (calibração)", "Sluiter (kalibratie)", "Závěrka (kalibrace)", "Uzávierka (kalibrácia)", "Затвор (калібрування)", "Затвор (калибровка)", "Deklanşör (kalibrasyon)"),
        "snap_saved" to arrayOf("Zapisano %s (max %.1f°C)", "Saved %s (max %.1f°C)", "已保存 %s（最高 %.1f°C）", "Gespeichert: %s (max. %.1f°C)", "Enregistré : %s (max. %.1f°C)", "Guardado: %s (máx. %.1f°C)", "Salvato: %s (max %.1f°C)", "Guardado: %s (máx. %.1f°C)", "Opgeslagen: %s (max. %.1f°C)", "Uloženo: %s (max. %.1f°C)", "Uložené: %s (max. %.1f°C)", "Збережено: %s (макс. %.1f°C)", "Сохранено: %s (макс. %.1f°C)", "Kaydedildi: %s (maks. %.1f°C)"),
        "stream_fail" to arrayOf("Błąd uruchomienia obrazu – patrz dziennik", "Could not start video – see log", "无法启动图像 – 请查看日志", "Videostart fehlgeschlagen – siehe Protokoll", "Impossible de démarrer la vidéo – voir le journal", "No se pudo iniciar vídeo – consulta el registro", "Impossibile avviare il video – vedi registro", "Não foi possível iniciar o vídeo – consulte o registo", "Video starten mislukt – zie logboek", "Nelze spustit obraz – viz protokol", "Nepodarilo sa spustiť obraz – pozri denník", "Не вдалося запустити відео – див. журнал", "Не удалось запустить видео – см. журнал", "Video başlatılamadı – günlüğe bakın"),
        "hint" to arrayOf("Mysz: temperatura w punkcie. Obszar: przeciągnij myszą.", "Mouse: temperature at point. Area: drag mouse.", "鼠标：该点温度。区域：拖动鼠标。", "Maus: Temperatur am Punkt. Bereich: Maus ziehen.", "Souris : température au point. Zone : glisser la souris.", "Ratón: temperatura puntual. Área: arrastra el ratón.", "Mouse: temperatura nel punto. Area: trascina.", "Rato: temperatura no ponto. Área: arraste o rato.", "Muis: temperatuur op het punt. Gebied: sleep.", "Myš: teplota v bodě. Oblast: táhněte myší.", "Myš: teplota v bode. Oblasť: potiahnite myšou.", "Миша: температура в точці. Область: перетягніть мишу.", "Мышь: температура в точке. Область: перетащите мышь.", "Fare: noktadaki sıcaklık. Alan: fareyi sürükleyin."),
        "material" to arrayOf("Materiał (teraz %.2f)", "Material (now %.2f)", "材料（当前 %.2f）", "Material (jetzt %.2f)", "Matériau (actuel %.2f)", "Material (actual %.2f)", "Materiale (attuale %.2f)", "Material (atual %.2f)", "Materiaal (nu %.2f)", "Materiál (nyní %.2f)", "Materiál (teraz %.2f)", "Матеріал (зараз %.2f)", "Материал (сейчас %.2f)", "Malzeme (şimdi %.2f)"),
    )

    private val S: Map<String, Array<String>> = mapOf(
        // przyciski
        "shutter" to arrayOf("Migawka", "Shutter", "快门"),
        "rotate" to arrayOf("Obrót", "Rotate", "旋转"),
        "palette" to arrayOf("Paleta", "Palette", "调色板"),
        "emissivity" to arrayOf("Emisyjność", "Emissivity", "发射率"),
        "area" to arrayOf("Obszar", "Area", "区域"),
        "record" to arrayOf("● Nagraj", "● Record", "● 录像"),
        "stop" to arrayOf("■ Stop", "■ Stop", "■ 停止"),
        "snapshot" to arrayOf("Zrzut", "Snapshot", "截图"),
        "range" to arrayOf("Zakres", "Range", "量程"),
        "log" to arrayOf("Log", "Log", "日志"),
        "cancel" to arrayOf("Anuluj", "Cancel", "取消"),
        // komunikaty
        "shutter_toast" to arrayOf("Migawka (kalibracja)", "Shutter (calibration)", "快门校准"),
        "rotate_toast" to arrayOf("Obrót %d°", "Rotation %d°", "旋转 %d°"),
        "area_hint" to arrayOf("Przeciągnij palcem po obrazie, aby zaznaczyć obszar",
            "Drag your finger over the image to select an area", "在图像上拖动手指以选择区域"),
        "emis_title" to arrayOf("Emisyjność (teraz %.2f)", "Emissivity (now %.2f)", "发射率（当前 %.2f）"),
        "emis_toast" to arrayOf("Emisyjność %.2f", "Emissivity %.2f", "发射率 %.2f"),
        "range_high_toast" to arrayOf("Zakres wysoki (-20…450°C)", "High range (-20…450°C)", "高温档（-20…450°C）"),
        "range_normal_toast" to arrayOf("Zakres normalny (-20…120°C)", "Normal range (-20…120°C)", "常温档（-20…120°C）"),
        "range_high" to arrayOf("zakres WYSOKI", "HIGH range", "高温档"),
        "range_normal" to arrayOf("zakres normalny", "normal range", "常温档"),
        "no_image" to arrayOf("Brak obrazu z kamery", "No image from the camera", "没有相机图像"),
        "recording" to arrayOf("Nagrywanie…", "Recording…", "正在录像…"),
        "rec_fail" to arrayOf("Nie udało się rozpocząć nagrywania", "Could not start recording", "无法开始录像"),
        "rec_empty" to arrayOf("Nagranie puste", "Recording is empty", "录像为空"),
        "saved" to arrayOf("Zapisano %s", "Saved %s", "已保存 %s"),
        "snap_saved" to arrayOf("Zapisano %s (max %.1f°C)", "Saved %s (max %.1f°C)", "已保存 %s（最高 %.1f°C）"),
        "no_camera" to arrayOf("Brak kamery – podłącz kamerę termowizyjną do USB",
            "No camera – connect a thermal camera to USB", "未检测到相机 – 请将热像仪连接到 USB"),
        "no_cam_perm" to arrayOf("Bez uprawnienia „Aparat” Android nie da dostępu do kamery USB (UVC)",
            "Without the Camera permission Android does not allow access to the USB camera (UVC)",
            "没有“相机”权限，Android 不允许访问 USB 相机（UVC）"),
        "invalid_frame" to arrayOf("Nieprawidłowy pomiar – brak wiarygodnej klatki", "Invalid measurement – no valid frame", "测量无效 – 无有效帧"),
        "stream_fail" to arrayOf("Błąd uruchomienia obrazu – patrz Log", "Could not start the video – see Log", "无法启动图像 – 请查看日志"),
        "experimental" to arrayOf("%s: obsługa eksperymentalna – sprawdź temperatury i zgłoś wynik na GitHubie",
            "%s: experimental support – check the temperatures and report the result on GitHub",
            "%s：实验性支持 – 请核对温度并在 GitHub 上反馈结果"),
        "exp_short" to arrayOf(" (eksp.)", " (exp.)", "（实验）"),
        "camera" to arrayOf("Kamera", "Camera", "相机"),
        // pasek stanu / etykiety
        "min" to arrayOf("min", "min", "最低"),
        "max" to arrayOf("max", "max", "最高"),
        "avg" to arrayOf("śr", "avg", "平均"),
        "center" to arrayOf("środek", "center", "中心"),
        "core" to arrayOf("rdzeń", "core", "机芯"),
        // błędy kamery
        "err_open" to arrayOf("nie można otworzyć urządzenia USB", "cannot open the USB device", "无法打开 USB 设备"),
        "err_not_uvc" to arrayOf("to nie jest kamera UVC", "this is not a UVC camera", "这不是 UVC 相机"),
        "err_no_stream" to arrayOf("brak strumienia obrazu (iso/bulk)", "no video stream endpoint (iso/bulk)", "没有视频流端点（iso/bulk）"),
        "err_unsupported" to arrayOf("ta kamera nie jest obsługiwana (brak formatu Xtherm: obraz + 4 linie danych)",
            "this camera is not supported (no Xtherm format: image + 4 data lines)",
            "不支持此相机（没有 Xtherm 格式：图像 + 4 行数据）"),
        "err_claim" to arrayOf("nie można przejąć interfejsu USB", "cannot claim the USB interface", "无法占用 USB 接口"),
        // materiały (emisyjność)
        "m_skin" to arrayOf("Skóra", "Skin", "皮肤"),
        "m_paint" to arrayOf("Matowa farba, papier", "Matte paint, paper", "哑光漆、纸"),
        "m_plastic" to arrayOf("Plastik, guma", "Plastic, rubber", "塑料、橡胶"),
        "m_concrete" to arrayOf("Beton, cegła, tynk", "Concrete, brick, plaster", "混凝土、砖、灰泥"),
        "m_wood" to arrayOf("Drewno", "Wood", "木材"),
        "m_water" to arrayOf("Woda, lód", "Water, ice", "水、冰"),
        "m_metal_ox" to arrayOf("Metal utleniony / malowany", "Oxidized / painted metal", "氧化或涂漆金属"),
        "m_metal_matte" to arrayOf("Metal matowy", "Matte metal", "哑光金属"),
        "m_metal_shiny" to arrayOf("Metal błyszczący (pomiar niepewny)", "Shiny metal (unreliable)", "光亮金属（测量不可靠）"),
    )
}
