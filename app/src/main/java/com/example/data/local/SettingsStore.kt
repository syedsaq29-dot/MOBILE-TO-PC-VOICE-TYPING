package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.protocol.PairingPayload
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "phone2pc_settings")

enum class TransportMode { AUTO, LAN_ONLY, RELAY_ONLY }

data class AppSettings(
    val deviceId: String = "",
    val pairedPc: PairingPayload? = null,
    val transportMode: TransportMode = TransportMode.AUTO,
    val customRelayUrl: String = "",
    val autoReconnect: Boolean = true,
    val liveTypingDefault: Boolean = false,
    val clipboardPasteThreshold: Int = 250,
    val voiceLanguageTag: String = "en-US",
    val ocrLanguageCode: String = "en",
    val translationEnabled: Boolean = false,
    val translationSourceCode: String = "en",
    val translationTargetCode: String = "en",
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val appendNewlineOnSend: Boolean = false
)

class SettingsStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val DEVICE_ID = stringPreferencesKey("device_id")
        val PAIRED_PC_JSON = stringPreferencesKey("paired_pc_json")
        val TRANSPORT_MODE = stringPreferencesKey("transport_mode")
        val CUSTOM_RELAY_URL = stringPreferencesKey("custom_relay_url")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val LIVE_TYPING_DEFAULT = booleanPreferencesKey("live_typing_default")
        val CLIPBOARD_THRESHOLD = intPreferencesKey("clipboard_threshold")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val OCR_LANGUAGE = stringPreferencesKey("ocr_language")
        val TRANSLATION_ENABLED = booleanPreferencesKey("translation_enabled")
        val TRANSLATION_SOURCE = stringPreferencesKey("translation_source")
        val TRANSLATION_TARGET = stringPreferencesKey("translation_target")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val APPEND_NEWLINE = booleanPreferencesKey("append_newline")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val paired = prefs[Keys.PAIRED_PC_JSON]?.let { raw ->
            runCatching { json.decodeFromString<PairingPayload>(raw) }.getOrNull()
        }
        val deviceId = prefs[Keys.DEVICE_ID] ?: ""
        AppSettings(
            deviceId = deviceId,
            pairedPc = paired,
            transportMode = runCatching {
                TransportMode.valueOf(prefs[Keys.TRANSPORT_MODE] ?: TransportMode.AUTO.name)
            }.getOrDefault(TransportMode.AUTO),
            customRelayUrl = prefs[Keys.CUSTOM_RELAY_URL] ?: "",
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            liveTypingDefault = prefs[Keys.LIVE_TYPING_DEFAULT] ?: false,
            clipboardPasteThreshold = prefs[Keys.CLIPBOARD_THRESHOLD] ?: 250,
            voiceLanguageTag = prefs[Keys.VOICE_LANGUAGE] ?: "en-US",
            ocrLanguageCode = prefs[Keys.OCR_LANGUAGE] ?: "en",
            translationEnabled = prefs[Keys.TRANSLATION_ENABLED] ?: false,
            translationSourceCode = prefs[Keys.TRANSLATION_SOURCE] ?: "en",
            translationTargetCode = prefs[Keys.TRANSLATION_TARGET] ?: "en",
            themePreference = runCatching {
                ThemePreference.valueOf(prefs[Keys.THEME_PREFERENCE] ?: ThemePreference.SYSTEM.name)
            }.getOrDefault(ThemePreference.SYSTEM),
            appendNewlineOnSend = prefs[Keys.APPEND_NEWLINE] ?: false
        )
    }

    suspend fun ensureDeviceId(): String {
        var resolved = ""
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.DEVICE_ID]
            if (existing.isNullOrBlank()) {
                val created = UUID.randomUUID().toString()
                prefs[Keys.DEVICE_ID] = created
                resolved = created
            } else {
                resolved = existing
            }
        }
        return resolved
    }

    suspend fun savePairedPc(payload: PairingPayload?) {
        context.dataStore.edit { prefs ->
            if (payload == null) {
                prefs.remove(Keys.PAIRED_PC_JSON)
            } else {
                prefs[Keys.PAIRED_PC_JSON] = json.encodeToString(payload)
            }
        }
    }

    suspend fun setTransportMode(mode: TransportMode) {
        context.dataStore.edit { it[Keys.TRANSPORT_MODE] = mode.name }
    }

    suspend fun setCustomRelayUrl(url: String) {
        context.dataStore.edit { it[Keys.CUSTOM_RELAY_URL] = url.trim() }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setLiveTypingDefault(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_TYPING_DEFAULT] = enabled }
    }

    suspend fun setClipboardThreshold(chars: Int) {
        context.dataStore.edit { it[Keys.CLIPBOARD_THRESHOLD] = chars.coerceIn(50, 5000) }
    }

    suspend fun setVoiceLanguage(tag: String) {
        context.dataStore.edit { it[Keys.VOICE_LANGUAGE] = tag }
    }

    suspend fun setOcrLanguage(code: String) {
        context.dataStore.edit { it[Keys.OCR_LANGUAGE] = code }
    }

    suspend fun setTranslationConfig(enabled: Boolean, sourceCode: String, targetCode: String) {
        context.dataStore.edit {
            it[Keys.TRANSLATION_ENABLED] = enabled
            it[Keys.TRANSLATION_SOURCE] = sourceCode
            it[Keys.TRANSLATION_TARGET] = targetCode
        }
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME_PREFERENCE] = preference.name }
    }

    suspend fun setAppendNewline(enabled: Boolean) {
        context.dataStore.edit { it[Keys.APPEND_NEWLINE] = enabled }
    }
}
