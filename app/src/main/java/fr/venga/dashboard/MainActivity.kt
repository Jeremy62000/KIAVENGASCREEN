package fr.venga.dashboard

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var bridge: Bridge
    private val ui = Handler(Looper.getMainLooper())
    private var lastCheck = 0L

    companion object {
        /** Interface publiée sur GitHub : l'appli la télécharge toute seule quand il y a internet. */
        const val UPDATE_URL = "https://raw.githubusercontent.com/Jeremy62000/KIAVENGASCREEN/main/app/src/main/assets/index.html"
        const val PAGE = "file:///android_asset/index.html"
    }

    fun cacheFile() = File(filesDir, "index.html")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        web = WebView(this)
        bridge = Bridge(this, web)
        web.apply {
            setBackgroundColor(Color.parseColor("#09090a"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.blockNetworkLoads = true // la page elle-même reste 100 % hors ligne
            addJavascriptInterface(bridge, "VengaNative")
            webViewClient = object : WebViewClient() {
                // Même adresse qu'avant (donc mêmes données enregistrées), mais contenu
                // pris dans la version téléchargée si elle existe.
                override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                    val f = cacheFile()
                    if (r.url.toString().startsWith(PAGE) && f.exists() && f.length() > 20000)
                        return WebResourceResponse("text/html", "utf-8", FileInputStream(f))
                    return null
                }
            }
        }
        setContentView(web)
        hideBars()
        loadUi()
    }

    /** Charge l'interface ; si la version téléchargée ne démarre pas en 10 s, on revient à celle d'origine. */
    fun loadUi() {
        bridge.isReady = false
        web.loadUrl(PAGE)
        ui.postDelayed({
            if (!bridge.isReady && cacheFile().exists()) { cacheFile().delete(); web.loadUrl(PAGE) }
        }, 10000)
    }

    @Volatile var updStatus = "pas encore vérifié"

    /** Télécharge la dernière interface depuis GitHub (au plus toutes les 30 min, sauf si forcé). */
    fun checkUpdate(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastCheck < 30 * 60 * 1000L) return
        updStatus = "vérification en cours…"
        Thread {
            try {
                val c = URL(UPDATE_URL + "?t=" + now).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 20000; c.useCaches = false
                val code = c.responseCode
                if (code == 200) {
                    val txt = c.inputStream.bufferedReader(Charsets.UTF_8).readText()
                    if (txt.length > 20000 && txt.contains("</html>") && txt.contains("VengaNative")) {
                        val f = cacheFile()
                        val old = if (f.exists()) f.readText() else assets.open("index.html").bufferedReader(Charsets.UTF_8).readText()
                        lastCheck = now // on ne mémorise que les vérifications réussies
                        if (txt != old) {
                            val tmp = File(filesDir, "index.tmp"); tmp.writeText(txt)
                            if (!tmp.renameTo(f)) { f.writeText(txt); tmp.delete() }
                            updStatus = "mise à jour téléchargée"
                            ui.post { web.evaluateJavascript("window.__updated&&window.__updated()", null) }
                        } else updStatus = "déjà à jour"
                    } else updStatus = "fichier reçu invalide"
                } else updStatus = "erreur serveur " + code
                c.disconnect()
            } catch (e: Exception) {
                updStatus = "pas de connexion : " + (e.javaClass.simpleName) + " " + (e.message ?: "")
            }
        }.start()
    }

    override fun onResume() { super.onResume(); checkUpdate() }
    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        web.evaluateJavascript("window.__gpsStart&&window.__gpsStart()", null)
    }
    override fun onDestroy() { bridge.stopGps(); super.onDestroy() }
    private fun hideBars() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }
    override fun onWindowFocusChanged(f: Boolean) { super.onWindowFocusChanged(f); if (f) hideBars() }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Retour : ferme d'abord la page ou la fenêtre ouverte dans l'appli
        web.evaluateJavascript("window.__back&&window.__back()") { r -> if (r != "true") moveTaskToBack(true) }
    }
}
