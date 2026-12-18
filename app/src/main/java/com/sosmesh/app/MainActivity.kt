package com.sosmesh.app

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.LaunchedEffect
import com.sosmesh.app.util.Permissions
import com.sosmesh.app.ui.CountdownScreen
import com.sosmesh.app.ui.NoLocationScreen
import com.sosmesh.app.ui.SendingScreen
import com.sosmesh.app.ui.SosBlockedScreen
import com.sosmesh.app.ui.SosResultScreen
import com.sosmesh.app.ui.SosRetryingScreen
import com.sosmesh.app.ui.SosState
import com.sosmesh.app.ui.SosViewModel
import com.sosmesh.app.ui.BlockReason
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import com.sosmesh.app.ui.PermissionScreen
import com.sosmesh.app.ui.LocationViewModel
import com.sosmesh.app.ui.LocationStatus
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.provider.Settings
import android.net.Uri
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sosmesh.app.ui.ContactsScreen
import com.sosmesh.app.ui.ContactsViewModel
import com.sosmesh.app.ui.SosScreen
import com.sosmesh.app.ui.theme.SosMeshTheme

// The list of screens. An enum is the simplest possible "navigation": we just remember which one is showing.
// (A navigation library is overkill for three screens and would hide what is happening from a beginner.)
private enum class Screen { Permissions, Sos, Contacts }

