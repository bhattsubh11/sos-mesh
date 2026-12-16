package com.sosmesh.app

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

// A tiny in-memory stand-in for DataStore, shared by the Repository and ViewModel tests.
// Why: the Repository takes a DataStore in its constructor, so tests can hand it this fake and run
// quickly on the PC with no files. (The real file-based DataStore fails to rename temp files on Windows.)
class FakeDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    override val data: Flow<Preferences> = state
    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
        val new = transform(state.value)
        state.value = new
        return new
    }
}
