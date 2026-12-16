package com.sosmesh.app

import android.graphics.Color
import android.os.Bundle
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
private enum class Screen { Sos, Contacts }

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
    var screen by rememberSaveable { mutableStateOf(Screen.Sos) }

    // viewModel() returns the SAME instance across rotations. The factory builds it with its Repository.
    val contactsViewModel: ContactsViewModel = viewModel(factory = ContactsViewModel.Factory)
    // Turns the ViewModel's StateFlow into Compose state: every new value redraws the screen.
    // "WithLifecycle" stops collecting while the app is in the background (saves battery).
    val state by contactsViewModel.uiState.collectAsStateWithLifecycle()

    when (screen) {
        Screen.Sos -> SosScreen(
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
