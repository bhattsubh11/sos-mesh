package com.sosmesh.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlin.random.Random

// Its own small file ("device"), not the contacts file: the contact list and the phone's identity
// have nothing to do with each other, and a bug in one must not be able to damage the other.
private val Context.deviceDataStore: DataStore<Preferences> by preferencesDataStore(name = "device")

// REPOSITORY: the random id that tells packets from THIS phone apart from packets sent by other phones.
//
// It is made once, the first time it is needed, and then kept forever (until the app's data is cleared).
// It is random on purpose, NOT the phone number or anything else personal: it will be sent through the
// air, where anyone nearby can read it. (A permanent id does let a listener recognise "the same phone
// again". We accept that for the demo and write it down in SECURITY.md.)
//
// `newId` is a constructor parameter so a test can make the "random" id predictable.
class DeviceIdRepository(
    private val dataStore: DataStore<Preferences>,
    private val newId: () -> Int = { Random.nextInt() },
) {
    constructor(context: Context) : this(context.applicationContext.deviceDataStore)

    // "Look, and create if missing" happens inside ONE edit. DataStore runs edits one after another,
    // so two callers at the same moment cannot both see "missing" and each invent a different id.
    suspend fun getOrCreate(): Int {
        var id = 0
        dataStore.edit { prefs ->
            val stored = prefs[KEY_SENDER_ID]
            if (stored != null) {
                id = stored
            } else {
                id = newId()
                prefs[KEY_SENDER_ID] = id
            }
        }
        return id
    }

    private companion object {
        val KEY_SENDER_ID = intPreferencesKey("sender_id")
    }
}
