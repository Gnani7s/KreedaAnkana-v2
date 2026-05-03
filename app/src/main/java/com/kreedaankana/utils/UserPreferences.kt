package com.kreedaankana.utils

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kreeda_prefs")

@Singleton
class UserPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val store = context.dataStore

    companion object {
        val KEY_TEAM_IDS      = stringPreferencesKey("team_ids")      // comma-separated list of registered team IDs
        val KEY_ACTIVE_TEAM_ID= stringPreferencesKey("team_id")       // currently active team
        val KEY_TEAM_NAME     = stringPreferencesKey("team_name")
        val KEY_CAPTAIN_NAME  = stringPreferencesKey("captain_name")
        val KEY_CAPTAIN_PHONE = stringPreferencesKey("captain_phone")
        val KEY_VILLAGE       = stringPreferencesKey("village")
        val KEY_SPORT         = stringPreferencesKey("sport")
        val KEY_IS_REGISTERED = booleanPreferencesKey("is_registered")
    }

    val isRegistered: Flow<Boolean> = store.data.map { it[KEY_IS_REGISTERED] ?: false }
    val teamId:       Flow<String>  = store.data.map { it[KEY_ACTIVE_TEAM_ID] ?: "" }
    val teamName:     Flow<String>  = store.data.map { it[KEY_TEAM_NAME]     ?: "" }
    val captainName:  Flow<String>  = store.data.map { it[KEY_CAPTAIN_NAME]  ?: "" }
    val village:      Flow<String>  = store.data.map { it[KEY_VILLAGE]       ?: "" }
    val sport:        Flow<String>  = store.data.map { it[KEY_SPORT]         ?: "" }

    /** All team IDs registered on this device */
    val allTeamIds: Flow<List<String>> = store.data.map { prefs ->
        prefs[KEY_TEAM_IDS]?.split(",")?.filter { it.isNotEmpty() } ?: emptyList()
    }

    suspend fun saveTeam(
        teamId: String, teamName: String,
        captainName: String, captainPhone: String,
        village: String, sport: String
    ) {
        store.edit { prefs ->
            // Append to known team IDs list
            val existing = prefs[KEY_TEAM_IDS]?.split(",")?.filter { it.isNotEmpty() }?.toMutableList() ?: mutableListOf()
            if (!existing.contains(teamId)) existing.add(teamId)
            prefs[KEY_TEAM_IDS]      = existing.joinToString(",")

            prefs[KEY_ACTIVE_TEAM_ID]= teamId
            prefs[KEY_TEAM_NAME]     = teamName
            prefs[KEY_CAPTAIN_NAME]  = captainName
            prefs[KEY_CAPTAIN_PHONE] = captainPhone
            prefs[KEY_VILLAGE]       = village
            prefs[KEY_SPORT]         = sport
            prefs[KEY_IS_REGISTERED] = true
        }
    }

    /** Switch active team without logging out */
    suspend fun switchTeam(
        teamId: String, teamName: String,
        captainName: String, captainPhone: String,
        village: String, sport: String
    ) {
        store.edit { prefs ->
            prefs[KEY_ACTIVE_TEAM_ID]= teamId
            prefs[KEY_TEAM_NAME]     = teamName
            prefs[KEY_CAPTAIN_NAME]  = captainName
            prefs[KEY_CAPTAIN_PHONE] = captainPhone
            prefs[KEY_VILLAGE]       = village
            prefs[KEY_SPORT]         = sport
        }
    }

    /** Full logout — clears all data */
    suspend fun clear() {
        store.edit { it.clear() }
    }
}
