package com.lightbrowser.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import androidx.preference.SwitchPreferenceCompat
import androidx.preference.ListPreference
import androidx.preference.EditTextPreference
import com.lightbrowser.R
import com.lightbrowser.prefs.Prefs

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        supportFragmentManager
            .beginTransaction()
            .replace(R.id.settingsContainer, SettingsFragment())
            .commit()
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)
            setupPreferences()
        }

        private fun setupPreferences() {
            // Home URL
            findPreference<EditTextPreference>("home_url")?.let {
                it.setText(Prefs.homeUrl)
                it.setOnPreferenceChangeListener { _, newValue ->
                    Prefs.homeUrl = newValue as String
                    true
                }
            }

            // Block ads
            findPreference<SwitchPreferenceCompat>("block_ads")?.let {
                it.isChecked = Prefs.blockAds
                it.setOnPreferenceChangeListener { _, newValue ->
                    Prefs.blockAds = newValue as Boolean
                    true
                }
            }

            // Block trackers
            findPreference<SwitchPreferenceCompat>("block_trackers")?.let {
                it.isChecked = Prefs.blockTrackers
                it.setOnPreferenceChangeListener { _, newValue ->
                    Prefs.blockTrackers = newValue as Boolean
                    true
                }
            }

            // DNS over HTTPS
            findPreference<SwitchPreferenceCompat>("dns_over_https")?.let {
                it.isChecked = Prefs.dnsOverHttps
                it.setOnPreferenceChangeListener { _, newValue ->
                    Prefs.dnsOverHttps = newValue as Boolean
                    true
                }
            }

            // DNS Provider
            findPreference<ListPreference>("dns_provider")?.let {
                it.value = Prefs.dnsProvider
                it.setOnPreferenceChangeListener { _, newValue ->
                    Prefs.dnsProvider = newValue as String
                    true
                }
            }

            // Desktop mode
            findPreference<SwitchPreferenceCompat>("desktop_mode")?.let {
                it.isChecked = Prefs.desktopMode
                it.setOnPreferenceChangeListener { _, newValue ->
                    Prefs.desktopMode = newValue as Boolean
                    true
                }
            }

            // JavaScript
            findPreference<SwitchPreferenceCompat>("javascript_enabled")?.let {
                it.isChecked = Prefs.javaScriptEnabled
                it.setOnPreferenceChangeListener { _, newValue ->
                    Prefs.javaScriptEnabled = newValue as Boolean
                    true
                }
            }

            // Third-party cookies
            findPreference<SwitchPreferenceCompat>("third_party_cookies")?.let {
                it.isChecked = Prefs.allowThirdPartyCookies
                it.setOnPreferenceChangeListener { _, newValue ->
                    Prefs.allowThirdPartyCookies = newValue as Boolean
                    true
                }
            }

            // Search engine
            findPreference<ListPreference>("search_engine")?.let {
                it.value = Prefs.searchEngine
                it.setOnPreferenceChangeListener { _, newValue ->
                    Prefs.searchEngine = newValue as String
                    true
                }
            }

            // Blocklist stats
            findPreference<Preference>("blocklist_stats")?.let {
                it.setOnPreferenceClickListener {
                    val (domains, cosmetic) = com.lightbrowser.blocklist.BlocklistManager.getStats()
                    androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle("Estadísticas de listas de bloqueo")
                        .setMessage("Dominios: $domains\nFiltros cosméticos: $cosmetic")
                        .setPositiveButton("OK", null)
                        .show()
                    true
                }
            }

            // Force update blocklists
            findPreference<Preference>("update_blocklists")?.let {
                it.setOnPreferenceClickListener {
                    com.lightbrowser.blocklist.BlocklistManager.updateIfNeeded(requireContext())
                    Toast.makeText(requireContext(), "Actualizando listas...", Toast.LENGTH_SHORT).show()
                    true
                }
            }

            // About
            findPreference<Preference>("about")?.let {
                it.setOnPreferenceClickListener {
                    androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle("LightBrowser")
                        .setMessage("Navegador ligero con bloqueo de anuncios\nVersión 1.0\n\nBasado en Android WebView\nListas: EasyList + EasyPrivacy\n\nFire TV optimizado con Leanback")
                        .setPositiveButton("OK", null)
                        .show()
                    true
                }
            }
        }
    }
}