// Adapted from the common Paker Kotlin banner in WiFi-Scanner-by-Paker (GPL-3.0, © 2026 PakerSoft (pakersoft.com)).
// Catalog-only requests, no tracking, no camera or measurement data.
package pl.termo.s040

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class PakerAds(private val context: Context) {
    companion object {
        /** Obecny adres strony. Stary (github.io) przekierowuje, a pobieranie celowo nie idzie za przekierowaniami. */
        const val SITE = "https://pakersoft.com/"
        private val HOSTS = setOf("pakersoft.com", "jkusa87-art.github.io")
        const val HEIGHT = 48                                   // dp, wspolna wysokosc paska
        private val BRAND = Color.parseColor("#f08a24")
        private val LINE = Color.argb(90, 128, 128, 128)
        const val ME = "termo-s0-40"
    }
    private var item: JSONObject? = null
    private var picture: Bitmap? = null
    private var wide: Bitmap? = null
    private var paper = Color.WHITE
    private var ink = Color.BLACK
    private var language = "en"
    /** true w pelnym ekranie: pasek ukryty takze po pobraniu nowej listy. */
    var suspended = false
        set(v) { field = v; bar.visibility = if (v || item == null) View.GONE else View.VISIBLE }
    /** Telefon trzymany bokiem: cienki pasek. */
    private val slim get() = context.resources.configuration.let { it.screenHeightDp < 480 && it.screenWidthDp >= 560 }
    val height get() = px(if (slim) 32 else HEIGHT)
    /** Tlo paska siega krawedzi ekranu, tresc zostaje w bezpiecznym polu. */
    fun edge(left: Int, right: Int) {
        val lp = bar.layoutParams as? LinearLayout.LayoutParams ?: return
        lp.leftMargin = -left; lp.rightMargin = -right; lp.height = height; bar.layoutParams = lp
        bar.setPadding(px(8) + left, 0, right, 0)
    }
    private val dp = context.resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()
    val bar = LinearLayout(context).apply {
        tag = "banner"
        gravity = Gravity.CENTER
        setPadding(px(8), 0, 0, 0)
    }
    private val prefs = context.getSharedPreferences("paker-ads", Context.MODE_PRIVATE)
    private val turn = prefs.getInt("turn", 0).also { prefs.edit().putInt("turn", it + 1).apply() }
    init {
        val bundled = context.assets.open("banners.json").bufferedReader().use { it.readText() }
        val fallback = select(bundled)
        item = fallback
        picture = fallback?.let { builtIn(it) }
        render(paper, ink, language)
        thread(isDaemon = true) {
            val result = runCatching { select(download(SITE + "banners.json", 250_000).toString(Charsets.UTF_8)) }.getOrNull() ?: fallback
            val icon = result?.let { graphic(it.optString("icon")) ?: builtIn(it) }
            val image = result?.let { graphic(it.optString("image")) }
            Handler(Looper.getMainLooper()).post { item = result; picture = icon; wide = image; render(paper, ink, language) }
        }
    }
    /** Ikona z paczki programu - widoczna takze bez internetu. */
    private fun builtIn(b: JSONObject): Bitmap? = runCatching {
        val id = b.optString("id"); require(id.matches(Regex("[a-z0-9-]+")))
        context.assets.open("banner/$id.png").use { BitmapFactory.decodeStream(it) }
    }.getOrNull()
    private fun graphic(path: String): Bitmap? = runCatching {
        require(path.isNotEmpty())
        val source = URL(URL(SITE), path)
        require(safe(source.toString()) && source.path.endsWith(".png", true))
        val bytes = download(URL(URL(SITE), source.file).toString(), 200_000)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
    private fun select(json: String): JSONObject? {
        val a = JSONObject(json).getJSONArray("banners")
        val list = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { b ->
            b.optString("id").isNotEmpty() && b.optString("id") != ME &&
                b.optJSONArray("platforms")?.let { p -> (0 until p.length()).any { p.optString(it) == "android" } } == true &&
                safe(b.optString("url"))
        }
        return if (list.isEmpty()) null else list[Math.floorMod(turn, list.size)]
    }
    private fun safe(url: String): Boolean = runCatching {
        val u = URL(url); u.protocol == "https" && u.host in HOSTS && u.userInfo == null && (u.port == -1 || u.port == 443)
    }.getOrDefault(false)
    private fun download(url: String, limit: Int): ByteArray {
        require(safe(url))
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false; conn.connectTimeout = 4000; conn.readTimeout = 4000
        try {
            require(conn.responseCode == 200 && conn.contentLength <= limit)
            return conn.inputStream.use { input ->
                val data = java.io.ByteArrayOutputStream(); val chunk = ByteArray(4096)
                while (true) { val n = input.read(chunk); if (n < 0) break; require(data.size() + n <= limit); data.write(chunk, 0, n) }
                data.toByteArray()
            }
        } finally { conn.disconnect() }
    }
    fun render(paper: Int, ink: Int, lang: String) {
        this.paper = paper; this.ink = ink; language = lang
        bar.removeAllViews()
        val b = item
        bar.visibility = if (b == null || suspended) View.GONE else View.VISIBLE
        if (b == null) return
        // tlo jak reszta programu + cienka linia u gory, jak we wspolnym paker-ads.js
        bar.background = LayerDrawable(arrayOf(ColorDrawable(LINE), ColorDrawable(paper))).apply { setLayerInset(1, 0, px(1), 0, 0) }
        fun local(key: String) = b.optJSONObject(key)?.let { it.optString(lang).ifEmpty { it.optString("en") } } ?: ""
        fun label(text: String) = TextView(context).apply {
            this.text = text; setTextColor(ink); setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        val wrap = LinearLayout.LayoutParams.WRAP_CONTENT
        bar.contentDescription = local("titles")
        val url = b.optString("url").replace("#biurowe", "#biuro")
        bar.setOnClickListener { if (safe(url)) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
        wide?.let {   // wlasna grafika na caly pasek
            bar.addView(ImageView(context).apply { setImageBitmap(it); scaleType = ImageView.ScaleType.FIT_CENTER },
                LinearLayout.LayoutParams(0, px(40), 1f))
            bar.addView(feedbackButton(), LinearLayout.LayoutParams(px(48), LinearLayout.LayoutParams.MATCH_PARENT))
            return
        }
        // Ikona, nazwa i „Zobacz na PakerSoft.com” razem na srodku; gdy ciasno: mniejsze litery, bez „by Paker”, na koncu sam adres.
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER }
        val full = local("titles"); val short = full.removeSuffix(" by Paker"); val at = SEE_AT[language] ?: SEE_AT.getValue("en")
        val title = label(full).apply { typeface = Typeface.DEFAULT_BOLD }
        val open = label(at).apply {
            tag = "adOpen"; typeface = Typeface.DEFAULT_BOLD; setPadding(px(10), px(if (slim) 1 else 3), px(10), px(if (slim) 1 else 3))
            background = GradientDrawable().apply { cornerRadius = px(20).toFloat(); setStroke(px(3) / 2, BRAND) }
        }
        val room = context.resources.displayMetrics.widthPixels - px(48 + 16)
        val fits = listOf(Triple(14f, full, true), Triple(13f, full, true), Triple(12f, full, true), Triple(13f, short, true), Triple(12f, short, true),
            Triple(11f, short, true), Triple(10.5f, short, true)).firstOrNull { (size, name, icon) ->
            title.text = name; title.setTextSize(TypedValue.COMPLEX_UNIT_SP, size); open.setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
            title.paint.measureText(name) + open.paint.measureText(at) + px(8 + 20 + 4) + (if (icon) px(40) else 0) <= room
        }
        if (fits == null) open.text = "PakerSoft.com"
        if (fits?.third != false) picture?.let { row.addView(ImageView(context).apply { tag = "adIcon"; setImageBitmap(it) }, LinearLayout.LayoutParams(px(if (slim) 26 else 32), px(if (slim) 26 else 32)).apply { marginEnd = px(8) }) }
        row.addView(title, LinearLayout.LayoutParams(wrap, wrap).apply { marginEnd = px(8) })
        row.addView(open)
        bar.addView(row, LinearLayout.LayoutParams(0, wrap, 1f))
        bar.addView(feedbackButton(), LinearLayout.LayoutParams(px(48), LinearLayout.LayoutParams.MATCH_PARENT))
    }
    /** „Prześlij uwagi”: Centrum zgłoszeń, skąd e-mail idzie na pakersoft@gmail.com. Przekazujemy tylko program, wersję, platformę i język. */
    private fun feedbackButton() = TextView(context).apply {
        val title = FEEDBACK[language] ?: FEEDBACK.getValue("en")
        tag = "adFeedback"; foreground = PakerEnvelope(this, px(18).toFloat()); gravity = Gravity.CENTER; contentDescription = title; tooltipText = title
        setTextColor(ink); setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f); isFocusable = true
        val v = px(if (slim) 2 else 9)
        background = android.graphics.drawable.InsetDrawable(GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(px(1), Color.argb(150, 128, 128, 128)) }, px(9), v, px(9), v)
        setOnClickListener {
            val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
            val url = SITE + "feedback/index.html#app=$ME&version=${Uri.encode(version)}&platform=Android&lang=${if (language == "pl") "pl" else "en"}"
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }
    private val SEE_AT get() = mapOf("pl" to "Zobacz na PakerSoft.com", "en" to "See on PakerSoft.com", "de" to "Auf PakerSoft.com ansehen", "fr" to "Voir sur PakerSoft.com", "es" to "Ver en PakerSoft.com", "it" to "Vedi su PakerSoft.com", "pt" to "Ver em PakerSoft.com", "nl" to "Bekijk op PakerSoft.com", "cs" to "Zobrazit na PakerSoft.com", "sk" to "Zobraziť na PakerSoft.com", "uk" to "Переглянути на PakerSoft.com", "ru" to "Открыть на PakerSoft.com", "tr" to "PakerSoft.com’da gör", "zh" to "在 PakerSoft.com 查看")
    private val FEEDBACK get() = mapOf("pl" to "Prześlij uwagi", "en" to "Send feedback", "de" to "Feedback senden", "fr" to "Envoyer un avis", "es" to "Enviar comentarios", "it" to "Invia feedback", "pt" to "Enviar comentários", "nl" to "Feedback sturen", "cs" to "Poslat připomínky", "sk" to "Poslať pripomienky", "uk" to "Надіслати відгук", "ru" to "Отправить отзыв", "tr" to "Geri bildirim gönder", "zh" to "发送反馈")
}
