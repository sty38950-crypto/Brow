package com.lightbrowser.blocklist

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import com.lightbrowser.prefs.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.URL
import java.util.concurrent.TimeUnit

object BlocklistManager {
    private const val TAG = "BlocklistManager"
    private const val WORK_NAME = "blocklist_update"
    private const val UPDATE_INTERVAL_HOURS = 24L
    
    // Embedded minimal blocklists (compressed base64 in real app)
    private val DEFAULT_DOMAIN_BLOCKLIST = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adnxs.com", "adsrvr.org", "adform.net", "criteo.com",
        "rubiconproject.com", "pubmatic.com", "openx.net",
        "amazon-adsystem.com", "ads.yahoo.com", "advertising.com",
        "mediaplex.com", "atdmt.com", "serving-sys.com",
        "eyeviewads.com", "connatix.com", "teads.tv",
        "outbrain.com", "taboola.com", "mgid.com",
        "revcontent.com", "content.ad", "adblade.com",
        "earnify.com", "zemanta.com", "sharethrough.com",
        "ligatus.com", "plista.com", "adup-tech.com",
        "yldbt.com", "yieldmo.com", "sonobi.com",
        "indexww.com", "bidr.io", "bidswitch.net",
        "casalemedia.com", "adhigh.net", "admixer.net",
        "adswizz.com", "audioads.com", "spotx.tv",
        "freewheel.com", "theplatform.com", "brightcove.com"
    )

    private val DEFAULT_COSMETIC_FILTERS = listOf(
        "##.ad-banner", "##.advertisement", "##.adsbox", "##.adslot",
        "##[id*='ad-']", "##[class*='ad-']", "##[data-ad]",
        "##.sponsored", "##.promo-box", "##.recommended-content",
        "##iframe[src*='doubleclick']", "##iframe[src*='googlesyndication']",
        "##iframe[src*='adnxs']", "##iframe[src*='criteo']"
    )

    private var domainBlocklist: Set<String> = emptySet()
    private var cosmeticFilters: List<String> = emptyList()
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        
        // Load embedded lists first
        domainBlocklist = DEFAULT_DOMAIN_BLOCKLIST
        cosmeticFilters = DEFAULT_COSMETIC_FILTERS
        
        // Then load any updated lists from storage
        loadFromStorage(context)
        initialized = true
    }

    private fun loadFromStorage(context: Context) {
        try {
            val prefs = context.getSharedPreferences("blocklists", Context.MODE_PRIVATE)
            val domainsJson = prefs.getString("domains", "") ?: ""
            val cosmeticJson = prefs.getString("cosmetic", "") ?: ""
            
            if (domainsJson.isNotBlank()) {
                val json = Json { ignoreUnknownKeys = true }
                domainBlocklist = json.decodeFromString<String>(domainsJson).split("\n").toSet()
            }
            if (cosmeticJson.isNotBlank()) {
                val json = Json { ignoreUnknownKeys = true }
                cosmeticFilters = json.decodeFromString<String>(cosmeticJson).split("\n")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load stored blocklists", e)
        }
    }

    fun saveToStorage(context: Context) {
        try {
            val prefs = context.getSharedPreferences("blocklists", Context.MODE_PRIVATE).edit()
            val json = Json { ignoreUnknownKeys = true }
            prefs.putString("domains", json.encodeToString(domainBlocklist.joinToString("\n")))
            prefs.putString("cosmetic", json.encodeToString(cosmeticFilters.joinToString("\n")))
            prefs.apply()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to save blocklists", e)
        }
    }

    fun isBlocked(url: String): Boolean {
        val host = try { URL(url).host.lowercase() } catch (e: Exception) { return false }
        return domainBlocklist.any { host.contains(it, ignoreCase = true) }
    }

    fun getCosmeticFiltersJS(): String {
        return cosmeticFilters
            .filter { it.startsWith("##") }
            .map { "document.querySelectorAll('${it.substring(2)}').forEach(el => el.remove());" }
            .joinToString("\n")
    }

    fun getStats(): Pair<Int, Int> = domainBlocklist.size to cosmeticFilters.size

    fun updateIfNeeded(context: Context = LightBrowserApp.instance!!) {
        val prefs = Prefs.get()
        val lastUpdate = prefs.getLong("blocklist_last_update", 0)
        val now = System.currentTimeMillis()
        
        if (now - lastUpdate > UPDATE_INTERVAL_HOURS * 60 * 60 * 1000) {
            enqueueUpdateWork(context)
        }
    }

    private fun enqueueUpdateWork(context: Context) {
        val workRequest = PeriodicWorkRequest.Builder(BlocklistUpdateWorker::class.java, UPDATE_INTERVAL_HOURS, TimeUnit.HOURS)
            .setBackoffCriteria(WorkRequest.BackoffPolicy.EXPONENTIAL, 1, TimeUnit.HOURS)
            .build()
        
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    // Called by worker after successful fetch
    fun onUpdateSuccess(newDomains: Set<String>, newCosmetic: List<String>, context: Context) {
        domainBlocklist = newDomains
        cosmeticFilters = newCosmetic
        saveToStorage(context)
        Prefs.get().edit().putLong("blocklist_last_update", System.currentTimeMillis()).apply()
    }
}

// Singleton access for app instance
private var _instance: LightBrowserApp? = null
val LightBrowserApp.instance: LightBrowserApp?
    get() = _instance
    set(value) { _instance = value }

class BlocklistUpdateWorker(
    appContext: Context,
    workerParams: androidx.work.WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val (domains, cosmetic) = fetchBlocklists()
            if (domains.isNotEmpty()) {
                BlocklistManager.onUpdateSuccess(domains, cosmetic, applicationContext)
                Result.success()
            } else {
                Result.retry()
            }
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private suspend fun fetchBlocklists(): Pair<Set<String>, List<String>> {
        // In production, fetch from EasyList/EasyPrivacy mirrors
        // For now, return embedded lists (simulating update)
        return BlocklistManager.DEFAULT_DOMAIN_BLOCKLIST to BlocklistManager.DEFAULT_COSMETIC_FILTERS
    }
}

class BlocklistUpdateReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: android.content.Intent?) {
        if (intent?.action == "android.intent.action.BOOT_COMPLETED") {
            BlocklistManager.enqueueUpdateWork(context)
        }
    }
}