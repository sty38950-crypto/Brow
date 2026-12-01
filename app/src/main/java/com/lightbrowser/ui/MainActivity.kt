package com.lightbrowser.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.lightbrowser.R
import com.lightbrowser.blocklist.BlocklistManager
import com.lightbrowser.prefs.Prefs
import com.lightbrowser.webview.AdBlockWebViewClient
import com.lightbrowser.webview.WebViewConfig
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var urlBar: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var bottomNav: BottomNavigationView
    private lateinit var fab: FloatingActionButton
    private var webViewClient: AdBlockWebViewClient? = null
    private var isFullscreen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        setupWebView()
        setupUrlBar()
        setupBottomNav()
        setupFab()
        handleIntent(intent)
    }

    private fun initViews() {
        webView = findViewById(R.id.webView)
        urlBar = findViewById(R.id.urlBar)
        progressBar = findViewById(R.id.progressBar)
        bottomNav = findViewById(R.id.bottomNav)
        fab = findViewById(R.id.fab)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        WebViewConfig.configure(webView, this)

        webViewClient = AdBlockWebViewClient(
            context = this,
            onUrlChange = { url -> runOnUiThread { updateUrlBar(url) } },
            onTitleChange = { title -> runOnUiThread { title?.let { supportActionBar?.title = it } } },
            onProgressChange = { progress -> runOnUiThread { updateProgress(progress) } },
            onError = { code, desc, url -> runOnUiThread { onWebError(code, desc, url) } }
        )
        webView.webViewClient = webViewClient
    }

    private fun setupUrlBar() {
        urlBar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                loadUrlFromBar()
                true
            } else false
        }
        urlBar.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) urlBar.selectAll()
        }
    }

    private fun setupBottomNav() {
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_back -> { webView.goBack(); true }
                R.id.nav_forward -> { webView.goForward(); true }
                R.id.nav_home -> { loadHomePage(); true }
                R.id.nav_menu -> { showMenu(); true }
                else -> false
            }
        }
        updateNavButtons()
    }

    private fun setupFab() {
        fab.setOnClickListener { webView.reload() }
        fab.setOnLongClickListener {
            showQuickActions()
            true
        }
    }

    private fun handleIntent(intent: Intent) {
        val url = intent.data?.toString() ?: intent.getStringExtra("url") ?: Prefs.homeUrl
        loadUrl(url)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun loadUrlFromBar() {
        var input = urlBar.text.toString().trim()
        if (input.isBlank()) return
        
        if (!input.startsWith("http://") && !input.startsWith("https://")) {
            // Check if it looks like a URL or search query
            if (input.contains(".") && !input.contains(" ")) {
                input = "https://$input"
            } else {
                // Search query
                val engine = Prefs.searchEngine
                input = when (engine) {
                    "google" -> "https://www.google.com/search?q=${Uri.encode(input)}"
                    "bing" -> "https://www.bing.com/search?q=${Uri.encode(input)}"
                    "brave" -> "https://search.brave.com/search?q=${Uri.encode(input)}"
                    else -> "https://duckduckgo.com/?q=${Uri.encode(input)}"
                }
            }
        }
        loadUrl(input)
        urlBar.clearFocus()
    }

    private fun loadUrl(url: String) {
        webView.loadUrl(url)
    }

    private fun loadHomePage() {
        loadUrl(Prefs.homeUrl)
    }

    private fun updateUrlBar(url: String) {
        urlBar.setText(url)
        urlBar.setSelection(0)
        updateNavButtons()
    }

    private fun updateProgress(progress: Int) {
        progressBar.isVisible = progress < 100
        progressBar.progress = progress
        if (progress == 100) {
            lifecycleScope.launch {
                delay(300)
                progressBar.isVisible = false
            }
        }
    }

    private fun updateNavButtons() {
        bottomNav.menu.findItem(R.id.nav_back).isEnabled = webView.canGoBack()
        bottomNav.menu.findItem(R.id.nav_forward).isEnabled = webView.canGoForward()
    }

    private fun onWebError(code: Int, desc: String, url: String) {
        val errorHtml = """
            <html><body style='font-family:sans-serif;padding:20px;text-align:center;color:#333'>
                <h2>🌐 No se pudo cargar la página</h2>
                <p><b>$url</b></p>
                <p style='color:#666'>$desc (código: $code)</p>
                <button onclick='location.reload()' style='padding:12px 24px;font-size:16px;background:#2196F3;color:white;border:none;border-radius:4px'>
                    Reintentar
                </button>
            </body></html>
        """.trimIndent()
        webView.loadDataWithBaseURL(url, errorHtml, "text/html", "UTF-8", null)
    }

    private fun showMenu() {
        val popup = android.widget.PopupMenu(this, bottomNav.findViewById(R.id.nav_menu))
        popup.menuInflater.inflate(R.menu.main_menu, popup.menu)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.menu_new_tab -> Toast.makeText(this, "Tabs coming soon", Toast.LENGTH_SHORT).show()
                R.id.menu_bookmarks -> Toast.makeText(this, "Bookmarks coming soon", Toast.LENGTH_SHORT).show()
                R.id.menu_history -> Toast.makeText(this, "History coming soon", Toast.LENGTH_SHORT).show()
                R.id.menu_downloads -> startActivity(Intent(this, DownloadsActivity::class.java))
                R.id.menu_settings -> startActivity(Intent(this, SettingsActivity::class.java))
                R.id.menu_block_stats -> showBlockStats()
                R.id.menu_desktop_mode -> toggleDesktopMode()
                R.id.menu_find -> webView.showFindDialog(null, true)
                R.id.menu_share -> shareCurrentUrl()
                R.id.menu_about -> showAbout()
                else -> false
            }
            true
        }
        popup.show()
    }

    private fun showQuickActions() {
        val actions = arrayOf("Recargar", "Nueva pestaña", "Marcar página", "Compartir", "Configuración")
        android.widget.ArrayAdapter(this, android.R.layout.select_dialog_item, actions).also { adapter ->
            android.app.AlertDialog.Builder(this)
                .setTitle("Acciones rápidas")
                .setAdapter(adapter) { _, which ->
                    when (which) {
                        0 -> webView.reload()
                        1 -> Toast.makeText(this, "Tabs coming soon", Toast.LENGTH_SHORT).show()
                        2 -> Toast.makeText(this, "Bookmarks coming soon", Toast.LENGTH_SHORT).show()
                        3 -> shareCurrentUrl()
                        4 -> startActivity(Intent(this, SettingsActivity::class.java))
                    }
                }
                .show()
        }
    }

    private fun showBlockStats() {
        val (domains, cosmetic) = BlocklistManager.getStats()
        val blocked = webViewClient?.getBlockedCount() ?: 0
        android.app.AlertDialog.Builder(this)
            .setTitle("Estadísticas de bloqueo")
            .setMessage("Dominios en lista: $domains\nFiltros cosméticos: $cosmetic\nBloqueados en esta página: $blocked")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun toggleDesktopMode() {
        Prefs.desktopMode = !Prefs.desktopMode
        webView.reload()
        Toast.makeText(this, "Modo escritorio: ${if (Prefs.desktopMode) "ON" else "OFF"}", Toast.LENGTH_SHORT).show()
    }

    private fun shareCurrentUrl() {
        val url = webView.url ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            putExtra(Intent.EXTRA_SUBJECT, webView.title)
        }
        startActivity(Intent.createChooser(intent, "Compartir enlace"))
    }

    private fun showAbout() {
        android.app.AlertDialog.Builder(this)
            .setTitle("LightBrowser")
            .setMessage("Navegador ligero con bloqueo de anuncios\nVersión 1.0\n\nBasado en WebView del sistema\nListas: EasyList + EasyPrivacy")
            .setPositiveButton("OK", null)
            .show()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onPause() {
        super.onPause()
        webView.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onDestroy() {
        (findViewById<FrameLayout>(R.id.webViewContainer)?.let { it.removeView(webView) })
        webView.destroy()
        super.onDestroy()
    }
}