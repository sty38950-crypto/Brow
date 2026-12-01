package com.lightbrowser.webview

import android.content.Context
import android.graphics.Bitmap
import android.net.http.SslError
import android.util.Log
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.lightbrowser.blocklist.BlocklistManager
import com.lightbrowser.prefs.Prefs
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class AdBlockWebViewClient(
    private val context: Context,
    private val onUrlChange: (String) -> Unit,
    private val onTitleChange: (String?) -> Unit,
    private val onProgressChange: (Int) -> Unit,
    private val onError: (Int, String, String) -> Unit
) : WebViewClient() {

    private var blockedCount = 0

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        if (!Prefs.blockAds && !Prefs.blockTrackers) {
            return super.shouldInterceptRequest(view, request)
        }

        val url = request.url.toString()
        val isAd = BlocklistManager.isBlocked(url)
        
        if (isAd) {
            blockedCount++
            Log.d("AdBlock", "Blocked: $url")
            return WebResourceResponse(
                "text/plain",
                "utf-8",
                ByteArrayInputStream(byteArrayOf())
            )
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url.toString()
        if (url.startsWith("http://") || url.startsWith("https://")) {
            view.loadUrl(url)
            return true
        }
        // Handle other schemes (tel:, mailto:, intent:, market:)
        try {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, request.url)
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return true
        } catch (e: Exception) {
            return false
        }
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        onUrlChange(url)
        blockedCount = 0
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        
        // Inject cosmetic filters
        if (Prefs.blockAds) {
            val cosmeticJS = BlocklistManager.getCosmeticFiltersJS()
            if (cosmeticJS.isNotBlank()) {
                view.evaluateJavascript(cosmeticJS) { _ -> }
            }
        }
        
        // Apply user agent if desktop mode
        if (Prefs.desktopMode) {
            view.settings.userAgentString = getDesktopUserAgent()
        }
    }

    override fun onReceivedTitle(view: WebView, title: String?) {
        super.onReceivedTitle(view, title)
        onTitleChange(title)
    }

    override fun onProgressChanged(view: WebView, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        onProgressChange(newProgress)
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceError
    ) {
        super.onReceivedError(view, request, error)
        if (request.isForMainFrame) {
            onError(error.errorCode, error.description.toString(), request.url.toString())
        }
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        // In production, show a warning dialog instead of auto-proceeding
        if (BuildConfig.DEBUG) {
            handler.proceed()
        } else {
            handler.cancel()
            onError(-1, "SSL Error: ${error.primaryError}", view.url ?: "")
        }
    }

    fun getBlockedCount(): Int = blockedCount

    private fun getDesktopUserAgent(): String {
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    }
}

class WebViewConfig {
    companion object {
        fun configure(webView: WebView, context: Context) {
            val settings = webView.settings.apply {
                javaScriptEnabled = Prefs.javaScriptEnabled
                domStorageEnabled = true
                databaseEnabled = true
                cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = if (Prefs.desktopMode) getDesktopUserAgent() else null
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                loadWithOverviewMode = true
                useWideViewPort = true
                layoutAlgorithm = android.webkit.WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                allowFileAccess = false
                allowContentAccess = false
                allowFileAccessFromFileURLs = false
                allowUniversalAccessFromFileURLs = false
                mediaPlaybackRequiresUserGesture = false
            }

            // Third-party cookies
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, Prefs.allowThirdPartyCookies)

            // WebView features
            webView.setWebChromeClient(object : android.webkit.WebChromeClient() {
                override fun onPermissionRequest(request: android.webkit.PermissionRequest) {
                    // Auto-grant for simplicity; in production, prompt user
                    request.grant(request.resources)
                }
            })

            webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
                val request = android.app.DownloadManager.Request(android.net.Uri.parse(url))
                    .setMimeType(mimetype)
                    .addRequestHeader("User-Agent", userAgent)
                    .setTitle(contentDisposition?.split("filename=")?.last()?.replace("\"", "") ?: "download")
                    .setDescription("Downloading...")
                    .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, "")
                
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
                dm.enqueue(request)
            }
        }

        private fun getDesktopUserAgent(): String {
            return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        }
    }
}