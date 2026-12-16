package com.sosmesh.app

import com.sosmesh.app.data.Contact
import com.sosmesh.app.data.ContactsJson
import com.sosmesh.app.data.ContactsRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ContactsRepositoryTest {

    private lateinit var repo: ContactsRepository

    @Before fun setUp() {
        repo = ContactsRepository(FakeDataStore())
    }

    @Test fun startsEmpty() = runBlocking {
        assertTrue(repo.getAll().isEmpty())
    }

    @Test fun addThenReadBack() = runBlocking {
        val mum = Contact(name = "Mum", phone = "+91 98765 43210")
        repo.add(mum)
        assertEquals(listOf(mum), repo.getAll())
    }

    @Test fun removeOnlyDeletesThatContact() = runBlocking {
        val a = Contact(name = "A", phone = "111")
        val b = Contact(name = "B", phone = "222")
        repo.add(a); repo.add(b)
        repo.remove(a.id)
        assertEquals(listOf(b), repo.getAll())
    }

    @Test fun sameNameDifferentIdsAreSeparate() = runBlocking {
        val x = Contact(name = "Sam", phone = "111")
        val y = Contact(name = "Sam", phone = "222")
        repo.add(x); repo.add(y)
        repo.remove(x.id)
        assertEquals(listOf(y), repo.getAll())
    }

    @Test fun jsonSurvivesQuotesCommasAndUnicode() {
        val tricky = listOf(Contact(name = "O'Neil, \"Jo\" Ünï 妈妈", phone = "+44 (0)20"))
        assertEquals(tricky, ContactsJson.decode(ContactsJson.encode(tricky)))
    }

    @Test fun corruptedJsonGivesEmptyListNotCrash() {
        assertTrue(ContactsJson.decode("{not json").isEmpty())
        assertTrue(ContactsJson.decode(null).isEmpty())
    }
}
