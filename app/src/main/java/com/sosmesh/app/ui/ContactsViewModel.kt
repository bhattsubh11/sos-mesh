package com.sosmesh.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sosmesh.app.data.Contact
import com.sosmesh.app.data.ContactsRepository
import com.sosmesh.app.util.ContactError
import com.sosmesh.app.util.ContactValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// VIEWMODEL: the middle layer.
//  - Holds the screen's state (survives screen rotation, unlike plain Compose state).
//  - Receives user actions from the View (importing a picked contact, tapping Remove).
//  - Applies the rules (validation) and asks the Repository to save.
// It knows NOTHING about Compose or Android widgets, so it can be tested on the PC.
class ContactsViewModel(private val repository: ContactsRepository) : ViewModel() {

    // Private MUTABLE state that only this class can change; public READ-ONLY view for the screen.
    // Why: one-way data flow. State goes down to the View, actions go up. The View can never edit state directly.
    private val _uiState = MutableStateFlow(ContactsUiState())
    val uiState: StateFlow<ContactsUiState> = _uiState.asStateFlow()

    init {
        // Keep the list in sync with storage. viewModelScope is cancelled automatically when the
        // ViewModel dies, so this collector never leaks.
        viewModelScope.launch {
            repository.contacts.collect { saved ->
                _uiState.update { it.copy(contacts = saved, isLoaded = true) }
            }
        }
    }

    // The ONLY way to add a contact: the View calls this after the user picked someone in Android's
    // contact picker. Numbers come from the address book, so there is no typing to get wrong, but
    // address books can still hold odd entries, so we validate before saving.
    fun onContactPicked(name: String, phone: String) {
        val cleanPhone = ContactValidator.normalizePhone(phone)
        val error = ContactValidator.validatePhone(phone)
            ?: if (_uiState.value.contacts.any { it.phone == cleanPhone }) ContactError.PHONE_DUPLICATE else null

        if (error != null) {
            _uiState.update { it.copy(importError = error) }
            return // refuse: show why, save nothing
        }

        // Some address-book entries have no name. Showing the number is better than a blank row.
        val shownName = name.trim().ifEmpty { cleanPhone }
        _uiState.update { it.copy(importError = null) }
        // The new contact itself arrives in the list through the Flow collected in init{}.
        viewModelScope.launch { repository.add(Contact(name = shownName, phone = cleanPhone)) }
    }

    // The View calls this when the user dismisses the error message.
    fun dismissImportError() = _uiState.update { it.copy(importError = null) }

    fun removeContact(contactId: String) {
        viewModelScope.launch { repository.remove(contactId) }
    }

    companion object {
        // Android creates ViewModels for us, but it can't know how to build one that needs a Repository.
        // This factory tells it how. (Later we can replace this with dependency injection.)
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY]!!
                ContactsViewModel(ContactsRepository(app))
            }
        }
    }
}
