package com.lightbrowser.ui.tv

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import com.lightbrowser.R
import com.lightbrowser.blocklist.BlocklistManager
import com.lightbrowser.prefs.Prefs
import com.lightbrowser.webview.AdBlockWebViewClient
import com.lightbrowser.webview.WebViewConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TvMainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var urlBar: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var browseFragment: TvBrowseFragment
    private var webViewClient: AdBlockWebViewClient? = null
    private var isBrowseMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tv_main)

        initViews()
        setupWebView()
        setupBrowseFragment()
        handleIntent(intent)
    }

    private fun initViews() {
        webView = findViewById(R.id.webView)
        urlBar = findViewById(R.id.urlBar)
        progressBar = findViewById(R.id.progressBar)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        WebViewConfig.configure(webView, this)

        webViewClient = AdBlockWebViewClient(
            context = this,
            onUrlChange = { url -> runOnUiThread { urlBar.text = url } },
            onTitleChange = { title -> runOnUiThread { title?.let { updateBrowseHeader(it) } } },
            onProgressChange = { progress -> runOnUiThread { updateProgress(progress) } },
            onError = { code, desc, url -> runOnUiThread { onWebError(code, desc, url) } }
        )
        webView.webViewClient = webViewClient
        
        // TV-specific: enable spatial navigation for D-pad
        webView.settings.setSupportZoom(true)
    }

    private fun setupBrowseFragment() {
        browseFragment = TvBrowseFragment()
        supportFragmentManager.beginTransaction()
            .replace(R.id.browseFragmentContainer, browseFragment)
            .commit()
    }

    private fun handleIntent(intent: Intent) {
        val url = intent.data?.toString() ?: intent.getStringExtra("url") ?: Prefs.homeUrl
        loadUrl(url)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun loadUrl(url: String) {
        webView.loadUrl(url)
        exitBrowseMode()
    }

    private fun updateProgress(progress: Int) {
        progressBar.visibility = if (progress < 100) View.VISIBLE else View.GONE
        progressBar.progress = progress
    }

    private fun onWebError(code: Int, desc: String, url: String) {
        val errorHtml = """
            <html><body style='font-family:sans-serif;padding:60px;text-align:center;color:white;background:#1a1a1a;font-size:24px'>
                <h1>No se pudo cargar</h1>
                <p style='color:#aaa;margin:20px'>$url</p>
                <p style='color:#888'>$desc</p>
                <button onclick='location.reload()' style='margin-top:30px;padding:20px 40px;font-size:28px;background:#2196F3;color:white;border:none;border-radius:8px'>
                    Reintentar
                </button>
            </body></html>
        """.trimIndent()
        webView.loadDataWithBaseURL(url, errorHtml, "text/html", "UTF-8", null)
    }

    private fun enterBrowseMode() {
        isBrowseMode = true
        browseFragment.refreshUI()
        findViewById<FrameLayout>(R.id.webViewContainer).visibility = View.GONE
        findViewById<View>(R.id.browseFragmentContainer).visibility = View.VISIBLE
        urlBar.visibility = View.GONE
    }

    private fun exitBrowseMode() {
        isBrowseMode = false
        findViewById<FrameLayout>(R.id.webViewContainer).visibility = View.VISIBLE
        findViewById<View>(R.id.browseFragmentContainer).visibility = View.GONE
        urlBar.visibility = View.VISIBLE
        webView.requestFocus()
    }

    private fun updateBrowseHeader(title: String) {
        browseFragment.updateHeader(title)
    }

    private fun showBlockStats() {
        val (domains, cosmetic) = BlocklistManager.getStats()
        val blocked = webViewClient?.getBlockedCount() ?: 0
        Toast.makeText(this, "Bloqueados: $blocked | Dominios: $domains | Cosméticos: $cosmetic", Toast.LENGTH_LONG).show()
    }

    // D-pad / Remote handling
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (isBrowseMode) {
                    browseFragment.onItemClicked()
                    true
                } else {
                    webView.requestFocus()
                    true
                }
            }
            KeyEvent.KEYCODE_BACK -> {
                if (isBrowseMode) {
                    exitBrowseMode()
                    true
                } else if (webView.canGoBack()) {
                    webView.goBack()
                    true
                } else {
                    super.onKeyDown(keyCode, event)
                }
            }
            KeyEvent.KEYCODE_MENU -> {
                if (!isBrowseMode) enterBrowseMode()
                true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (isBrowseMode) {
                    browseFragment.dispatchKeyEvent(event)
                } else {
                    webView.dispatchKeyEvent(event)
                }
                true
            }
            else -> super.onKeyDown(keyCode, event)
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

class TvBrowseFragment : BrowseSupportFragment() {

    private val adapter = ArrayObjectAdapter(ListRowPresenter())
    private var headerTitle = "LightBrowser"
    private var onItemClickListener: (() -> Unit)? = null

