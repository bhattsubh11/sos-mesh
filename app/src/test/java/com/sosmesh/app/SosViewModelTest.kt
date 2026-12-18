package com.sosmesh.app

import com.sosmesh.app.data.Contact
import com.sosmesh.app.data.ContactsRepository
import com.sosmesh.app.location.LocationFix
import com.sosmesh.app.sms.SmsRetryPolicy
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
    var failEverything = false // like airplane mode: nobody can be reached
    var slowPhone: String? = null
    val slowAnswer = CompletableDeferred<Boolean>() // the test decides when the slow send finishes

    // A test can change failingPhone / failEverything between attempts, to pretend "the signal came back".
    override suspend fun send(phone: String, message: String): Boolean {
        sent += phone to message
        if (phone == slowPhone) return slowAnswer.await()
        return !failEverything && phone != failingPhone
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

    // The contacts as the repository stored them (they carry their generated ids, so we cannot rebuild them).
    private suspend fun stored(vararg phones: String) = repository.getAll().filter { it.phone in phones }

    // Writes the expected Retrying state in one line, so each test reads like a story.
    private fun retrying(
        secondsLeft: Int,
        attempt: Int,
        unsent: List<Contact>,
        message: String,
        maxAttempts: Int = 5,
    ) = SosState.Retrying(secondsLeft, attempt, maxAttempts, total = 2, unsent = UnsentSms(unsent, message))

    // Everything up to "the first send has failed for contact A": the starting point of most retry tests.
    private suspend fun TestScope.firstSendFailsForA() {
        addTwoContacts()
        sms.failingPhone = "11111"
        gps.answer.complete(fix)
        startSos()
        passSeconds(5)
    }

    private fun sentCount(phone: String) = sms.sent.count { it.first == phone }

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

        assertEquals(2, sms.sent.size) // the second contact was still texted
        // Since Day 5 a failure no longer ends in "Done" at once: the missed contact is retried.
        // Only the contact who was missed is kept (the Messages app buttons use the same list).
        assertEquals(retrying(30, attempt = 2, unsent = stored("11111"), message = SosMessage.build(fix)), vm.state.value)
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

    // ---------- Day 5: automatic retry ----------
    // Timeline used below (seconds on the fake clock): 0 SOS pressed, 5 first send, 35 second try, 65 third...

    @Test fun aFailedTextIsTriedAgainAfterThirtySeconds() = runTest(dispatcher) {
        firstSendFailsForA()
        val message = SosMessage.build(fix)
        val missed = stored("11111")
        assertEquals(retrying(30, attempt = 2, unsent = missed, message = message), vm.state.value)

        passSeconds(29)
        assertEquals(retrying(1, attempt = 2, unsent = missed, message = message), vm.state.value)
        assertEquals("too early", 2, sms.sent.size)

        sms.failingPhone = null // the signal came back
        passSeconds(1)

        assertEquals(3, sms.sent.size)
        assertEquals(SosState.Done(total = 2, failed = 0), vm.state.value)
    }

    @Test fun showsTheSecondsLeftCountingDown() = runTest(dispatcher) {
        firstSendFailsForA()

        for (expected in 30 downTo 1) {
            assertEquals(expected, (vm.state.value as SosState.Retrying).secondsLeft)
            passSeconds(1)
        }
        // The 30th second was the retry (it failed again), so the countdown starts over for attempt 3.
        assertEquals(30, (vm.state.value as SosState.Retrying).secondsLeft)
    }

    @Test fun retriesOnlyTheFailedContactsWithTheSameMessage() = runTest(dispatcher) {
        firstSendFailsForA()
        passSeconds(30)

        val message = SosMessage.build(fix)
        // Attempt 1 texted A and B; attempt 2 texted ONLY A, with the identical text.
        assertEquals(listOf("11111" to message, "22222" to message, "11111" to message), sms.sent)
    }

    @Test fun retriesEveryoneWhenEveryTextFailed() = runTest(dispatcher) {
        addTwoContacts()
        sms.failEverything = true // airplane mode
        gps.answer.complete(fix)
        startSos()
        passSeconds(5)

        assertEquals(retrying(30, attempt = 2, unsent = stored("11111", "22222"), message = SosMessage.build(fix)), vm.state.value)
        sms.failEverything = false
        passSeconds(30)

        assertEquals(4, sms.sent.size)
        assertEquals(SosState.Done(total = 2, failed = 0), vm.state.value)
    }

    @Test fun theAttemptNumberCountsUpAndTheAttemptsRunOut() = runTest(dispatcher) {
        firstSendFailsForA()

        for (attempt in 2..5) {
            assertEquals(attempt, (vm.state.value as SosState.Retrying).attempt)
            passSeconds(30)
        }

        // 5 attempts in total for A (the first send plus 4 retries); B was texted only once.
        assertEquals(5, sentCount("11111"))
        assertEquals(1, sentCount("22222"))
        val unsent = UnsentSms(stored("11111"), SosMessage.build(fix))
        assertEquals(SosState.Done(total = 2, failed = 1, unsent = unsent), vm.state.value)

        passSeconds(600) // a long wait: nothing more must happen
        assertEquals(6, sms.sent.size)
    }

    @Test fun stopsRetryingAsSoonAsEveryoneIsSent() = runTest(dispatcher) {
        firstSendFailsForA()
        passSeconds(30)          // attempt 2 fails as well
        sms.failingPhone = null
        passSeconds(30)          // attempt 3 works

        assertEquals(SosState.Done(total = 2, failed = 0), vm.state.value)
        passSeconds(600)
        assertEquals(3, sentCount("11111")) // no 4th try
    }

    @Test fun aRetryThatSucceedsForOneOfTwoUnsentKeepsTheOtherWaiting() = runTest(dispatcher) {
        addTwoContacts()
        sms.failEverything = true
        gps.answer.complete(fix)
        startSos()
        passSeconds(5)

        sms.failEverything = false
        sms.failingPhone = "22222" // A is reachable again, B is not
        passSeconds(30)

        assertEquals(retrying(30, attempt = 3, unsent = stored("22222"), message = SosMessage.build(fix)), vm.state.value)
    }

    @Test fun theStopActionEndsRetryingWhileWaitingAndKeepsTheUnsentList() = runTest(dispatcher) {
        firstSendFailsForA()
        passSeconds(12)

        vm.stopRetrying()

        val unsent = UnsentSms(stored("11111"), SosMessage.build(fix))
        val expected = SosState.Done(total = 2, failed = 1, unsent = unsent) // the screen with the Message buttons
        assertEquals(expected, vm.state.value)
        passSeconds(600)
        assertEquals("nothing may be sent after Stop", 2, sms.sent.size)
        assertEquals(expected, vm.state.value)
    }

    @Test fun theStopActionAlsoWorksWhileATryIsWaitingForAndroid() = runTest(dispatcher) {
        firstSendFailsForA()
        sms.failingPhone = null
        sms.slowPhone = "11111" // the next try gets no answer from Android yet
        passSeconds(30)

        val retryingNow = vm.state.value as SosState.Retrying
        assertTrue("the Stop button must stay available", retryingNow.tryingNow)
        assertEquals(3, sms.sent.size)

        vm.stopRetrying()
        sms.slowAnswer.complete(true) // a late answer must not change the screen any more
        passSeconds(600)

        val unsent = UnsentSms(stored("11111"), SosMessage.build(fix))
        assertEquals(SosState.Done(total = 2, failed = 1, unsent = unsent), vm.state.value)
        assertEquals(3, sms.sent.size)
    }

    @Test fun stopDoesNothingWhenNothingIsRetrying() = runTest(dispatcher) {
        vm.stopRetrying()
        assertEquals(SosState.Idle, vm.state.value)

        addTwoContacts()
        gps.answer.complete(fix)
        startSos()
        passSeconds(2)
        vm.stopRetrying() // a stray tap during the countdown

        assertEquals(SosState.Countdown(3, contactCount = 2), vm.state.value)
        passSeconds(3)
        assertEquals(2, sms.sent.size) // the SOS still went out
    }

    @Test fun cancelStillEndsEverythingWhileRetrying() = runTest(dispatcher) {
        firstSendFailsForA()
        passSeconds(10)

        vm.cancel()
        passSeconds(600)

        assertEquals(SosState.Idle, vm.state.value)
        assertEquals(2, sms.sent.size)
    }

    @Test fun dismissIsIgnoredWhileRetrying() = runTest(dispatcher) {
        firstSendFailsForA()

        vm.dismiss()

        assertTrue(vm.state.value is SosState.Retrying)
    }

    @Test fun aSecondSosTapWhileRetryingChangesNothing() = runTest(dispatcher) {
        firstSendFailsForA()
        passSeconds(10)

        startSos()

        assertEquals(20, (vm.state.value as SosState.Retrying).secondsLeft) // not restarted
        assertEquals(2, sms.sent.size)
    }

    @Test fun afterStoppingANewSosCanStart() = runTest(dispatcher) {
        firstSendFailsForA()
        vm.stopRetrying()
        vm.dismiss()
        assertEquals(SosState.Idle, vm.state.value)

        startSos()

        assertEquals(SosState.Countdown(5, contactCount = 2), vm.state.value)
    }

    @Test fun retriesAlsoWorkWhenTheSosWentOutWithoutLocation() = runTest(dispatcher) {
        addTwoContacts()
        sms.failingPhone = "11111"
        gps.answer.complete(null)
        startSos()
        passSeconds(5)
        vm.sendWithoutLocation()
        runCurrent()

        assertEquals(retrying(30, attempt = 2, unsent = stored("11111"), message = SosMessage.build(null)), vm.state.value)
        passSeconds(30)
        assertEquals(SosMessage.build(null), sms.sent.last().second)
    }

    @Test fun usesTheRetryNumbersItWasGiven() = runTest(dispatcher) {
        vm = SosViewModel(repository, gps, sms, SmsRetryPolicy(delaySeconds = 10, maxAttempts = 2))
        firstSendFailsForA()

        val message = SosMessage.build(fix)
        assertEquals(retrying(10, attempt = 2, unsent = stored("11111"), message = message, maxAttempts = 2), vm.state.value)
        passSeconds(10)

        // 2 attempts in total, so after the second one it ends instead of waiting again.
        assertEquals(SosState.Done(total = 2, failed = 1, unsent = UnsentSms(stored("11111"), message)), vm.state.value)
        assertEquals(2, sentCount("11111"))
    }

    @Test fun withOnlyOneAttemptAllowedAFailureGoesStraightToTheResult() = runTest(dispatcher) {
        vm = SosViewModel(repository, gps, sms, SmsRetryPolicy(maxAttempts = 1))
        firstSendFailsForA()

        val unsent = UnsentSms(stored("11111"), SosMessage.build(fix))
        assertEquals(SosState.Done(total = 2, failed = 1, unsent = unsent), vm.state.value)
    }
}
