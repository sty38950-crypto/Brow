package com.lightbrowser.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager

object Prefs {
    private const val KEY_HOME_URL = "home_url"
    private const val KEY_BLOCK_ADS = "block_ads"
    private const val KEY_BLOCK_TRACKERS = "block_trackers"
    private const val KEY_DNS_OVER_HTTPS = "dns_over_https"
    private const val KEY_DNS_PROVIDER = "dns_provider"
    private const val KEY_DESKTOP_MODE = "desktop_mode"
    private const val KEY_JAVA_SCRIPT = "javascript_enabled"
    private const val KEY_THIRD_PARTY_COOKIES = "third_party_cookies"
    private const val KEY_SEARCH_ENGINE = "search_engine"
    private const val KEY_TV_MODE = "tv_mode"

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        prefs = PreferenceManager.getDefaultSharedPreferences(context)
    }

    private fun get(): SharedPreferences = prefs ?: throw IllegalStateException("Prefs not initialized. Call Prefs.init(context) first.")

    // Home URL
    var homeUrl: String
        get() = get().getString(KEY_HOME_URL, "https://duckduckgo.com") ?: "https://duckduckgo.com"
        set(value) = get().edit().putString(KEY_HOME_URL, value).apply()

    // Ad blocking
    var blockAds: Boolean
        get() = get().getBoolean(KEY_BLOCK_ADS, true)
        set(value) = get().edit().putBoolean(KEY_BLOCK_ADS, value).apply()

    var blockTrackers: Boolean
        get() = get().getBoolean(KEY_BLOCK_TRACKERS, true)
        set(value) = get().edit().putBoolean(KEY_BLOCK_TRACKERS, value).apply()

    // DNS over HTTPS
    var dnsOverHttps: Boolean
        get() = get().getBoolean(KEY_DNS_OVER_HTTPS, false)
        set(value) = get().edit().putBoolean(KEY_DNS_OVER_HTTPS, value).apply()

    var dnsProvider: String
        get() = get().getString(KEY_DNS_PROVIDER, "cloudflare") ?: "cloudflare"
        set(value) = get().edit().putString(KEY_DNS_PROVIDER, value).apply()

    // Browser behavior
    var desktopMode: Boolean
        get() = get().getBoolean(KEY_DESKTOP_MODE, false)
        set(value) = get().edit().putBoolean(KEY_DESKTOP_MODE, value).apply()

    var javaScriptEnabled: Boolean
        get() = get().getBoolean(KEY_JAVA_SCRIPT, true)
        set(value) = get().edit().putBoolean(KEY_JAVA_SCRIPT, value).apply()

    var allowThirdPartyCookies: Boolean
        get() = get().getBoolean(KEY_THIRD_PARTY_COOKIES, false)
        set(value) = get().edit().putBoolean(KEY_THIRD_PARTY_COOKIES, value).apply()

    // Search engine
    var searchEngine: String
        get() = get().getString(KEY_SEARCH_ENGINE, "duckduckgo") ?: "duckduckgo"
        set(value) = get().edit().putString(KEY_SEARCH_ENGINE, value).apply()

    // TV mode (auto-detected or forced)
    var tvMode: Boolean
        get() = get().getBoolean(KEY_TV_MODE, false)
        set(value) = get().edit().putBoolean(KEY_TV_MODE, value).apply()

    fun reset() = get().edit().clear().apply()
}