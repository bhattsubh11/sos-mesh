package com.sosmesh.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sosmesh.app.R
import com.sosmesh.app.data.Contact
import com.sosmesh.app.data.PhoneContactReader
import com.sosmesh.app.util.ContactError

// VIEW: import / remove trusted contacts (design: trusted_contacts.html / trusted_contacts_empty_error.html).
// STATE HOISTING: this function owns NO state. It receives the state to draw and callbacks to report
// what the user did. The ViewModel (one level up) owns the state. Benefits: easy to preview, easy to test,
// and the data survives screen rotation because it lives in the ViewModel, not here.
@Composable
fun ContactsScreen(
    state: ContactsUiState,
    onContactPicked: (name: String, phone: String) -> Unit,
    onDismissError: () -> Unit,
    onRemove: (String) -> Unit,
    onBack: () -> Unit,
) {
    // The ContentResolver lets us read the contact the user picks. LocalContext = "the Android context
    // this screen is running in". remember keeps ONE reader instead of building a new one on every redraw.
    val context = LocalContext.current
    val reader = remember { PhoneContactReader(context.contentResolver) }

    // Registers "when the picker returns something, run this". It must be created here (not inside onClick)
    // so Android can deliver the result even if the screen was rotated while the picker was open.
    val pickContact = rememberLauncherForActivityResult(PickPhoneNumberContract()) { uri ->
        // uri is null when the user pressed Back in the picker: then we simply do nothing.
        uri?.let { reader.read(it) }?.let { picked -> onContactPicked(picked.name, picked.phone) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding() // keep clear of the status bar, camera hole and gesture bar
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // --- Header: round back button + title ---
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(56.dp), // big touch target
            ) {
                Box(contentAlignment = Alignment.Center) {
                    // contentDescription is what a screen reader says for an icon-only button.
                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                }
            }
            Spacer(Modifier.width(16.dp))
            Text("Trusted contacts", style = MaterialTheme.typography.headlineSmall)
        }

        // Opens Android's own contact list. No permission is needed (see PhoneContactReader).
        Button(
            onClick = { onDismissError(); pickContact.launch(Unit) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
        ) {
            Icon(painterResource(R.drawable.ic_contacts), contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Import from phone contacts")
        }

        // Why a message and not a form: contacts only come from the picker, so the only thing
        // that can go wrong is "this one was refused" (bad number or already saved).
        state.importError?.let { ErrorBanner(it.message()) }

        // --- Saved contacts ---
        if (state.isLoaded && state.contacts.isEmpty()) {
            EmptyContacts(modifier = Modifier.weight(1f))
        } else {
            // LazyColumn only draws the rows currently visible (like RecyclerView in the old system),
            // so it stays fast even with a long list. "key" lets Compose track each row by id.
            LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.weight(1f)) {
                items(state.contacts, key = { it.id }) { contact ->
                    ContactCard(contact, onRemove = { onRemove(contact.id) })
                }
            }
        }
    }
}

@Composable
private fun ContactCard(contact: Contact, onRemove: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Text(contact.name, style = MaterialTheme.typography.titleLarge)
                // Monospace digits line up, which makes a wrong number easier to spot.
                Text(
                    contact.phone,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = onRemove,
                modifier = Modifier.heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) { Text("Remove") }
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_error), contentDescription = null)
            Spacer(Modifier.width(16.dp))
            Text(message, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun EmptyContacts(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.surfaceContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_group), contentDescription = null, modifier = Modifier.size(32.dp))
        }
        Text(
            "No trusted contacts yet",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            "Import people you trust from your phone contacts so SOS Mesh can alert them in an emergency.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

// The ViewModel only says WHICH error; the View decides the wording. (Also where translations would go.)
private fun ContactError.message(): String = when (this) {
    ContactError.NAME_EMPTY -> "Please enter a name"
    ContactError.PHONE_EMPTY -> "Please enter a phone number"
    ContactError.PHONE_INVALID -> "Use 5-15 digits, optionally starting with +"
    ContactError.PHONE_DUPLICATE -> "This number is already saved"
}
