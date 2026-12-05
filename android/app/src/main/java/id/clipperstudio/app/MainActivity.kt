package id.clipperstudio.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private val main = Handler(Looper.getMainLooper())
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var loaded = false
    private var pendingShare: String? = null
    private val base = "http://127.0.0.1:${EngineService.PORT}/"

    private val pickFile = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        fileCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        fileCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.setBackgroundColor(Color.parseColor("#0B0F17"))
        setContentView(web)
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                val u = req.url
                if (u.host == "127.0.0.1" || u.host == "localhost") return false
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, u)) }
                return true
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (url.startsWith(base)) pendingShare?.let { injectShare(it) }
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                val type = params.acceptTypes.firstOrNull { it.isNotBlank() }?.let { mimeFor(it) } ?: "*/*"
                pickFile.launch(type)
                return true
            }
        }
        web.setDownloadListener { url, _, disposition, mime, _ -> download(url, disposition, mime) }
        web.addJavascriptInterface(Bridge(), "ClipperAndroid")
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) web.goBack() else moveTaskToBack(true)
            }
        })

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        handleShare(intent)
        showLoading("Menyiapkan mesin Clipper Studio…<br><small>Pertama kali buka bisa 10-30 detik.</small>")
        ContextCompat.startForegroundService(this, Intent(this, EngineService::class.java))
        waitForEngine(0)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
        if (loaded) pendingShare?.let { injectShare(it) }
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        pendingShare = Regex("https?://\\S+").find(text)?.value
    }

    private fun injectShare(url: String) {
        pendingShare = null
        val js = "(function(){var t=document.getElementById('url');if(!t)return;" +
            "document.querySelector('.nav[data-view=\"create\"]')?.click();" +
            "t.value=${org.json.JSONObject.quote(url)};t.dispatchEvent(new Event('input',{bubbles:true}));})()"
        main.postDelayed({ web.evaluateJavascript(js, null) }, 1200)
    }

    private fun showLoading(msg: String) {
        val html = """<html><head><meta name="viewport" content="width=device-width,initial-scale=1"></head>
            <body style="background:#0B0F17;color:#e6e9ef;font-family:sans-serif;display:flex;align-items:center;
            justify-content:center;height:90vh;text-align:center;padding:24px"><div>
            <div style="font-size:28px;font-weight:700">clipper<span style="color:#F5B301">studio</span></div>
            <p style="color:#9aa3b2;line-height:1.5">$msg</p></div></body></html>"""
        web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
    }

    private fun waitForEngine(tries: Int) {
        Thread {
            val ok = runCatching {
                val c = URL(base + "web-info").openConnection() as HttpURLConnection
                c.connectTimeout = 800; c.readTimeout = 2000
                (c.responseCode == 200).also { c.disconnect() }
            }.getOrDefault(false)
            main.post {
                when {
                    ok -> { loaded = true; web.loadUrl(base) }
                    EngineService.bootError?.isNotBlank() == true ->
                        showLoading("Mesin gagal start:<br><pre style='white-space:pre-wrap;text-align:left;font-size:11px'>" +
                            android.text.Html.escapeHtml(EngineService.bootError) + "</pre>")
                    tries > 240 -> showLoading("Mesin belum merespons. Tutup app lalu buka lagi.")
                    else -> main.postDelayed({ waitForEngine(tries + 1) }, 500)
                }
            }
        }.start()
    }

    /** Dipanggil dari ui/app.js (window.ClipperAndroid). Hanya halaman 127.0.0.1 yang dimuat di WebView ini. */
    inner class Bridge {
        @JavascriptInterface
        fun download(url: String, filename: String) {
            if (!url.startsWith(base)) return
            main.post { this@MainActivity.download(url, if (filename.isNotBlank()) "attachment; filename=\"$filename\"" else null, "video/mp4") }
        }

        @JavascriptInterface
        fun openExternal(url: String) {
            val u = Uri.parse(url)
            if (u.scheme == "https" || u.scheme == "http") main.post { runCatching { startActivity(Intent(Intent.ACTION_VIEW, u)) } }
        }
    }

    private fun mimeFor(accept: String): String = when {
        accept.contains("mp4") || accept.contains("video") -> "video/*"
        accept.contains("png") || accept.contains("image") -> "image/*"
        accept.contains("txt") || accept.contains("text") -> "text/*"
        else -> "*/*"
    }

    /** Simpan MP4 hasil ke Galeri (Movies/ClipperStudio). */
    private fun download(url: String, disposition: String?, mime: String?) {
        val name = Regex("filename\\*?=(?:UTF-8'')?\"?([^\";]+)").find(disposition ?: "")?.groupValues?.get(1)
            ?.let { URLDecoder.decode(it, "UTF-8") }
            ?: Uri.parse(url).lastPathSegment?.takeIf { it.contains('.') }
            ?: "clipperstudio-${System.currentTimeMillis()}.mp4"
        val type = mime?.takeIf { it.isNotBlank() && it != "application/octet-stream" } ?: "video/mp4"
        Toast.makeText(this, "Menyimpan ke Galeri…", Toast.LENGTH_SHORT).show()
        Thread {
            val result = runCatching {
                if (Build.VERSION.SDK_INT >= 29) {
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, name)
                        put(MediaStore.Video.Media.MIME_TYPE, type)
                        put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/ClipperStudio")
                    }
                    val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("MediaStore menolak file")
                    val c = URL(url).openConnection() as HttpURLConnection
                    c.inputStream.use { input -> contentResolver.openOutputStream(uri)!!.use { input.copyTo(it) } }
                    c.disconnect()
                } else {
                    val req = DownloadManager.Request(Uri.parse(url))
                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "ClipperStudio/$name")
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                }
            }
            main.post {
                val msg = result.fold({ "Tersimpan di Galeri: Movies/ClipperStudio/$name" }, { "Gagal menyimpan: ${it.message}" })
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        }.start()
    }
}
