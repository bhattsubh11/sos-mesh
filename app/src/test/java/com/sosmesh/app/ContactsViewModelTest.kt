package com.sosmesh.app

import com.sosmesh.app.data.ContactsRepository
import com.sosmesh.app.ui.ContactsViewModel
import com.sosmesh.app.util.ContactError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// ViewModels launch work on Android's "Main" thread, which does not exist in a PC test.
// setMain swaps in a test dispatcher that runs coroutines immediately, so tests stay simple and deterministic.
@OptIn(ExperimentalCoroutinesApi::class)
class ContactsViewModelTest {

    private lateinit var vm: ContactsViewModel

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = ContactsViewModel(ContactsRepository(FakeDataStore()))
    }

    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun startsEmpty() {
        assertTrue(vm.uiState.value.contacts.isEmpty())
        assertNull(vm.uiState.value.importError)
    }

    @Test fun pickedContactIsSavedWithNormalizedNumber() {
        vm.onContactPicked("  Anita Sharma ", "+91 98765-43210")

        val saved = vm.uiState.value.contacts.single()
        assertEquals("Anita Sharma", saved.name)       // trimmed
        assertEquals("+919876543210", saved.phone)     // cleaned for SmsManager
        assertNull(vm.uiState.value.importError)
    }

    @Test fun pickedContactWithoutNameUsesTheNumberAsName() {
        vm.onContactPicked("  ", "9876543210")
        assertEquals("9876543210", vm.uiState.value.contacts.single().name)
    }

    @Test fun invalidNumberIsRefusedWithAnError() {
        vm.onContactPicked("Odd entry", "abc")

        assertTrue(vm.uiState.value.contacts.isEmpty())
        assertEquals(ContactError.PHONE_INVALID, vm.uiState.value.importError)
    }

    @Test fun sameNumberInDifferentFormatIsRefusedAsDuplicate() {
        vm.onContactPicked("Mum", "98765 43210")
        vm.onContactPicked("Mummy", "(98765) 43210") // same digits, different format

        assertEquals(1, vm.uiState.value.contacts.size)
        assertEquals(ContactError.PHONE_DUPLICATE, vm.uiState.value.importError)
    }

    @Test fun aSuccessfulImportClearsTheOldError() {
        vm.onContactPicked("Odd entry", "abc")
        vm.onContactPicked("Anita", "9876543210")

        assertNull(vm.uiState.value.importError)
        assertEquals(1, vm.uiState.value.contacts.size)
    }

    @Test fun dismissClearsTheError() {
        vm.onContactPicked("Odd entry", "abc")
        vm.dismissImportError()
        assertNull(vm.uiState.value.importError)
    }

    @Test fun removeDeletesOnlyThatContact() {
        vm.onContactPicked("A", "11111")
        vm.onContactPicked("B", "22222")
        val a = vm.uiState.value.contacts.first { it.name == "A" }

        vm.removeContact(a.id)

        assertEquals(listOf("B"), vm.uiState.value.contacts.map { it.name })
    }
}
