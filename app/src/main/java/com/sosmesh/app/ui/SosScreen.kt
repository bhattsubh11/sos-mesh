package com.sosmesh.app.ui

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sosmesh.app.R
import com.sosmesh.app.ui.theme.OnSuccessContainer
import com.sosmesh.app.ui.theme.OnWarningContainer
import com.sosmesh.app.ui.theme.Success
import com.sosmesh.app.ui.theme.SuccessContainer
import com.sosmesh.app.ui.theme.Warning
import com.sosmesh.app.ui.theme.WarningContainer

// VIEW: the home screen (design: home_ready.html / home_not_ready.html).
// The SOS button still does nothing real: countdown + SMS arrive on Day 4.
// The design's "GPS ready" chip is deliberately NOT here yet. Until Day 3 we do not check GPS,
// and a safety app must never claim something is ready without checking.
@Composable
fun SosScreen(
    contactCount: Int,
    contactsLoaded: Boolean, // false for a split second at startup, while storage is being read
    onOpenContacts: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) } // temporary demo state, replaced by SosViewModel on Day 4

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding() // keep clear of the status bar, camera hole and gesture bar
            .verticalScroll(rememberScrollState()) // small phones / huge fonts can still reach everything
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // --- Header ---
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_shield), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("SOS Mesh", style = MaterialTheme.typography.headlineSmall)
            }
            if (contactsLoaded) {
                if (contactCount > 0) {
                    StatusChip(
                        icon = R.drawable.ic_group,
                        label = if (contactCount == 1) "1 contact" else "$contactCount contacts",
                        background = SuccessContainer, content = OnSuccessContainer, border = Success,
                    )
                } else {
                    StatusChip(
                        icon = R.drawable.ic_warning,
                        label = "0 contacts",
                        background = WarningContainer, content = OnWarningContainer, border = Warning,
                    )
                    NoContactsWarning(onAddContact = onOpenContacts)
                }
            }
        }

        // --- The big button ---
        // The pale ring around it is just a slightly bigger circle behind the button.
        Box(
            modifier = Modifier
                .padding(top = 24.dp)
                .size(256.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Button(
                onClick = { pressed = !pressed },
                modifier = Modifier.size(240.dp),
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
            ) {
                Text("SOS", style = MaterialTheme.typography.displaySmall)
            }
        }
        Text(
            text = if (pressed) "Demo only - nothing is sent yet" else "Tap for help",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )

        // --- Footer ---
        Button(
            onClick = onOpenContacts,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 8.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Icon(painterResource(R.drawable.ic_contacts), contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Trusted contacts ($contactCount)")
        }
    }
}

// A small rounded status label with an icon. Icon + text (not colour alone) so colour-blind users get it too.
@Composable
private fun StatusChip(@DrawableRes icon: Int, label: String, background: Color, content: Color, border: Color) {
    Surface(color = background, contentColor = content, shape = CircleShape, border = BorderStroke(1.dp, border)) {
        Row(
            modifier = Modifier.heightIn(min = 40.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun NoContactsWarning(onAddContact: () -> Unit) {
    Surface(
        color = WarningContainer,
        contentColor = OnWarningContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, Warning),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row {
                Icon(painterResource(R.drawable.ic_warning), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Add a trusted contact so SOS has someone to alert",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Button(
                onClick = onAddContact,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
            ) {
                Icon(painterResource(R.drawable.ic_person_add), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add contact")
            }
        }
    }
}
