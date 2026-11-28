package com.pcdeck.remote

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText

class MainActivity : Activity() {

    private lateinit var web: WebView
    private val prefs by lazy { getSharedPreferences("pcdeck", Context.MODE_PRIVATE) }
    private val bg = Color.parseColor("#0E141B")

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(bg))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        web = WebView(this)
        web.setBackgroundColor(bg)
        web.isHapticFeedbackEnabled = false
        web.setOnLongClickListener { true }
        setContentView(web)

        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url.toString()
                if (u.startsWith("pcdeck://change")) { askAddress(); return true }
                if (u.startsWith("pcdeck://retry")) { load(); return true }
                return false
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) showError()
            }
        }

        // alert / confirm / prompt dari web UI (buang app, tambah path manual)
        web.webChromeClient = object : WebChromeClient() {
            override fun onJsAlert(view: WebView, url: String, message: String, result: JsResult): Boolean {
                AlertDialog.Builder(this@MainActivity).setMessage(message)
                    .setPositiveButton("OK") { _, _ -> result.confirm() }
                    .setOnCancelListener { result.confirm() }.show()
                return true
            }

            override fun onJsConfirm(view: WebView, url: String, message: String, result: JsResult): Boolean {
                AlertDialog.Builder(this@MainActivity).setMessage(message)
                    .setPositiveButton("OK") { _, _ -> result.confirm() }
                    .setNegativeButton("Cancel") { _, _ -> result.cancel() }
                    .setOnCancelListener { result.cancel() }.show()
                return true
            }

            override fun onJsPrompt(
                view: WebView, url: String, message: String, defaultValue: String?, result: JsPromptResult
            ): Boolean {
                val et = EditText(this@MainActivity)
                et.setText(defaultValue ?: "")
                AlertDialog.Builder(this@MainActivity).setMessage(message).setView(et)
                    .setPositiveButton("OK") { _, _ -> result.confirm(et.text.toString()) }
                    .setNegativeButton("Cancel") { _, _ -> result.cancel() }
                    .setOnCancelListener { result.cancel() }.show()
                return true
            }
        }

        if (prefs.getString("addr", null) == null) askAddress() else load()
    }

    private fun load() {
        val a = prefs.getString("addr", null) ?: return askAddress()
        web.loadUrl(a)
    }

    private fun normalize(input: String): String {
        var t = input.trim().trimEnd('/')
        if (!t.startsWith("http://") && !t.startsWith("https://")) t = "http://$t"
        val host = t.substringAfter("://")
        if (!host.contains(":")) t += ":8765"
        return t
    }

    private fun askAddress() {
        val et = EditText(this)
        et.hint = "192.168.1.5:8765"
        et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        et.setText(prefs.getString("addr", "")?.removePrefix("http://") ?: "")
        val hasSaved = prefs.getString("addr", null) != null
        AlertDialog.Builder(this)
            .setTitle("Alamat PC")
            .setMessage("Ikut yang keluar kat PC (contoh 192.168.1.5:8765)")
            .setView(et)
            .setCancelable(hasSaved)
            .setPositiveButton("Connect") { _, _ ->
                val v = et.text.toString()
                if (v.isNotBlank()) {
                    prefs.edit().putString("addr", normalize(v)).apply()
                    load()
                } else if (!hasSaved) askAddress()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showError() {
        val html = """
            <html><head><meta name="viewport" content="width=device-width,initial-scale=1"></head>
            <body style="background:#0e141b;color:#e6edf3;font-family:sans-serif;text-align:center;padding:40px 20px">
            <h2>Tak dapat connect ke PC</h2>
            <p style="color:#7d8b9a">Pastikan PC Deck jalan kat PC dan phone Wi-Fi sama.</p>
            <p><a href="pcdeck://retry" style="display:inline-block;padding:14px 28px;background:#1a9fff;color:#fff;border-radius:12px;text-decoration:none;margin:6px">Cuba lagi</a>
            <a href="pcdeck://change" style="display:inline-block;padding:14px 28px;background:#232f40;color:#fff;border-radius:12px;text-decoration:none;margin:6px">Tukar alamat</a></p>
            </body></html>
        """.trimIndent()
        web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
    }

    private fun immersive() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
    }

    override fun onPause() {
        web.onPause()
        super.onPause()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        AlertDialog.Builder(this)
            .setItems(arrayOf("Reload", "Tukar alamat PC", "Keluar")) { _, which ->
                when (which) {
                    0 -> load()
                    1 -> askAddress()
                    2 -> finish()
                }
            }.show()
    }
}
