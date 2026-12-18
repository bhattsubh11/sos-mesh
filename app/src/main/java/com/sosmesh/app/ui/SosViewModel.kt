package com.sosmesh.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sosmesh.app.data.Contact
import com.sosmesh.app.data.ContactsRepository
import com.sosmesh.app.data.DeviceIdRepository
import com.sosmesh.app.location.FusedLocationProvider
import com.sosmesh.app.location.LocationFix
import com.sosmesh.app.location.LocationProvider
import com.sosmesh.app.packet.SosPacket
import com.sosmesh.app.packet.SosPacketFactory
import com.sosmesh.app.sms.AndroidSmsSender
import com.sosmesh.app.sms.SmsRetryPolicy
import com.sosmesh.app.sms.SmsSender
import com.sosmesh.app.util.SosMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

// Why the SOS cannot start.
enum class BlockReason { NO_CONTACTS, NO_SMS_PERMISSION }

// The messages that were not sent, kept so the phone's own Messages app can be asked to send them.
data class UnsentSms(val contacts: List<Contact>, val message: String)

// STATE MACHINE: the SOS is always in exactly ONE of these situations, and the screen just draws it.
//
//   Idle -> Countdown -> (Locating) -> Sending -> Done
//                            |           |  ^      ^
//                            +-> NoLocation+  |      |
//                                       some failed  |
//                                             v      |
//                                          Retrying -+  (all sent, attempts used up, or Stop)
sealed interface SosState {
    data object Idle : SosState
    data class Countdown(val secondsLeft: Int, val contactCount: Int) : SosState
    data object Locating : SosState                              // countdown over, GPS still searching
    data class NoLocation(val autoSendIn: Int) : SosState
    data object Sending : SosState

    // Some texts failed and we are about to send them again. Only the people in `unsent` are tried again.
    //  - attempt: the number of the NEXT try (2 = the first retry). maxAttempts counts the first send too.
    //  - secondsLeft: counts down to that try. 0 means the try is running right now, waiting for Android.
    //  - total: everyone who was meant to get the SOS, so the screen can say how many are already done.
    data class Retrying(
        val secondsLeft: Int,
        val attempt: Int,
        val maxAttempts: Int,
        val total: Int,
        val unsent: UnsentSms,
    ) : SosState {
        val tryingNow: Boolean get() = secondsLeft == 0
    }

    // "Done" means every send has an answer. Sent is NOT "delivered". unsent is null when all were sent.
    data class Done(val total: Int, val failed: Int, val unsent: UnsentSms? = null) : SosState
    data class Blocked(val reason: BlockReason) : SosState
}

