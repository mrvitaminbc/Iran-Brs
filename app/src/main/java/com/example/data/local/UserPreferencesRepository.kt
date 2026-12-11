package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CustomApiAuthType
import com.example.model.CustomApiConfig
import com.example.model.CustomApiMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tse_signal_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val WATCHLIST = stringSetPreferencesKey("watchlist_symbols")
        val REFRESH_SECONDS = intPreferencesKey("refresh_interval_seconds")
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val BACKGROUND_ALERTS = booleanPreferencesKey("background_alerts_enabled")
        val PORTFOLIO_CAPITAL_RIAL = longPreferencesKey("portfolio_capital_rial")
        val RISK_PER_TRADE_PCT = doublePreferencesKey("risk_per_trade_pct")
        val GUEST_MODE_ENABLED = booleanPreferencesKey("guest_mode_enabled")
        val OFFLINE_GOOGLE_BYPASS = booleanPreferencesKey("offline_google_bypass_enabled")
        val PINNED_INS_CODES = stringSetPreferencesKey("pinned_ins_codes")
        val CUSTOM_API_MODE = stringPreferencesKey("custom_api_mode")
        val CUSTOM_API_URL = stringPreferencesKey("custom_api_url")
        val CUSTOM_API_AUTH_TYPE = stringPreferencesKey("custom_api_auth_type")
        val CUSTOM_API_HEADER_NAME = stringPreferencesKey("custom_api_header_name")
        val CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
        val CUSTOM_API_DISPLAY_NAME = stringPreferencesKey("custom_api_display_name")
        val SIMPLE_UI_MODE = booleanPreferencesKey("simple_ui_mode")
    }

    val pinnedCodes: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.PINNED_INS_CODES] ?: emptySet()
    }

    val watchlistCodes: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.WATCHLIST] ?: DEFAULT_WATCHLIST
    }

    val refreshIntervalSeconds: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.REFRESH_SECONDS] ?: 30
    }

    val darkThemeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_THEME] ?: false
    }

    val simpleUiMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SIMPLE_UI_MODE] ?: false
    }

    val backgroundAlertsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.BACKGROUND_ALERTS] ?: false
    }

    val portfolioCapitalRial: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[Keys.PORTFOLIO_CAPITAL_RIAL] ?: 1_000_000_000L // 100 Million Tomans default
    }

    val riskPerTradePct: Flow<Double> = context.dataStore.data.map { prefs ->
        prefs[Keys.RISK_PER_TRADE_PCT] ?: 2.0
    }

    val guestModeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.GUEST_MODE_ENABLED] ?: false
    }

    val offlineGoogleBypassEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.OFFLINE_GOOGLE_BYPASS] ?: false
    }

    val customApiConfig: Flow<CustomApiConfig> = context.dataStore.data.map { prefs ->
        val mode = prefs[Keys.CUSTOM_API_MODE]
            ?.let { raw -> runCatching { CustomApiMode.valueOf(raw) }.getOrNull() }
            ?: CustomApiMode.OFFICIAL_TSETMC
        val authType = prefs[Keys.CUSTOM_API_AUTH_TYPE]
            ?.let { raw -> runCatching { CustomApiAuthType.valueOf(raw) }.getOrNull() }
            ?: CustomApiAuthType.NONE
        CustomApiConfig(
            mode = mode,
            url = prefs[Keys.CUSTOM_API_URL].orEmpty(),
            authType = authType,
            headerOrParamName = prefs[Keys.CUSTOM_API_HEADER_NAME].orEmpty(),
            apiKey = prefs[Keys.CUSTOM_API_KEY].orEmpty(),
            displayName = prefs[Keys.CUSTOM_API_DISPLAY_NAME].orEmpty()
        )
    }

    suspend fun toggleWatchlist(insCode: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.WATCHLIST] ?: DEFAULT_WATCHLIST
            prefs[Keys.WATCHLIST] = if (insCode in current) current - insCode else current + insCode
        }
    }

    suspend fun setWatchlistCodes(codes: List<String>) {
        val sanitized = codes.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(200).toSet()
        context.dataStore.edit { prefs ->
            prefs[Keys.WATCHLIST] = sanitized
        }
    }

    suspend fun setRefreshInterval(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REFRESH_SECONDS] = seconds
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = enabled
        }
    }

    suspend fun setSimpleUiMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SIMPLE_UI_MODE] = enabled
        }
    }

    suspend fun setBackgroundAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_ALERTS] = enabled
        }
    }

    suspend fun setPortfolioSettings(capitalRial: Long, riskPct: Double) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PORTFOLIO_CAPITAL_RIAL] = capitalRial.coerceAtLeast(10_000_000L)
            prefs[Keys.RISK_PER_TRADE_PCT] = riskPct.coerceIn(0.25, 10.0)
        }
    }

    suspend fun setGuestModeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GUEST_MODE_ENABLED] = enabled
        }
    }

    suspend fun setOfflineGoogleBypassEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OFFLINE_GOOGLE_BYPASS] = enabled
        }
    }

    suspend fun togglePinnedSymbol(insCode: String, maxPinned: Int = 5) {
        val clean = insCode.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_INS_CODES]?.toMutableList() ?: mutableListOf()
            if (clean in current) {
                current.removeAll { it == clean }
            } else {
                current.add(clean)
                while (current.size > maxPinned.coerceAtLeast(1)) {
                    current.removeAt(0)
                }
            }
            prefs[Keys.PINNED_INS_CODES] = current.toSet()
        }
    }

    suspend fun saveCustomApiConfig(config: CustomApiConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_API_MODE] = config.mode.name
            prefs[Keys.CUSTOM_API_URL] = config.url.trim()
            prefs[Keys.CUSTOM_API_AUTH_TYPE] = config.authType.name
            prefs[Keys.CUSTOM_API_HEADER_NAME] = config.headerOrParamName.trim()
            prefs[Keys.CUSTOM_API_KEY] = config.apiKey.trim()
            prefs[Keys.CUSTOM_API_DISPLAY_NAME] = config.displayName.trim()
        }
    }

    suspend fun resetCustomApiConfig() {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_API_MODE] = CustomApiMode.OFFICIAL_TSETMC.name
            prefs.remove(Keys.CUSTOM_API_URL)
            prefs.remove(Keys.CUSTOM_API_AUTH_TYPE)
            prefs.remove(Keys.CUSTOM_API_HEADER_NAME)
            prefs.remove(Keys.CUSTOM_API_KEY)
            prefs.remove(Keys.CUSTOM_API_DISPLAY_NAME)
        }
    }

    companion object {
        // Default well-known TSE insCodes (فولاد، فملی، خودرو، شستا، وبملت، شپنا)
        val DEFAULT_WATCHLIST = setOf(
            "46348559193224090", // فولاد
            "35425587644337450", // فملی
            "65883838195688438", // خودرو
            "2400322364771558",  // شستا
            "778253364357513",   // وبملت
            "7745894403636165"   // شپنا
        )
    }
}