    init {
        setHeadersState(HEADERS_ENABLED)
        setHeadersTransitionOnBackEnabled(true)
        setBrandColor(0xFF1E1E1E)
        setSearchAffordanceColor(0xFF2196F3)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupRows()
    }

    private fun setupRows() {
        adapter.clear()
        
        // Quick access row
        val quickItems = ArrayObjectAdapter(QuickItemPresenter())
        quickItems.add(QuickItem("🏠 Inicio", "home"))
        quickItems.add(QuickItem("🔍 Buscar", "search"))
        quickItems.add(QuickItem("⭐ Favoritos", "bookmarks"))
        quickItems.add(QuickItem("📥 Descargas", "downloads"))
        quickItems.add(QuickItem("🛡️ Estadísticas bloqueo", "blockstats"))
        quickItems.add(QuickItem("⚙️ Configuración", "settings"))
        adapter.add(ListRow(HeaderItem(0, "Acceso rápido"), quickItems))

        // Search engines row
        val engineItems = ArrayObjectAdapter(QuickItemPresenter())
        engineItems.add(QuickItem("🦆 DuckDuckGo", "engine_duckduckgo"))
        engineItems.add(QuickItem("🔵 Google", "engine_google"))
        engineItems.add(QuickItem("🟣 Brave", "engine_brave"))
        engineItems.add(QuickItem("🔷 Bing", "engine_bing"))
        adapter.add(ListRow(HeaderItem(1, "Motores de búsqueda"), engineItems))

        this.adapter = adapter
    }

    fun updateHeader(title: String) {
        headerTitle = title
        // Update header if visible
    }

    fun refreshUI() {
        setupRows()
    }

    fun onItemClicked() {
        val selectedItem = adapter.getAdapterForRow(getSelectedPosition())?.getItem(getSelectedPosition()) as? QuickItem
        selectedItem?.let { handleItemClick(it) }
    }

    private fun handleItemClick(item: QuickItem) {
        val activity = activity as? TvMainActivity ?: return
        when (item.action) {
            "home" -> activity.loadUrl(Prefs.homeUrl)
            "search" -> showSearchDialog()
            "bookmarks" -> Toast.makeText(activity, "Favoritos próximamente", Toast.LENGTH_SHORT).show()
            "downloads" -> activity.startActivity(Intent(activity, DownloadsActivity::class.java))
            "blockstats" -> activity.showBlockStats()
            "settings" -> activity.startActivity(Intent(activity, SettingsActivity::class.java))
            "engine_duckduckgo" -> { Prefs.searchEngine = "duckduckgo"; Toast.makeText(activity, "DuckDuckGo seleccionado", Toast.LENGTH_SHORT).show() }
            "engine_google" -> { Prefs.searchEngine = "google"; Toast.makeText(activity, "Google seleccionado", Toast.LENGTH_SHORT).show() }
            "engine_brave" -> { Prefs.searchEngine = "brave"; Toast.makeText(activity, "Brave seleccionado", Toast.LENGTH_SHORT).show() }
            "engine_bing" -> { Prefs.searchEngine = "bing"; Toast.makeText(activity, "Bing seleccionado", Toast.LENGTH_SHORT).show() }
        }
    }

    private fun showSearchDialog() {
        val activity = activity ?: return
        val input = android.widget.EditText(activity).apply {
            hint = "Buscar..."
            setSingleLine(true)
            setTextSize(24f)
        }
        android.app.AlertDialog.Builder(activity)
            .setTitle("Buscar en ${Prefs.searchEngine}")
            .setView(input)
            .setPositiveButton("Buscar") { _, _ ->
                val query = input.text.toString().trim()
                if (query.isNotBlank()) {
                    val url = when (Prefs.searchEngine) {
                        "google" -> "https://www.google.com/search?q=${Uri.encode(query)}"
                        "bing" -> "https://www.bing.com/search?q=${Uri.encode(query)}"
                        "brave" -> "https://search.brave.com/search?q=${Uri.encode(query)}"
                        else -> "https://duckduckgo.com/?q=${Uri.encode(query)}"
                    }
                    activity.loadUrl(url)
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    data class QuickItem(val label: String, val action: String)

    class QuickItemPresenter : Presenter() {
        override fun onCreateViewHolder(parent: android.view.ViewGroup): ViewHolder {
            val textView = android.widget.TextView(parent.context).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setPadding(32, 24, 32, 24)
                textSize = 28f
                setTextColor(0xFFFFFFFF.toInt())
                backgroundResource = R.drawable.tv_item_background
            }
            return ViewHolder(textView)
        }

        override fun onBindViewHolder(viewHolder: ViewHolder, item: Any) {
            (viewHolder.view as android.widget.TextView).text = (item as QuickItem).label
        }

        override fun onUnbindViewHolder(viewHolder: ViewHolder) {}
    }
}