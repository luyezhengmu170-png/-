package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.soraDataStore by preferencesDataStore(name = "sora_home_prefs")

class PreferencesStore(private val context: Context) {
    private val keyLocationDisclosureAccepted = booleanPreferencesKey("location_disclosure_accepted")
    private val keyBackgroundSharingActive = booleanPreferencesKey("background_sharing_active")

    val locationDisclosureAccepted: Flow<Boolean> =
        context.soraDataStore.data.map { prefs -> prefs[keyLocationDisclosureAccepted] ?: false }

    val backgroundSharingActive: Flow<Boolean> =
        context.soraDataStore.data.map { prefs -> prefs[keyBackgroundSharingActive] ?: false }

    suspend fun setLocationDisclosureAccepted(accepted: Boolean) {
        context.soraDataStore.edit { prefs -> prefs[keyLocationDisclosureAccepted] = accepted }
    }

    suspend fun setBackgroundSharingActive(active: Boolean) {
        context.soraDataStore.edit { prefs -> prefs[keyBackgroundSharingActive] = active }
    }
}
