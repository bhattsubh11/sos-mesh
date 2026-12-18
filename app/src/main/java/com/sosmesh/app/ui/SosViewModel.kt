package com.sosmesh.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sosmesh.app.data.Contact
import com.sosmesh.app.data.ContactsRepository
import com.sosmesh.app.location.FusedLocationProvider
import com.sosmesh.app.location.LocationFix
import com.sosmesh.app.location.LocationProvider
import com.sosmesh.app.sms.AndroidSmsSender
import com.sosmesh.app.sms.SmsSender
import com.sosmesh.app.util.SosMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// Why the SOS cannot start.
enum class BlockReason { NO_CONTACTS, NO_SMS_PERMISSION }

// The messages that were not sent, kept so the phone's own Messages app can be asked to send them.
data class UnsentSms(val contacts: List<Contact>, val message: String)

// STATE MACHINE: the SOS is always in exactly ONE of these situations, and the screen just draws it.
//
//   Idle -> Countdown -> (Locating) -> Sending -> Done
//                            |             ^
//                            +-> NoLocation+
sealed interface SosState {
    data object Idle : SosState
    data class Countdown(val secondsLeft: Int, val contactCount: Int) : SosState
    data object Locating : SosState                              // countdown over, GPS still searching
    data class NoLocation(val autoSendIn: Int) : SosState
    data object Sending : SosState
    // "Done" means every send has an answer. Sent is NOT "delivered". unsent is null when all were sent.
    data class Done(val total: Int, val failed: Int, val unsent: UnsentSms? = null) : SosState
    data class Blocked(val reason: BlockReason) : SosState
}

// The three things it needs are passed in ("injected"), so tests can pass fakes: no real GPS, no real SMS.
class SosViewModel(
    private val repository: ContactsRepository,
    private val location: LocationProvider,
    private val sms: SmsSender,
) : ViewModel() {

    private val _state = MutableStateFlow<SosState>(SosState.Idle)
    val state: StateFlow<SosState> = _state.asStateFlow()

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

    // Closes the result or "blocked" message. A running SOS can only be stopped with cancel().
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

    private suspend fun send(fix: LocationFix?) {
        _state.value = SosState.Sending
        val message = SosMessage.build(fix)
        // "async" sends to everyone AT ONCE: on a weak signal, one slow message must not delay the others.
        val results = coroutineScope {
            contacts.map { async { it to sms.send(it.phone, message) } }.awaitAll()
        }
        val notSent = results.filterNot { (_, sent) -> sent }.map { (contact, _) -> contact }
        _state.value = SosState.Done(
            total = contacts.size,
            failed = notSent.size,
            unsent = if (notSent.isEmpty()) null else UnsentSms(notSent, message),
        )
    }

    companion object {
        const val COUNTDOWN_SECONDS = 5
        const val NO_LOCATION_SECONDS = 10

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY]!!
                SosViewModel(ContactsRepository(app), FusedLocationProvider(app), AndroidSmsSender(app))
            }
        }
    }
}
