package com.example.data.direct

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONObject

private val Context.directDataStore by preferencesDataStore(name = "direct_local_prefs")

/**
 * Android DataStore Preferences persistence for all 1,000+ Direct settings
 * and active local identity metadata. Completely local — zero cloud sync.
 */
object DirectPreferencesStore {
    private val KEY_SETTINGS_JSON = stringPreferencesKey("settings_overrides_json")
    private val KEY_ACTIVE_PROFILE_ID = stringPreferencesKey("active_local_profile_id")

    suspend fun loadValues(context: Context): MutableMap<String, String> {
        val defaults = DirectPreferencesRegistry.allSettings.associate { it.id to it.defaultValue }.toMutableMap()
        val prefs = context.applicationContext.directDataStore.data.first()
        val raw = prefs[KEY_SETTINGS_JSON]
        if (!raw.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(raw)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (defaults.containsKey(key)) {
                        defaults[key] = obj.optString(key, defaults[key] ?: "")
                    }
                }
            }
        }
        return defaults
    }

    suspend fun saveValues(context: Context, values: Map<String, String>) {
        val overrides = DirectPreferencesRegistry.exportNonDefaultJson(values)
        context.applicationContext.directDataStore.edit { prefs ->
            prefs[KEY_SETTINGS_JSON] = overrides
        }
    }

    suspend fun getActiveProfileId(context: Context): String? {
        val prefs = context.applicationContext.directDataStore.data.first()
        return prefs[KEY_ACTIVE_PROFILE_ID]?.takeIf { it.isNotBlank() }
    }

    suspend fun setActiveProfileId(context: Context, profileId: String) {
        context.applicationContext.directDataStore.edit { prefs ->
            prefs[KEY_ACTIVE_PROFILE_ID] = profileId
        }
    }

    suspend fun exportOverridesJson(context: Context): String {
        val prefs = context.applicationContext.directDataStore.data.first()
        return prefs[KEY_SETTINGS_JSON] ?: "{}"
    }

    suspend fun importOverridesJson(context: Context, rawJson: String, merge: Boolean): Int {
        val validIds = DirectPreferencesRegistry.allSettings.map { it.id }.toSet()
        val incoming = runCatching {
            val obj = JSONObject(rawJson)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k in validIds) put(k, obj.optString(k, ""))
                }
            }
        }.getOrDefault(emptyMap())
        val base = if (merge) loadValues(context) else DirectPreferencesRegistry.allSettings.associate { it.id to it.defaultValue }.toMutableMap()
        base.putAll(incoming)
        saveValues(context, base)
        return incoming.size
    }
}