// The app has ONE Activity. It only wires things together: creates the ViewModel, picks the screen.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the system bars and use DARK status-bar icons, because our background is light.
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            SosMeshTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
private fun AppRoot() {
    // rememberSaveable (not remember): the current screen survives rotation and process restarts.
    val context = LocalContext.current
    var hasLocation by remember { mutableStateOf(Permissions.hasLocation(context)) }
    var locationDenied by rememberSaveable { mutableStateOf(false) }
    var hasSms by remember { mutableStateOf(Permissions.hasSms(context)) }
    var smsDenied by rememberSaveable { mutableStateOf(false) }
    // While anything is missing, start on the permission screen.
    var screen by rememberSaveable {
        mutableStateOf(if (hasLocation && hasSms) Screen.Sos else Screen.Permissions)
    }

    val locationViewModel: LocationViewModel = viewModel(factory = LocationViewModel.Factory)
    val locationStatus by locationViewModel.status.collectAsStateWithLifecycle()

    // Shows Android's permission popup and tells us the answer.
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasLocation = Permissions.hasLocation(context)
        locationDenied = !hasLocation
        locationViewModel.refresh(hasLocation)
    }
    val askSms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasSms = Permissions.hasSms(context)
        smsDenied = !hasSms
    }

    // Runs every time the app comes back to the front, for example after the user changed something
    // in Settings, so the chip never shows stale information.
    LifecycleResumeEffect(Unit) {
        hasLocation = Permissions.hasLocation(context)
        hasSms = Permissions.hasSms(context)
        locationViewModel.refresh(hasLocation)
        onPauseOrDispose { }
    }

    // Opens another app's screen. runCatching: a phone without such a screen must not crash us.
    fun open(intent: Intent) { runCatching { context.startActivity(intent) } }

    // viewModel() returns the SAME instance across rotations. The factory builds it with its Repository.
    val contactsViewModel: ContactsViewModel = viewModel(factory = ContactsViewModel.Factory)
    // Turns the ViewModel's StateFlow into Compose state: every new value redraws the screen.
    // "WithLifecycle" stops collecting while the app is in the background (saves battery).
    val state by contactsViewModel.uiState.collectAsStateWithLifecycle()

    val sosViewModel: SosViewModel = viewModel(factory = SosViewModel.Factory)
    val sosState by sosViewModel.state.collectAsStateWithLifecycle()

    // TEMPORARY (Day 6, cycle 3): prints the packet's 22 bytes in Logcat so we can SEE them.
    // It contains the location and the phone's random id, so it is removed right after the check.
    val sosPacket by sosViewModel.packet.collectAsStateWithLifecycle()
    LaunchedEffect(sosPacket) {
        sosPacket?.let { packet ->
            val hex = packet.encode().joinToString(" ") { byte -> "%02X".format(byte) }
            Log.d("SosPacket", "bytes=$hex packet=$packet")
        }
    }

    // A phone that dims and locks in the middle of an SOS would hide the CANCEL button.
    val view = LocalView.current
    val sosActive = sosState != SosState.Idle
    DisposableEffect(sosActive) {
        view.keepScreenOn = sosActive
        onDispose { view.keepScreenOn = false }
    }

    // An SOS takes over the whole app: while it is not Idle, we draw it instead of the normal screens.
    if (sosActive) {
        // Back = Cancel before sending. While sending it does nothing: closing the app then would
        // stop the remaining messages. While retrying it stops the retrying (and shows who is unsent).
        // On a result screen it just closes the result.
        BackHandler {
            when (sosState) {
                is SosState.Countdown, SosState.Locating, is SosState.NoLocation -> sosViewModel.cancel()
                is SosState.Retrying -> sosViewModel.stopRetrying()
                else -> sosViewModel.dismiss()
            }
        }
        // "when" on a sealed type: the compiler checks that every state has a screen.
        when (val sos = sosState) {
            SosState.Idle -> Unit
            is SosState.Countdown -> CountdownScreen(sos.secondsLeft, sos.contactCount, sosViewModel::cancel)
            SosState.Locating -> CountdownScreen(null, null, sosViewModel::cancel)
            is SosState.NoLocation -> NoLocationScreen(
                autoSendIn = sos.autoSendIn,
                onSendWithoutLocation = sosViewModel::sendWithoutLocation,
                onTryAgain = sosViewModel::retryLocation,
                onCancel = sosViewModel::cancel,
            )
            SosState.Sending -> SendingScreen()
            // Stop and Back both call stopRetrying(), which ends in the result screen below (Done).
            is SosState.Retrying -> SosRetryingScreen(
                secondsLeft = sos.secondsLeft,
                attempt = sos.attempt,
                maxAttempts = sos.maxAttempts,
                total = sos.total,
                unsent = sos.unsent,
                phoneAccessMissing = !hasSms,
                onStop = sosViewModel::stopRetrying,
            )
            is SosState.Done -> SosResultScreen(
                total = sos.total,
                failed = sos.failed,
                unsent = sos.unsent,
                phoneAccessMissing = !hasSms,
                // Hands the text to the phone's own Messages app. This needs NO permission, so it works
                // even on a phone that refuses to let our app send.
                onMessageContact = { contact ->
                    sos.unsent?.let {
                        val to = Uri.parse("smsto:${contact.phone}")
                        open(Intent(Intent.ACTION_SENDTO, to).putExtra("sms_body", it.message))
                    }
                },
                onAllowPhoneAccess = {
                    screen = Screen.Permissions
                    sosViewModel.dismiss()
                },
                onDone = sosViewModel::dismiss,
            )
            is SosState.Blocked -> SosBlockedScreen(
                reason = sos.reason,
                onFix = {
                    screen = if (sos.reason == BlockReason.NO_CONTACTS) Screen.Contacts else Screen.Permissions
                    sosViewModel.dismiss()
                },
                onClose = sosViewModel::dismiss,
            )
        }
    } else when (screen) {
        Screen.Permissions -> PermissionScreen(
            locationGranted = hasLocation,
            locationDenied = locationDenied,
            smsGranted = hasSms,
            smsDenied = smsDenied,
            onAllowLocation = { askLocation.launch(Permissions.LOCATION) },
            onAllowSms = { askSms.launch(Permissions.SMS) },
            onOpenSettings = {
                open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            },
            onContinue = { screen = Screen.Sos },
        )
        Screen.Sos -> SosScreen(
            locationStatus = locationStatus,
            onLocationAction = {
                when (locationStatus) {
                    LocationStatus.PermissionNeeded -> screen = Screen.Permissions
                    LocationStatus.LocationOff -> open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    else -> locationViewModel.refresh(hasLocation)
                }
            },
            onSos = { sosViewModel.start(Permissions.canTrySms(context)) },
            contactCount = state.contacts.size,
            contactsLoaded = state.isLoaded,
            onOpenContacts = { screen = Screen.Contacts },
        )
        Screen.Contacts -> {
            // System Back button / gesture returns to the SOS screen instead of closing the app.
            BackHandler { screen = Screen.Sos }
            ContactsScreen(
                state = state,
                onContactPicked = contactsViewModel::onContactPicked,
                onDismissError = contactsViewModel::dismissImportError,
                onRemove = contactsViewModel::removeContact,
                onBack = { screen = Screen.Sos },
            )
        }
    }
}
