package com.sosmesh.app

import com.sosmesh.app.data.Contact
import com.sosmesh.app.data.ContactsRepository
import com.sosmesh.app.location.LocationFix
import com.sosmesh.app.sms.SmsSender
import com.sosmesh.app.ui.BlockReason
import com.sosmesh.app.ui.SosState
import com.sosmesh.app.ui.SosViewModel
import com.sosmesh.app.ui.UnsentSms
import com.sosmesh.app.util.SosMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Writes down what WOULD have been sent. Nothing leaves the PC.
private class FakeSmsSender : SmsSender {
    val sent = mutableListOf<Pair<String, String>>() // phone to message
    var failingPhone: String? = null
    var slowPhone: String? = null
    val slowAnswer = CompletableDeferred<Boolean>() // the test decides when the slow send finishes

    override suspend fun send(phone: String, message: String): Boolean {
        sent += phone to message
        if (phone == slowPhone) return slowAnswer.await()
        return phone != failingPhone
    }
}

// VIRTUAL TIME: StandardTestDispatcher has a pretend clock. advanceTimeBy(5000) jumps 5 seconds
// instantly, so countdown tests are fast and always give the same result.
@OptIn(ExperimentalCoroutinesApi::class)
class SosViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = ContactsRepository(FakeDataStore())
    private val gps = FakeLocationProvider()
    private val sms = FakeSmsSender()
    private val fix = LocationFix(22.5, 88.3, 12f)
    private lateinit var vm: SosViewModel

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        vm = SosViewModel(repository, gps, sms)
    }

    @After fun tearDown() { Dispatchers.resetMain() }

    private suspend fun addTwoContacts() {
        repository.add(Contact("A", "11111"))
        repository.add(Contact("B", "22222"))
    }

    private fun TestScope.startSos() {
        vm.start(hasSmsPermission = true)
        runCurrent() // run what is due now, without moving the clock
    }

    private fun TestScope.passSeconds(seconds: Int) {
        advanceTimeBy(seconds * 1000L)
        runCurrent()
    }

    @Test fun countsDownFromFiveToOne() = runTest(dispatcher) {
        addTwoContacts()
        startSos()

        for (expected in 5 downTo 1) {
            assertEquals(SosState.Countdown(expected, contactCount = 2), vm.state.value)
            passSeconds(1)
        }
    }

    @Test fun sendsTheLocationToEveryContactAfterTheCountdown() = runTest(dispatcher) {
        addTwoContacts()
        gps.answer.complete(fix)
        startSos()
        passSeconds(4)
        assertTrue("sent too early", sms.sent.isEmpty())

        passSeconds(1)

        val message = SosMessage.build(fix)
        assertEquals(listOf("11111" to message, "22222" to message), sms.sent)
        assertEquals(SosState.Done(total = 2, failed = 0), vm.state.value)
    }

    @Test fun cancelDuringTheCountdownSendsNothing() = runTest(dispatcher) {
        addTwoContacts()
        gps.answer.complete(fix)
        startSos()
        passSeconds(2)

        vm.cancel()
        passSeconds(60)

        assertTrue(sms.sent.isEmpty())
        assertEquals(SosState.Idle, vm.state.value)
    }

    @Test fun aSecondTapIsIgnored() = runTest(dispatcher) {
        addTwoContacts()
        gps.answer.complete(fix)
        startSos()
        passSeconds(2)

        startSos()
        assertEquals(SosState.Countdown(3, contactCount = 2), vm.state.value) // not restarted
        passSeconds(10)

        assertEquals(2, sms.sent.size) // once per contact
    }

    @Test fun withoutContactsThereIsNoCountdown() = runTest(dispatcher) {
        startSos()
        assertEquals(SosState.Blocked(BlockReason.NO_CONTACTS), vm.state.value)
    }

    @Test fun withoutSmsPermissionNothingStarts() = runTest(dispatcher) {
        addTwoContacts()
        vm.start(hasSmsPermission = false)
        passSeconds(60)

        assertEquals(SosState.Blocked(BlockReason.NO_SMS_PERMISSION), vm.state.value)
        assertTrue(sms.sent.isEmpty())
    }

    @Test fun waitsForASlowGps() = runTest(dispatcher) {
        addTwoContacts()
        startSos()
        passSeconds(5)
        assertEquals(SosState.Locating, vm.state.value)
        assertTrue(sms.sent.isEmpty())

        gps.answer.complete(fix)
        runCurrent()

        assertEquals(SosMessage.build(fix), sms.sent.first().second)
    }

    @Test fun withNoFixItSendsByItselfAfterTenSeconds() = runTest(dispatcher) {
        addTwoContacts()
        gps.answer.complete(null)
        startSos()
        passSeconds(5)
        assertEquals(SosState.NoLocation(autoSendIn = 10), vm.state.value)
        passSeconds(9)
        assertEquals(SosState.NoLocation(autoSendIn = 1), vm.state.value)
        assertTrue(sms.sent.isEmpty())

        passSeconds(1)

        assertEquals(SosMessage.build(null), sms.sent.first().second)
        assertEquals(SosState.Done(total = 2, failed = 0), vm.state.value)
    }

    @Test fun phoneLocationOffAlsoShowsNoLocation() = runTest(dispatcher) {
        addTwoContacts()
        gps.enabled = false
        startSos()
        passSeconds(5)

        assertEquals(SosState.NoLocation(autoSendIn = 10), vm.state.value)
    }

    @Test fun tryAgainCanFindTheLocation() = runTest(dispatcher) {
        addTwoContacts()
        gps.answer.complete(null)
        startSos()
        passSeconds(5)

        gps.answer = CompletableDeferred(fix) // the signal came back
        vm.retryLocation()
        passSeconds(60)                       // the old 10 s timer must not send a second time

        assertEquals(2, sms.sent.size)
        assertEquals(SosMessage.build(fix), sms.sent.first().second)
    }

    @Test fun sendWithoutLocationSendsAtOnceAndOnlyOnce() = runTest(dispatcher) {
        addTwoContacts()
        gps.answer.complete(null)
        startSos()
        passSeconds(5)

        vm.sendWithoutLocation()
        vm.sendWithoutLocation() // double tap
        runCurrent()
        assertEquals(2, sms.sent.size)

        passSeconds(60)
        assertEquals(2, sms.sent.size)
    }

    @Test fun oneFailedMessageDoesNotStopTheOthers() = runTest(dispatcher) {
        addTwoContacts()
        sms.failingPhone = "11111"
        gps.answer.complete(fix)
        startSos()
        passSeconds(5)

        assertEquals(2, sms.sent.size)
        // The contact who was missed is kept, so the Messages app can be asked to send to them.
        val missed = repository.getAll().filter { it.phone == "11111" }
        val unsent = UnsentSms(missed, SosMessage.build(fix))
        assertEquals(SosState.Done(total = 2, failed = 1, unsent = unsent), vm.state.value)
    }

    @Test fun aSlowMessageDoesNotHoldBackTheOthers() = runTest(dispatcher) {
        addTwoContacts()
        sms.slowPhone = "11111"
        gps.answer.complete(fix)
        startSos()
        passSeconds(5)

        assertEquals(2, sms.sent.size)                  // the second did not wait for the first
        assertEquals(SosState.Sending, vm.state.value)  // but the result waits for every answer

        sms.slowAnswer.complete(true)
        runCurrent()
        assertEquals(SosState.Done(total = 2, failed = 0), vm.state.value)
    }

    @Test fun afterDismissingTheResultANewSosCanStart() = runTest(dispatcher) {
        addTwoContacts()
        gps.answer.complete(fix)
        startSos()
        passSeconds(5)

        vm.dismiss()
        assertEquals(SosState.Idle, vm.state.value)
        startSos()

        assertEquals(SosState.Countdown(5, contactCount = 2), vm.state.value)
    }
}
