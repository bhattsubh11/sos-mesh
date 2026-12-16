package com.sosmesh.app.ui

import com.sosmesh.app.data.Contact
import com.sosmesh.app.util.ContactError

// Everything the Contacts screen needs to draw itself, in ONE immutable object.
// The screen never decides anything: given this state, it just draws. That is what makes it easy to test and preview.
data class ContactsUiState(
    val contacts: List<Contact> = emptyList(),
    val isLoaded: Boolean = false, // becomes true once storage has been read, so we do not flash "no contacts"
    // Why the last import was refused (bad number, already saved). null = nothing to show.
    val importError: ContactError? = null,
)
