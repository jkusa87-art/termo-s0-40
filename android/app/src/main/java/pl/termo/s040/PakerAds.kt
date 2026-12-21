// Adapted from the common Paker Kotlin banner in WiFi-Scanner-by-Paker (GPL-3.0, © 2026 PakerSoft (pakersoft.com)).
// Catalog-only requests, no tracking, no camera or measurement data.
package pl.termo.s040

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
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
        const val SITE = "https://jkusa87-art.github.io/"
        const val ME = "termo-s0-40"
    }
    private var item: JSONObject? = null
    private var picture: Bitmap? = null
    private var dark = false
    private var language = "en"
    private val dp = context.resources.displayMetrics.density
    val bar = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = (48 * dp).toInt()
        setPadding((12 * dp).toInt(), 0, (12 * dp).toInt(), 0)
    }
    private val prefs = context.getSharedPreferences("paker-ads", Context.MODE_PRIVATE)
    private val turn = prefs.getInt("turn", 0).also { prefs.edit().putInt("turn", it + 1).apply() }
    init {
        val bundled = context.assets.open("banners.json").bufferedReader().use { it.readText() }
        val fallback = select(bundled)
        item = fallback
        render(dark, language)
        thread(isDaemon = true) {
            val result = runCatching { select(download(SITE + "banners.json", 250_000).toString(Charsets.UTF_8)) }.getOrNull() ?: fallback
            val bitmap = result?.let { b -> runCatching {
                val path = b.optString("icon")
                val url = URL(URL(SITE), path)
                require(url.path.endsWith(".png", true))
                val bytes = download(url.toString(), 200_000)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull() }
            Handler(Looper.getMainLooper()).post { item = result; picture = bitmap; render(dark, language) }
        }
    }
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
        val u = URL(url); u.protocol == "https" && u.host == "jkusa87-art.github.io" && u.userInfo == null && (u.port == -1 || u.port == 443)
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
    fun render(dark: Boolean, lang: String) {
        this.dark = dark; this.language = lang
        bar.removeAllViews()
        val b = item ?: run { bar.visibility = View.GONE; return }
        bar.visibility = View.VISIBLE
        bar.setBackgroundColor(Color.parseColor(if (dark) "#1c1f26" else "#ffffff"))
        val ink = Color.parseColor(if (dark) "#ffffff" else "#1d1d1f")
        fun local(key: String) = b.optJSONObject(key)?.let { it.optString(lang).ifEmpty { it.optString("en") } } ?: ""
        fun label(text: String) = TextView(context).apply { this.text = text; setTextColor(ink); textSize = 12f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        picture?.let { bar.addView(ImageView(context).apply { setImageBitmap(it) }, LinearLayout.LayoutParams((32 * dp).toInt(), (32 * dp).toInt()).apply { marginEnd = (8 * dp).toInt() }) }
        bar.addView(label(local("titles")).apply { typeface = Typeface.DEFAULT_BOLD })
        bar.addView(label(local("text")).apply { setPadding((8 * dp).toInt(), 0, (8 * dp).toInt(), 0) }, LinearLayout.LayoutParams(0, -2, 1f))
        val url = b.optString("url").replace("#biurowe", "#biuro")
        bar.addView(label(I18n.t("open") + " ↗").apply { typeface = Typeface.DEFAULT_BOLD })
        bar.contentDescription = local("titles") + " – " + local("text")
        bar.setOnClickListener { if (safe(url)) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
    }
}
