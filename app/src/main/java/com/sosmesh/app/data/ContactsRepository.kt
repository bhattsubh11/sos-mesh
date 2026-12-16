package com.sosmesh.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// The app-wide DataStore file named "contacts" (stored privately inside the app's own storage).
// "by preferencesDataStore" guarantees only ONE instance exists per file, which DataStore requires.
private val Context.contactsDataStore: DataStore<Preferences> by preferencesDataStore(name = "contacts")

// REPOSITORY: the only class that knows HOW contacts are stored.
// The ViewModel (next cycle) asks this class for contacts and never sees DataStore.
// That means we could swap DataStore for a database later without touching any UI code.
class ContactsRepository(private val dataStore: DataStore<Preferences>) {

    // Convenience for the app: build the repository from a Context.
    constructor(context: Context) : this(context.applicationContext.contactsDataStore)

    // A Flow is a stream of values: it emits the current list now, and a NEW list every time storage changes.
    // The UI will just watch it and never needs to "refresh" manually.
    val contacts: Flow<List<Contact>> = dataStore.data.map { prefs ->
        ContactsJson.decode(prefs[KEY_CONTACTS])
    }

    // "suspend" = may take time (disk), so it must run inside a coroutine and will not freeze the screen.
    // dataStore.edit is transactional: reads the latest data, changes it, writes it, safely.
    suspend fun add(contact: Contact) {
        dataStore.edit { prefs ->
            val current = ContactsJson.decode(prefs[KEY_CONTACTS])
            prefs[KEY_CONTACTS] = ContactsJson.encode(current + contact)
        }
    }

    suspend fun remove(contactId: String) {
        dataStore.edit { prefs ->
            val current = ContactsJson.decode(prefs[KEY_CONTACTS])
            prefs[KEY_CONTACTS] = ContactsJson.encode(current.filterNot { it.id == contactId })
        }
    }

    // One-shot read, handy later for the SOS sender ("who do I text right now?").
    suspend fun getAll(): List<Contact> = contacts.first()

    private companion object {
        val KEY_CONTACTS = stringPreferencesKey("contacts_json")
    }
}