// The things it needs are passed in ("injected"), so tests can pass fakes: no real GPS, no real SMS,
// and a retry policy with the same numbers the app uses unless a test wants different ones.
// The clock and the message-id source are injected too: "what time is it" and "a random number" are
// exactly the two things a test cannot predict, so a test hands in fixed ones.
class SosViewModel(
    private val repository: ContactsRepository,
    private val location: LocationProvider,
    private val sms: SmsSender,
    private val deviceIds: DeviceIdRepository,
    private val retryPolicy: SmsRetryPolicy = SmsRetryPolicy(),
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val newMessageId: () -> Int = { Random.nextInt() },
) : ViewModel() {

    private val _state = MutableStateFlow<SosState>(SosState.Idle)
    val state: StateFlow<SosState> = _state.asStateFlow()

    // The SOS as its 22 bytes, ready for Day 7 to send over Nearby. NOTHING sends it yet.
    // It is its own flow and not part of SosState on purpose: no screen draws it, and SosState changes
    // from Sending to Retrying mid-SOS, which would make the packet vanish while it is still needed.
    // null means "no packet": before the SOS reaches sending, or there was no location fix.
    // It belongs to the latest SOS: a new SOS or a cancel clears it, and a retry never makes a new one.
    private val _packet = MutableStateFlow<SosPacket?>(null)
    val packet: StateFlow<SosPacket?> = _packet.asStateFlow()

    // The ONE running SOS. A "Job" is a handle on a coroutine: cancelling it stops the countdown,
    // the GPS search and any messages not yet sent.
    private var job: Job? = null
    private var contacts: List<Contact> = emptyList()

    // The View passes the permission in, because checking it needs an Android Context.
    fun start(hasSmsPermission: Boolean) {
        if (job?.isActive == true) return // a panicked second tap must not send everything twice

        if (!hasSmsPermission) {
            _state.value = SosState.Blocked(BlockReason.NO_SMS_PERMISSION)
            return
        }

        _packet.value = null // a new SOS must not show the previous one's packet
        job = viewModelScope.launch {
            contacts = repository.getAll()
            if (contacts.isEmpty()) {
                _state.value = SosState.Blocked(BlockReason.NO_CONTACTS)
                return@launch
            }
            locateThenSend(countDownWhileLocating())
        }
    }

    // Stops everything. Messages already handed to Android cannot be taken back.
    fun cancel() {
        job?.cancel()
        _packet.value = null
        _state.value = SosState.Idle
    }

    // Both buttons of the "no location" screen. The state check ignores taps that arrive too late.
    fun retryLocation() {
        if (_state.value !is SosState.NoLocation) return
        job?.cancel() // stop the automatic 10 s send
        _state.value = SosState.Locating
        job = viewModelScope.launch { locateThenSend(findLocation()) }
    }

    fun sendWithoutLocation() {
        if (_state.value !is SosState.NoLocation) return
        job?.cancel()
        _state.value = SosState.Sending
        job = viewModelScope.launch { send(fix = null) }
    }

    // The Stop button (and Back) while retrying. It ends the AUTOMATIC retrying only: we do not go back to Idle,
    // because the person must still see who did not get the SOS, with the "Message <name>" buttons as the backup.
    // The state check ignores a tap that arrives just after the retrying ended by itself.
    //
    // One honest limit: a text already handed to Android when Stop is pressed cannot be taken back, and we
    // will not hear its answer. That contact is shown as "not confirmed", which is the truth.
    fun stopRetrying() {
        val retrying = _state.value as? SosState.Retrying ?: return
        job?.cancel() // stops the waiting AND any try that is waiting for Android's answer
        _state.value = result(retrying.total, retrying.unsent.contacts, retrying.unsent.message)
    }

    // Closes the result or "blocked" message. A running SOS (including retrying) is ended with cancel()
    // or stopRetrying(), never with this: so a stray tap cannot hide a screen that is still working.
    fun dismiss() {
        if (_state.value is SosState.Done || _state.value is SosState.Blocked) {
            _state.value = SosState.Idle
        }
    }

    // "async" runs the GPS search AT THE SAME TIME as the countdown, so those 5 seconds are not wasted.
    // Both live inside coroutineScope, so cancelling the SOS cancels both.
    private suspend fun countDownWhileLocating(): LocationFix? = coroutineScope {
        val search = async { findLocation() }
        for (secondsLeft in COUNTDOWN_SECONDS downTo 1) {
            _state.value = SosState.Countdown(secondsLeft, contacts.size)
            delay(1000) // waits without freezing the screen
        }
        if (!search.isCompleted) _state.value = SosState.Locating
        search.await()
    }

    private suspend fun findLocation(): LocationFix? =
        if (location.isLocationEnabled()) location.currentFix() else null

    private suspend fun locateThenSend(fix: LocationFix?) {
        if (fix == null) {
            // Give the user a chance to fix it, but never wait for them: they may be unable to tap.
            for (secondsLeft in NO_LOCATION_SECONDS downTo 1) {
                _state.value = SosState.NoLocation(secondsLeft)
                delay(1000)
            }
        }
        send(fix)
    }

    // The first send, then (if some failed) the automatic retries, all inside the ONE SOS job.
    // Why the same job: cancel() and the "second tap is ignored" check already work on it,
    // so retrying needs no new way to stop it and cannot start a second SOS by accident.
    private suspend fun send(fix: LocationFix?) {
        _state.value = SosState.Sending
        // Built ONCE. Every retry sends exactly this text, so a contact never gets two different messages.
        val message = SosMessage.build(fix)
        // Also built ONCE, before the first text goes out, so every attempt and (on Day 7) every nearby
        // phone sees the same messageId. It never changes while this SOS is being retried.
        _packet.value = buildPacket(fix)

        var unsent = sendTo(contacts, message)
        var attemptsMade = 1 // the first send counts
        while (retryPolicy.shouldRetry(attemptsMade, unsent.size)) {
            val attempt = attemptsMade + 1
            waitForNextTry(attempt, unsent, message)
            unsent = sendTo(unsent, message) // ONLY the people still waiting: nobody gets the SOS twice
            attemptsMade = attempt
        }
        _state.value = result(contacts.size, unsent, message)
    }

    // The packet is a BONUS next to the SMS, never a condition for it. So if anything goes wrong here
    // (the id cannot be read or saved because the phone's storage is full or broken, or the packet refuses
    // a value it cannot hold), we return null and the texts go out as usual.
    // A missing bonus is fine; a missing SOS text is not.
    private suspend fun buildPacket(fix: LocationFix?): SosPacket? {
        if (fix == null) return null // no fix, no packet: a "location not available" alert stays SMS-only
        return try {
            SosPacketFactory.fromFix(fix, deviceIds.getOrCreate(), clockMillis(), newMessageId())
        } catch (e: CancellationException) {
            throw e // NOT a failure: it is cancel() ending the SOS, and that must keep working
        } catch (e: Exception) {
            null
        }
    }

    // "async" sends to everyone AT ONCE: on a weak signal, one slow message must not delay the others.
    // Returns the people the phone did NOT confirm; the policy decides who counts as unsent.
    private suspend fun sendTo(recipients: List<Contact>, message: String): List<Contact> {
        val results = coroutineScope {
            recipients.map { async { it to sms.send(it.phone, message) } }.awaitAll()
        }
        return retryPolicy.stillUnsent(results)
    }

    // Counts down to the next try, one state per second, like the SOS countdown does.
    private suspend fun waitForNextTry(attempt: Int, unsent: List<Contact>, message: String) {
        // Built once, not every second: the list does not change while we wait.
        val waiting = UnsentSms(unsent, message)
        fun retryingIn(secondsLeft: Int) =
            SosState.Retrying(secondsLeft, attempt, retryPolicy.maxAttempts, contacts.size, waiting)

        for (secondsLeft in retryPolicy.delaySeconds downTo 1) {
            _state.value = retryingIn(secondsLeft)
            delay(1000)
        }
        // 0 = "trying now". We stay in Retrying (not Sending) so the Stop button stays on screen while
        // Android takes up to 30 s to answer. Otherwise Stop would vanish exactly when it is needed.
        _state.value = retryingIn(0)
    }

    // The ending of every SOS, whether the attempts ran out, all were sent, or the user pressed Stop.
    private fun result(total: Int, unsent: List<Contact>, message: String) = SosState.Done(
        total = total,
        failed = unsent.size,
        unsent = if (unsent.isEmpty()) null else UnsentSms(unsent, message),
    )

    companion object {
        const val COUNTDOWN_SECONDS = 5
        const val NO_LOCATION_SECONDS = 10

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY]!!
                SosViewModel(
                    ContactsRepository(app),
                    FusedLocationProvider(app),
                    AndroidSmsSender(app),
                    DeviceIdRepository(app),
                )
            }
        }
    }
}
