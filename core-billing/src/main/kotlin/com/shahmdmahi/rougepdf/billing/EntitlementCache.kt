package com.shahmdmahi.rougepdf.billing

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.billingDataStore: DataStore<Preferences> by preferencesDataStore(name = "rougepdf_billing")

/** Persists the last verified ad-free state for instant ad-free launches while offline or reconciling. */
class EntitlementCache(
    private val context: Context,
) {
    private val keyAdFree = booleanPreferencesKey("ad_free_cached")

    suspend fun readCachedAdFree(): Boolean? {
        val prefs = context.billingDataStore.data.first()
        return if (prefs.contains(keyAdFree)) prefs[keyAdFree] else null
    }

    suspend fun writeCachedAdFree(adFree: Boolean) {
        context.billingDataStore.edit { prefs ->
            prefs[keyAdFree] = adFree
        }
    }
}
