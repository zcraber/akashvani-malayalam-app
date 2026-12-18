package com.akashvani.malayalam.data

import android.content.Context
import org.json.JSONObject

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK
}

class StationRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun getStations(): List<Station> {
        val raw = prefs.getString(KEY_STREAM_OVERRIDES, null)
        val merged = if (raw == null) {
            DefaultStations.all
        } else {
            try {
                val overrides = JSONObject(raw)
                DefaultStations.all.map { station ->
                    val item = overrides.optJSONObject(station.id) ?: return@map station
                    val url = item.optString("streamUrl", station.streamUrl).ifBlank { station.streamUrl }
                    val epgId = item.optString("epgId", station.epgId)
                    val epgUrl = item.optString("epgUrl", station.epgUrl)
                    station.copy(streamUrl = url, epgId = epgId, epgUrl = epgUrl)
                }
            } catch (_: Exception) {
                DefaultStations.all
            }
        }
        return orderByRecents(merged)
    }

    fun orderByRecents(stations: List<Station>): List<Station> {
        val recentIds = getRecentStationIds()
        if (recentIds.isEmpty()) return stations
        val rank = recentIds.withIndex().associate { (index, id) -> id to index }
        return stations.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
    }

    fun recordPlayedStation(stationId: String) {
        val updated = (listOf(stationId) + getRecentStationIds().filterNot { it == stationId })
        prefs.edit()
            .putString(KEY_LAST_STATION_ID, stationId)
            .putString(KEY_RECENT_STATION_IDS, updated.joinToString(","))
            .apply()
    }

    private fun getRecentStationIds(): List<String> {
        val raw = prefs.getString(KEY_RECENT_STATION_IDS, null)
        if (!raw.isNullOrBlank()) {
            return raw.split(",").filter { it.isNotBlank() }
        }
        val legacyLast = prefs.getString(KEY_LAST_STATION_ID, null)
        return if (!legacyLast.isNullOrBlank()) listOf(legacyLast) else emptyList()
    }

    fun saveUpdatedStations(stations: List<Station>, updatedAtMs: Long = System.currentTimeMillis()) {
        val root = JSONObject()
        for (station in stations) {
            val item = JSONObject().apply {
                put("streamUrl", station.streamUrl)
                put("epgId", station.epgId)
                put("epgUrl", station.epgUrl)
            }
            root.put(station.id, item)
        }
        prefs.edit()
            .putString(KEY_STREAM_OVERRIDES, root.toString())
            .putLong(KEY_LAST_UPDATED_MS, updatedAtMs)
            .apply()
    }

    fun refreshStreamsFromSource(): StreamUpdateResult {
        val current = getStations()
        val result = StreamUrlUpdater.fetchAndApply(current)
        saveUpdatedStations(result.stations)
        return result.copy(stations = orderByRecents(result.stations))
    }

    fun getLastUpdatedMs(): Long = prefs.getLong(KEY_LAST_UPDATED_MS, 0L)

    fun getLastStationId(): String {
        return prefs.getString(KEY_LAST_STATION_ID, null) ?: DefaultStations.all.first().id
    }

    fun setLastStationId(stationId: String) {
        prefs.edit().putString(KEY_LAST_STATION_ID, stationId).apply()
    }

    fun getVolume(): Float = prefs.getFloat(KEY_VOLUME, 0.85f).coerceIn(0f, 1f)

    fun setVolume(volume: Float) {
        prefs.edit().putFloat(KEY_VOLUME, volume.coerceIn(0f, 1f)).apply()
    }

    fun isMuted(): Boolean = prefs.getBoolean(KEY_MUTED, false)

    fun setMuted(muted: Boolean) {
        prefs.edit().putBoolean(KEY_MUTED, muted).apply()
    }

    fun getThemePreference(): ThemePreference {
        return when (prefs.getString(KEY_THEME, ThemePreference.SYSTEM.name)) {
            ThemePreference.LIGHT.name -> ThemePreference.LIGHT
            ThemePreference.DARK.name -> ThemePreference.DARK
            else -> ThemePreference.SYSTEM
        }
    }

    fun setThemePreference(pref: ThemePreference) {
        prefs.edit().putString(KEY_THEME, pref.name).apply()
    }

    private companion object {
        const val PREFS_NAME = "akashvani_malayalam_prefs"
        const val KEY_STREAM_OVERRIDES = "stream_overrides_json"
        const val KEY_LAST_UPDATED_MS = "last_updated_ms"
        const val KEY_LAST_STATION_ID = "last_station_id"
        const val KEY_RECENT_STATION_IDS = "recent_station_ids"
        const val KEY_VOLUME = "volume"
        const val KEY_MUTED = "muted"
        const val KEY_THEME = "theme_preference"
    }
}
