package com.lightbrowser

import android.app.Application
import androidx.lifecycle.ProcessLifecycleOwner
import com.lightbrowser.blocklist.BlocklistManager
import com.lightbrowser.prefs.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class LightBrowserApp : Application() {

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        BlocklistManager.init(this)
        
        // Schedule periodic blocklist updates
        scheduleBlocklistUpdates()
    }

    private fun scheduleBlocklistUpdates() {
        CoroutineScope(Dispatchers.IO).launch {
            BlocklistManager.updateIfNeeded()
        }
    }
}