package com.sosmesh.app.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone

// What we take from the phone's address book: just a name and one number, nothing else.
data class PickedContact(val name: String, val phone: String)

// One job: turn the "address" (Uri) of a contact the user just picked into a name + number.
// This is the ONLY file that knows about ContactsContract, so the rest of the app never touches
// Android's address-book internals (same idea as ContactsRepository hiding DataStore).
//
// PERMISSIONS: no READ_CONTACTS needed. When the user taps a person in Android's own picker screen,
// Android gives our app a temporary read grant for THAT ONE contact's Uri, and only for now.
// So we cannot see anyone else in the address book. That is good privacy for a safety app.
class PhoneContactReader(private val contentResolver: ContentResolver) {

    // Returns null if nothing could be read (the caller then simply does nothing).
    fun read(uri: Uri): PickedContact? {
        val columns = arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER) // ask only for what we need

        // A ContentResolver is Android's way of querying another app's data with a Uri, like a tiny
        // database query. The result is a Cursor: a pointer that moves over the result rows.
        return try {
            // "use" closes the Cursor for us even if something fails (an open Cursor leaks memory).
            contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null // no row: nothing to import

                val nameIndex = cursor.getColumnIndexOrThrow(Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndexOrThrow(Phone.NUMBER)
                val number = cursor.getString(numberIndex)?.trim().orEmpty()
                if (number.isEmpty()) return@use null

                // Some contacts have no name saved. Leave it blank here; the ViewModel decides the fallback,
                // because "what to show" is a rule, not a data-reading job.
                PickedContact(name = cursor.getString(nameIndex)?.trim().orEmpty(), phone = number)
            }
        } catch (e: SecurityException) {
            null // the temporary grant is missing or expired: treat as "nothing picked"
        }
    }
}
