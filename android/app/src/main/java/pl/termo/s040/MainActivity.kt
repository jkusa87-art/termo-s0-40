package pl.termo.s040

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.ImageView
import android.widget.ScrollView
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.annotation.TargetApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {
    /** Pilot telewizora i klawiatura: strzałki chodzą po przyciskach. */
    override fun dispatchKeyEvent(e: android.view.KeyEvent) = PakerPilot.key(this, e) || super.dispatchKeyEvent(e)

    companion object {
        private const val TAG = "Termo"
        private val EMISSIVITY = listOf(
            "m_skin" to 0.98f, "m_paint" to 0.95f, "m_plastic" to 0.93f, "m_concrete" to 0.92f,
            "m_wood" to 0.90f, "m_water" to 0.96f, "m_metal_ox" to 0.80f, "m_metal_matte" to 0.50f,
            "m_metal_shiny" to 0.20f,
        )
    }

    // USB permission callbacks cannot collide with the legacy installed application.
    private val actionPerm get() = "$packageName.USB_PERMISSION"
    private lateinit var usb: UsbManager
    private lateinit var prefs: SharedPreferences
    private lateinit var view: ThermalView
    private lateinit var status: TextView
    private lateinit var logView: TextView
    private lateinit var btnArea: Button
    private lateinit var btnRec: Button
    private val buttons = mutableListOf<Pair<Button, String>>()   // przycisk -> klucz tłumaczenia
    private lateinit var root: LinearLayout
    private lateinit var side: LinearLayout
    private lateinit var main: LinearLayout
    private lateinit var picture: FrameLayout
    private lateinit var header: LinearLayout
    private lateinit var settingsButton: Button
    private lateinit var empty: LinearLayout
    private lateinit var emptyText: TextView
    private lateinit var retry: Button
    private lateinit var banner: PakerAds
    private lateinit var exitFullscreen: Button
    internal var fullscreen = false
        private set
    private var normalCutoutMode = 0
    private var backCallback: Any? = null      // OnBackInvokedCallback (Android 13+), tylko w pelnym ekranie
    private var stateKey = "no_camera"
    private var theme = "system"
    private var active = false
    private var cameraPermissionPending = false
    private var ready = false
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun dark() = theme == "dark" || (theme == "system" && (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)
    private fun ink() = Color.parseColor(if (dark()) "#f3f6fb" else "#101828")
    private fun surface() = Color.parseColor(if (dark()) "#1f283a" else "#ffffff")
    private fun panel() = Color.parseColor(if (dark()) "#141b2a" else "#f6f7fa")
    private fun circle(color: Int, radius: Int = 18) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dialog() = AlertDialog.Builder(this, if (dark()) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)
    private fun page() { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://pakersoft.com/?app=termo-s0-40#narzedzia"))) } catch (_: Exception) {} }

    private val logLines = ArrayDeque<String>()

    private var camera: UvcCamera? = null
    @Volatile private var worker: Thread? = null
    @Volatile private var running = false
    private var highRange = false
    private var permissionPending = false
    @Volatile private var emissivity = 0.98f
    @Volatile private var emissivitySent = false
    private lateinit var recorder: Recorder

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, i: Intent) {
            val dev = i.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
            when (i.action) {
                actionPerm -> {
                    permissionPending = false
                    val ok = i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    log("uprawnienie USB: $ok")
                    if (ok && dev != null) {
                        if (active) start(dev) else setState("waiting")
                    } else setState("denied")
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> if (dev != null && dev.deviceName == camera?.device?.deviceName) { log("kamera odlaczona"); stop() }
            }
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        usb = getSystemService(USB_SERVICE) as UsbManager
        prefs = getSharedPreferences("termo", MODE_PRIVATE)
        emissivity = prefs.getFloat("emissivity", 0.98f)
        I18n.init(prefs)
        theme = prefs.getString("theme", "system") ?: "system"
        recorder = Recorder(this, ::log)
        buildUi()
        view.palette = prefs.getInt("palette", 0).coerceIn(0, Palettes.tables.size - 1)
        turnPicture()
        applyTexts()
        val f = IntentFilter(actionPerm).apply { addAction(UsbManager.ACTION_USB_DEVICE_DETACHED) }
        registerReceiver(receiver, f, RECEIVER_NOT_EXPORTED)
        log("Termo S0-40 ${packageManager.getPackageInfo(packageName, 0).versionName}")
        PakerWersja.check(this, "termo-s0-40", I18n.lang.code)
    }

    override fun onResume() { super.onResume(); active = true; if (camera == null && !cameraPermissionPending && stateKey != "denied") findAndOpen(false) }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); if (camera == null && active) findAndOpen(false) }
    override fun onPause() { active = false; stopRecording(); stop(); super.onPause() }
    override fun onDestroy() { unregisterReceiver(receiver); super.onDestroy() }
    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        I18n.init(prefs)
        arrange()
        applyTexts()
        applyTheme()
    }

    // ---------------- UI ----------------
    private fun buildUi() {
        view = ThermalView(this).apply { tag = "thermalView" }
        view.onFrameDrawn = { if (recorder.active && view.current() != null) recordFrame() }
        status = TextView(this).apply { tag = "cameraStatus"; textSize = 12f; setPadding(dp(12), dp(3), dp(12), dp(3)) }
        logView = TextView(this).apply {
            setTextColor(Color.rgb(180, 255, 180)); textSize = 11f; setPadding(dp(12), dp(6), dp(12), dp(6))
            setBackgroundColor(Color.argb(230, 0, 0, 0)); visibility = View.GONE
        }
        fun btn(key: String, on: () -> Unit) = Button(this).apply {
            tag = key; isAllCaps = false; setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            minimumHeight = dp(42); minHeight = dp(42); minWidth = 0; minimumWidth = 0
            setPadding(dp(7), dp(5), dp(7), dp(5))
            setOnClickListener { on() }; buttons += this to key
        }
        btnArea = btn("area") { toggleArea() }
        btnRec = btn("record") { toggleRecording() }
        val all = listOf(
            btn("shutter") { if (view.current() != null && camera?.command(UvcCamera.CMD_SHUTTER) == true) { setState("waiting"); toast(I18n.t("shutter_toast")) } },
            btn("rotate") { rotate() },
            btn("palette") { nextPalette() },
            btn("emissivity") { chooseEmissivity() },
            btnArea, btnRec,
            btn("snapshot") { saveSnapshot() },
            btn("share") { shareMeasurement() },
            btn("range") { toggleRange() },
            btn("fullscreen") { enterFullscreen(true) },
            btn("log") { logView.visibility = if (logView.visibility == View.VISIBLE) View.GONE else View.VISIBLE; applyTexts() },
        )
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            for (pair in all.chunked(2)) addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL; isBaselineAligned = false   // rowne przyciski przy dwoch liniach tekstu
                for (b in pair) addView(b, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
                if (pair.size == 1) addView(View(this@MainActivity), LinearLayout.LayoutParams(0, 1, 1f))
            })
        }
        side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(5), dp(5), dp(5), dp(5))
            addView(ScrollView(this@MainActivity).apply { isFillViewport = true; isScrollbarFadingEnabled = false; addView(controls) }, LinearLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        retry = Button(this).apply { tag = "retry"; isAllCaps = false; setOnClickListener { if (camera != null && !ready) stop(); findAndOpen(true) } }
        emptyText = TextView(this).apply { textSize = 14f; gravity = Gravity.CENTER; setPadding(dp(14), 0, dp(14), 0) }
        empty = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; tag = "emptyState"
            val logo = ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.termo_logo)
                try {
                    val motion = ImageDecoder.decodeDrawable(ImageDecoder.createSource(resources, R.drawable.termo_motion))
                    setImageDrawable(motion)
                    if (motion is AnimatedImageDrawable) { motion.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE; motion.start() }
                } catch (_: Exception) {}
            }
            addView(logo, LinearLayout.LayoutParams(dp(54), dp(54)))
            addView(emptyText, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(retry, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        }
        exitFullscreen = Button(this).apply {
            tag = "exitFullscreen"; text = "✕"; isAllCaps = false; setTextSize(18f); setTextColor(Color.WHITE)
            minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0; setPadding(0, 0, 0, 0); stateListAnimator = null
            background = circle(Color.argb(150, 0, 0, 0), 22); visibility = View.GONE
            setOnClickListener { enterFullscreen(false) }
        }
        picture = FrameLayout(this).apply {
            addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(empty, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(logView, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP))
            addView(exitFullscreen, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.LEFT))
        }
        main = LinearLayout(this).apply { addView(picture); addView(side) }
        arrange()
        fun headerButton(action: () -> Unit) = Button(this).apply {
            minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0
            setPadding(0,0,0,0); isAllCaps = false; setTextSize(17f)
            setOnClickListener { action() }
        }
        settingsButton = headerButton { settings() }.apply { tag = "settings" }
        header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(2), dp(12), dp(2)); minimumHeight = dp(if (resources.configuration.screenHeightDp < 480) 44 else 52)
            addView(ImageView(this@MainActivity).apply { setImageResource(R.drawable.termo_logo) }, LinearLayout.LayoutParams(dp(32), dp(32)))
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, dp(8), 0)
                addView(TextView(this@MainActivity).apply { text = PakerIcons.named(I18n.APP_NAME); textSize = 16f; typeface = android.graphics.Typeface.DEFAULT_BOLD; maxLines = 1; tag = "appTitle" })
                addView(TextView(this@MainActivity).apply { textSize = 12f; alpha = 0.7f; maxLines = 1; tag = "appTagline" })
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            for (b in listOf(settingsButton)) addView(b, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginStart = dp(6) })
        }
        banner = PakerAds(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(main, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(status, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(banner.bar, LinearLayout.LayoutParams(MATCH_PARENT, banner.height))
            clipToPadding = false
        }
        applyTexts(); applyTheme()
        root.setOnApplyWindowInsetsListener { v, ins ->
            val b = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            if (fullscreen) v.setPadding(0, 0, 0, 0) else v.setPadding(b.left, b.top, b.right, b.bottom)
            if (fullscreen) banner.edge(0, 0) else banner.edge(b.left, b.right)
            val cut = ins.getInsets(WindowInsets.Type.displayCutout())
            view.insetRight = cut.right
            (exitFullscreen.layoutParams as FrameLayout.LayoutParams).let {
                it.leftMargin = cut.left + dp(16); it.topMargin = cut.top + dp(12); exitFullscreen.layoutParams = it
            }
            ins
        }
        setContentView(root)
        PakerPilot.attach(window)
    }
    /** Telefon poziomo: przyciski po prawej. Pionowo: obraz u gory, przyciski pod nim. */
    private fun arrange() {
        val tall = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        main.orientation = if (tall) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        picture.layoutParams = if (tall) LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f) else LinearLayout.LayoutParams(0, MATCH_PARENT, 1f)
        side.layoutParams = if (tall) LinearLayout.LayoutParams(MATCH_PARENT, minOf(dp(306), dp(resources.configuration.screenHeightDp) * 45 / 100)) else LinearLayout.LayoutParams(dp(250), MATCH_PARENT)
        if (this::header.isInitialized) { val v = if (tall) 5 else 3; header.setPadding(dp(12), dp(v), dp(12), dp(v)); root.requestApplyInsets() }
        turnPicture()
    }

    private fun userRotation() = ((prefs.getInt("rotation", 0) % 4) + 4) % 4

    /** Kamera jest wpieta w telefon i obraca sie razem z nim, wiec obraz trzeba odwrocic o tyle samo. Ustawienie „Obrot” dotyczy telefonu trzymanego poziomo. */
    @Suppress("DEPRECATION")
    private fun turnPicture() { view.rotation90 = userRotation() + pictureTurn(windowManager.defaultDisplay.rotation) }

    /** Sam obraz na calym ekranie. Wyjscie: przycisk ✕ albo systemowe Wstecz. */
    internal fun enterFullscreen(on: Boolean) {
        if (fullscreen == on) return
        fullscreen = on
        view.fill = on
        val other = if (on) View.GONE else View.VISIBLE
        header.visibility = other; side.visibility = other; status.visibility = other
        exitFullscreen.visibility = if (on) View.VISIBLE else View.GONE
        banner.suspended = on
        val a = window.attributes
        if (on) normalCutoutMode = a.layoutInDisplayCutoutMode
        a.layoutInDisplayCutoutMode = if (on) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else normalCutoutMode
        window.attributes = a
        window.insetsController?.let {
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (on) it.hide(WindowInsets.Type.systemBars()) else it.show(WindowInsets.Type.systemBars())
        }
        if (Build.VERSION.SDK_INT >= 33) catchBack(on)
        root.requestApplyInsets()
    }

    @TargetApi(33)
    private fun catchBack(on: Boolean) {
        (backCallback as? OnBackInvokedCallback)?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
        backCallback = null
        if (on) backCallback = OnBackInvokedCallback { enterFullscreen(false) }
            .also { onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, it) }
    }

    @Deprecated("Android 12-15; nowsze wersje uzywaja catchBack()")
    @Suppress("DEPRECATION")
    override fun onBackPressed() { if (fullscreen) enterFullscreen(false) else super.onBackPressed() }

    /** Folder zapisu: domyslnie Pobrane/Paker/Termo. */
    private fun folder() {
        dialog().setTitle(I18n.t("save_folder")).setMessage(PakerFolder.label(this))
            .setPositiveButton(I18n.t("folder_change")) { _, _ -> PakerFolder.Js(this).pick() }
            .setNeutralButton(I18n.t("folder_default")) { _, _ -> PakerFolder.choose(this, null) }
            .setNegativeButton(I18n.t("cancel"), null).show()
    }

    private fun settings() {
        val modes = listOf("system", "light", "dark"); val saved = prefs.getString("lang", null)
        PakerSettings(this, dark(), I18n.lang.code).show(I18n.t("settings"), I18n.t("cancel"), modes.map { I18n.t("theme_" + it) }, modes.indexOf(theme), I18n.t("language"), I18n.t("language_system"),
            I18n.Lang.entries.map { it.code to it.label }, saved,
            listOf<Pair<String, () -> Unit>>(PakerSettings.guide(this, "termo-s0-40", I18n.lang.code, dark()), (I18n.t("save_folder") + ": " + PakerFolder.label(this)) to { folder() }, I18n.t("page") to { page() }, I18n.t("about") to {
                dialog().setTitle(I18n.APP_NAME).setMessage("v" + packageManager.getPackageInfo(packageName, 0).versionName + "\nPaker · pakersoft.com · GPL-3.0\nhttps://github.com/jkusa87-art/termo-s0-40").setPositiveButton("OK", null).show(); Unit }),
            onTheme = { theme = modes[it]; prefs.edit().putString("theme", theme).apply(); applyTheme(); applyTexts() },
            onLanguage = { code -> I18n.set(I18n.Lang.entries.firstOrNull { it.code == code }, prefs); applyTexts(); applyTheme() })
    }

    private fun setState(key: String) {
        stateKey = key
        ready = false
        view.clearFrame(I18n.t(key))
        if (recorder.active) stopRecording()
        applyTexts()
    }

    private fun applyTheme() {
        // zegar i bateria w pasku systemu: ciemne na jasnym tle, jasne na ciemnym
        val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        root.post { window.insetsController?.setSystemBarsAppearance(if (dark()) 0 else light, light) }
        root.setBackgroundColor(panel()); header.setBackgroundColor(panel()); side.setBackgroundColor(panel()); empty.setBackgroundColor(panel())
        emptyText.setTextColor(ink()); status.setTextColor(ink())
        (header.findViewWithTag<TextView>("appTitle")).setTextColor(ink()); (header.findViewWithTag<TextView>("appTagline")).setTextColor(ink())
        for (b in listOf(retry)) { b.background = circle(surface()); b.setTextColor(ink()) }
        applyControls()
        banner.render(panel(), ink(), I18n.lang.code)
    }

    private fun applyControls() {
        for ((b, key) in buttons) {
            val enabled = ControlPolicy.enabled(key, ready && view.current() != null, recorder.active)
            b.isEnabled = enabled
            val selected = (key == "area" && view.areaMode) || (key == "record" && recorder.active) || (key == "range" && highRange) || (key == "log" && logView.visibility == View.VISIBLE)
            b.background = circle(if (selected) Color.parseColor("#f97316") else surface(), 9)
            b.setTextColor(if (selected) Color.BLACK else ink()); b.alpha = if (enabled) 1f else 0.45f
        }
    }

    private fun applyTexts() {
        header.findViewWithTag<TextView>("appTagline").text = I18n.t("tagline")
        for ((b, key) in buttons) b.text = I18n.t(key)
        btnArea.text = I18n.t("area") + if (view.areaMode) " ✓" else ""
        btnRec.text = I18n.t(if (recorder.active) "stop" else "record")
        for ((b, key) in buttons) {
            if (key == "range" && highRange) b.text = I18n.t("range_high")
            if (key == "rotate") b.text = I18n.t(key) + " " + userRotation() * 90 + "°"
            if (key == "palette") b.text = I18n.t(key) + "\n" + Palettes.names[view.palette]
            if (key == "emissivity") b.text = I18n.t(key) + " " + "%.2f".format(emissivity)
        }
        val size = dp(36)
        fun icon(b: Button, bmp: android.graphics.Bitmap) { b.text = ""; b.background = android.graphics.drawable.BitmapDrawable(resources, bmp); b.stateListAnimator = null }
        icon(settingsButton, PakerIcons.gear(size, ink())); settingsButton.contentDescription = I18n.t("settings")
        retry.text = I18n.t("retry")
        exitFullscreen.contentDescription = I18n.t("fullscreen_exit")
        empty.visibility = if (ready) View.GONE else View.VISIBLE
        retry.visibility = if (stateKey == "waiting" || stateKey == "permission") View.GONE else View.VISIBLE
        if (!ready) {
            emptyText.text = I18n.t(stateKey) + if (stateKey == "no_camera" || stateKey == "denied") "\n" + I18n.t("connect_hint") else ""
            status.text = I18n.t(stateKey)
        }
        applyControls()
        banner.render(panel(), ink(), I18n.lang.code)
    }

    private fun rotate() {
        prefs.edit().putInt("rotation", (userRotation() + 1) % 4).apply()
        turnPicture()
        toast(I18n.f("rotate_toast", userRotation() * 90)); applyTexts()
    }

    private fun nextPalette() {
        view.palette = (view.palette + 1) % Palettes.tables.size
        prefs.edit().putInt("palette", view.palette).apply()
        toast(Palettes.names[view.palette]); applyTexts()
    }

    private fun toggleArea() {
        view.areaMode = !view.areaMode
        btnArea.text = I18n.t("area") + if (view.areaMode) " ✓" else ""
        if (view.areaMode) toast(I18n.t("area_hint")); applyTexts()
    }

    private fun chooseEmissivity() {
        val labels = EMISSIVITY.map { "%s %.2f".format(I18n.t(it.first), it.second) }.toTypedArray()
        val cur = EMISSIVITY.indexOfFirst { abs(it.second - emissivity) < 0.005f }
        dialog()
            .setTitle(I18n.f("emis_title", emissivity))
            .setSingleChoiceItems(labels, cur) { d, which ->
                emissivity = EMISSIVITY[which].second
                prefs.edit().putFloat("emissivity", emissivity).apply()
                emissivitySent = false        // watek kamery wysle ja przy nastepnej klatce
                toast(I18n.f("emis_toast", emissivity)); applyTexts()
                d.dismiss()
            }
            .setNegativeButton(I18n.t("cancel"), null)
            .show()
    }

    // ---------------- kamera ----------------
    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        if (code != 1) return
        cameraPermissionPending = false
        val ok = res.isNotEmpty() && res[0] == PackageManager.PERMISSION_GRANTED
        log("uprawnienie CAMERA: $ok")
        if (ok && active) findAndOpen(false) else if (!ok) setState("denied")
    }

    private fun findAndOpen(request: Boolean = false) {
        if (camera != null || permissionPending || cameraPermissionPending) return
        val dev = usb.deviceList.values.filter { CameraModels.candidateScore(it) > 0 }
            .maxByOrNull { CameraModels.candidateScore(it) }
        if (dev == null) { setState("no_camera"); return }
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            if (!request) { setState("denied"); return }
            cameraPermissionPending = true
            setState("permission")
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 1)
            return
        }
        log("znaleziono: ${dev.productName} [%04x:%04x] ${dev.deviceName}".format(dev.vendorId, dev.productId))
        if (usb.hasPermission(dev)) start(dev)
        else if (!permissionPending) {
            permissionPending = true
            setState("permission")
            val pi = PendingIntent.getBroadcast(this, 0, Intent(actionPerm).setPackage(packageName), PendingIntent.FLAG_MUTABLE)
            usb.requestPermission(dev, pi)
        }
    }

    private fun start(dev: UsbDevice) {
        if (camera != null) return
        val cam = UvcCamera(usb, dev, ::log)
        val err = cam.open()
        if (err != null) { log("${dev.productName}: $err"); cam.close(); setState(err); return }
        if (!cam.startStreaming()) { cam.close(); setState("stream_fail"); return }
        if (!cam.verified) toast(I18n.f("experimental", cam.displayName))
        camera = cam
        setState("waiting")
        running = true
        emissivitySent = false
        worker = Thread({ loop(cam) }, "thermal").also { it.start() }
    }

    private fun loop(cam: UvcCamera) {
        val buf = ByteBuffer.allocateDirect(cam.frameBytes).order(ByteOrder.LITTLE_ENDIAN)
        val u16 = ShortArray(cam.frameBytes / 2)
        var seq = 0; var frames = 0; var t0 = System.nanoTime(); var fps = 0f
        var configured = false; var noFrame = 0; var invalid = 0
        fun invalidateMeasurement() {
            val message = I18n.t("invalid_frame")
            view.clearFrame(message)
            runOnUiThread { if (camera === cam && view.current() == null) setState("invalid_frame") }
        }
        while (running) {
            val s = UvcIso.nativeReadFrame(buf, seq, 1000)
            if (s < 0) {
                noFrame++
                if (noFrame == 1) invalidateMeasurement()
                log("brak klatek (${UvcIso.nativeStats()})")
                if (noFrame >= 5) { log("zatrzymano: brak danych"); break }
                continue
            }
            noFrame = 0; seq = s
            if (!configured) {
                // jak ht301_hacklib: tryb raw 16-bit, potem migawka
                log("pierwsza klatka (${UvcIso.nativeStats()})")
                cam.command(UvcCamera.CMD_RAW16)
                Thread.sleep(300)
                cam.command(UvcCamera.CMD_SHUTTER)
                configured = true
                runOnUiThread { logView.visibility = TextView.GONE }   // przycisk "Log" go pokaze
                continue
            }
            buf.rewind(); buf.asShortBuffer().get(u16)
            val f = try { ThermalMath.decode(u16, cam.width, cam.heightTotal - CameraModel.ROWS_META) }
                    catch (e: Exception) { if (invalid++ == 0) { log("decode: $e"); invalidateMeasurement() }; continue }
            invalid = 0
            if (!emissivitySent) {
                emissivitySent = true
                if (abs(f.emissivity - emissivity) > 0.004f) {
                    log("emisyjnosc w kamerze %.3f -> ustawiam %.2f".format(f.emissivity, emissivity))
                    cam.setEmissivity(emissivity)
                }
            }
            view.setFrame(f)
            runOnUiThread { if (!ready && camera === cam && view.current() != null) { ready = true; applyTexts() } }
            frames++
            val now = System.nanoTime()
            if (now - t0 > 1_000_000_000L) { fps = frames * 1e9f / (now - t0); frames = 0; t0 = now }
            if (frames % 5 == 0) {
                val label = cam.displayName + if (cam.verified) "" else I18n.t("exp_short")
                val txt = "%s   %s %.1f  %s %.1f  %s %.1f  %s %.1f °C   ε %.2f  %s  %s %.1f  %.0f fps%s".format(
                    label, I18n.t("min"), f.tMin, I18n.t("max"), f.tMax, I18n.t("avg"), f.mean(),
                    I18n.t("center"), f.tCenter, f.emissivity,
                    I18n.t(if (f.correctionM != 1.0) "range_high" else "range_normal"), I18n.t("core"), f.tCore, fps,
                    if (recorder.active) "   ● REC" else "")
                view.statusText = txt
                runOnUiThread { status.text = txt }
            }
        }
        runOnUiThread { if (camera === cam && running) { stop(); setState("invalid_frame") } }
    }

    private fun stop() {
        stopRecording()
        running = false
        worker?.join(1500); worker = null
        camera?.close(); camera = null
        setState("no_camera")
    }

    private fun toggleRange() {
        val cam = camera ?: return
        if (view.current() == null) return
        val next = !highRange
        if (!cam.command(if (next) UvcCamera.CMD_RANGE_HIGH else UvcCamera.CMD_RANGE_NORMAL)) {
            toast(I18n.t("invalid_frame")); return
        }
        highRange = next
        ThermalMath.setHighRange(highRange)
        setState("waiting")
        toast(I18n.t(if (highRange) "range_high_toast" else "range_normal_toast"))
    }

    // ---------------- nagrywanie ----------------
    private fun toggleRecording() {
        if (recorder.active) { stopRecording(); return }
        if (view.current() == null) { toast(I18n.t("no_image")); return }
        if (recorder.start(stamp())) { requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED; applyTexts(); toast(I18n.t("recording")) }
        else toast(I18n.t("rec_fail"))
    }

    private fun stopRecording() {
        if (!recorder.active) return
        val ok = recorder.stop()
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR
        applyTexts()
        toast(if (ok) I18n.f("saved", PakerFolder.label(this) + "/${recorder.name}.mp4") else I18n.t("rec_empty"))
    }

    private fun recordFrame() {
        val k = Recorder.H.toFloat() / view.captureHeight
        recorder.frame { c ->
            c.drawColor(Color.BLACK)
            view.drawContent(c, Recorder.W, Recorder.H, k, showStatus = true)
        }
    }

    // ---------------- zrzut ----------------
    private fun stamp() = "termo_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private fun saveSnapshot() {
        val f = view.current() ?: run { toast(I18n.t("no_image")); return }
        val name = stamp()
        val w = 1600; val h = 900
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).apply { drawColor(Color.BLACK); view.drawContent(this, w, h, h.toFloat() / view.captureHeight, showStatus = true) }
        PakerFolder.save(this, "$name.png", "image/png") { out.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: return
        saveRaw(name, f)
        toast(I18n.f("snap_saved", PakerFolder.label(this) + "/$name.png", f.tMax))
    }

    /** Surowa klatka (uint16 LE, 256x196) + temperatury z Kotlina (float32 LE, 256x192) do porownania z Pythonem. */
    private fun saveRaw(name: String, f: ThermalFrame) {
        val dir = getExternalFilesDir("zrzuty") ?: return
        val raw = ByteBuffer.allocate(f.source.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        raw.asShortBuffer().put(f.source)
        java.io.File(dir, "$name.raw").writeBytes(raw.array())
        val t = ByteBuffer.allocate(f.raw.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        val fb = t.asFloatBuffer(); for (v in f.raw) fb.put(f.lut[v])
        java.io.File(dir, "${name}_C.f32").writeBytes(t.array())
        java.io.File(dir, "$name.txt").writeText(describe(f))
        log("zapisano surowa klatke: ${dir.absolutePath}/$name.raw")
    }

    private fun describe(f: ThermalFrame) =
            "kamera=%s szer=%d wys=%d min=%.3f max=%.3f srodek=%.3f srednia=%.3f rdzen=%.2f fpa=%.3f migawka=%.2f emis=%.3f dist=%d air=%.2f refl=%.2f zakresM=%.3f zakresB=%.3f obrot=%d\n".format(
                Locale.US, camera?.displayName ?: "?", f.width, f.height + CameraModel.ROWS_META, f.tMin, f.tMax, f.tCenter, f.mean(), f.tCore, f.tFpa, f.tShutter, f.emissivity, f.distance,
                f.tAir, f.tRefl, f.correctionM, f.correctionB, view.rotation90 * 90)

    // ---------------- udostepnianie ----------------
    /** Zapisuje pomiar w folderze zapisu (Download/Paker/Termo), gdzie widzi go przegladarka i inne programy. */
    internal fun exportMeasurement(f: ThermalFrame, name: String): Uri? {
        val data = try { MeasurementFile.pack(f.source, describe(f)) } catch (e: Exception) { log("udostepnianie: $e"); return null }
        return PakerFolder.save(this, "$name.termo", "application/octet-stream") { it.write(data) }
    }

    private fun shareMeasurement() {
        val f = view.current() ?: run { toast(I18n.t("no_image")); return }
        val name = stamp()
        val uri = exportMeasurement(f, name) ?: run { toast(I18n.t("share_fail")); return }
        dialog().setTitle(I18n.t("share")).setMessage(I18n.f("share_saved", PakerFolder.label(this) + "/$name.termo"))
            .setPositiveButton(I18n.t("share_web")) { _, _ -> openLink(Intent(Intent.ACTION_VIEW, Uri.parse("https://pakersoft.com/termo/"))) }
            .setNegativeButton(I18n.t("share_send")) { _, _ ->
                val send = Intent(Intent.ACTION_SEND).setType("application/octet-stream").putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                send.clipData = ClipData.newRawUri(name, uri)
                openLink(Intent.createChooser(send, I18n.t("share")))
            }
            .setNeutralButton(I18n.t("cancel"), null).show()
    }

    private fun openLink(i: Intent) { try { startActivity(i) } catch (e: Exception) { log("$e") } }

    private fun toast(s: String) = runOnUiThread { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }

    private fun log(s: String) {
        Log.i(TAG, s)
        runOnUiThread {
            logLines.addLast(s); while (logLines.size > 12) logLines.removeFirst()
            logView.text = logLines.joinToString("\n")
        }
    }
}

/** Dodatkowe cwiartki obrotu obrazu wzgledem polozenia poziomego (Surface.ROTATION_90). */
internal fun pictureTurn(display: Int) = (5 - display) % 4
