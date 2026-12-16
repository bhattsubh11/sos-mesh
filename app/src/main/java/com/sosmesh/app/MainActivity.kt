package com.sosmesh.app

import android.graphics.Color
import android.os.Bundle
import com.sosmesh.app.util.Permissions
import com.sosmesh.app.util.MapsLink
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
// (A navigation library is overkill for two screens and would hide what is happening from a beginner.)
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
    var wasDenied by rememberSaveable { mutableStateOf(false) }
    // First launch (nothing granted yet) starts on the permission screen.
    var screen by rememberSaveable { mutableStateOf(if (hasLocation) Screen.Sos else Screen.Permissions) }

    val locationViewModel: LocationViewModel = viewModel(factory = LocationViewModel.Factory)
    val locationStatus by locationViewModel.status.collectAsStateWithLifecycle()

    // Shows Android's permission popup and tells us the answer.
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasLocation = Permissions.hasLocation(context)
        wasDenied = !hasLocation
        locationViewModel.refresh(hasLocation)
    }

    // Runs every time the app comes back to the front, for example after the user changed something
    // in Settings, so the chip never shows stale information.
    LifecycleResumeEffect(Unit) {
        hasLocation = Permissions.hasLocation(context)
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

    when (screen) {
        Screen.Permissions -> PermissionScreen(
            granted = hasLocation,
            wasDenied = wasDenied,
            onAllow = { askLocation.launch(Permissions.LOCATION) },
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
            onShowMyLocation = {
                (locationStatus as? LocationStatus.Ready)?.fix?.let {
                    open(Intent(Intent.ACTION_VIEW, Uri.parse(MapsLink.build(it.latitude, it.longitude))))
                }
            },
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
