package com.sosmesh.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sosmesh.app.R

// VIEW: first-launch permission screen (design: permissions_setup.html).
// Two permissions, asked one at a time with a reason each, so the user knows what they are agreeing to.
@Composable
fun PermissionScreen(
    locationGranted: Boolean,
    locationDenied: Boolean,
    smsGranted: Boolean,
    smsDenied: Boolean,
    onAllowLocation: () -> Unit,
    onAllowSms: () -> Unit,
    onOpenSettings: () -> Unit,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_shield), contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("SOS Mesh", style = MaterialTheme.typography.headlineSmall)
        }
        Text("Allow access to get started", style = MaterialTheme.typography.displaySmall)
        Text(
            "SOS Mesh works without internet. It only needs mobile signal to send your location by text.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PermissionCard(
            icon = R.drawable.ic_location,
            title = "Location",
            reason = "Finds your GPS coordinates so trusted contacts know where you are.",
            deniedText = "Without location, your SOS cannot say where you are. You can also allow it in Settings.",
            granted = locationGranted,
            denied = locationDenied,
            onAllow = onAllowLocation,
            onOpenSettings = onOpenSettings,
        )
        PermissionCard(
            icon = R.drawable.ic_sms,
            title = "SMS messages",
            // Android words the second popup as "phone calls", which sounds alarming without a reason.
            reason = "Sends your emergency alert directly over mobile signal with no internet. " +
                "Your phone will also ask about phone calls, because some phones need that to send a text. " +
                "SOS Mesh never makes calls.",
            // Android 13+ can block SMS access for an app installed from a downloaded file.
            deniedText = "Without these, your SOS may not be sent. You can also allow them in Settings. " +
                "If Android says \"Restricted setting\", open app settings, tap the three-dot menu " +
                "and choose Allow restricted settings.",
            granted = smsGranted,
            denied = smsDenied,
            onAllow = onAllowSms,
            onOpenSettings = onOpenSettings,
        )

        // Never trap the user here: the app must stay usable even if they refuse.
        val allGranted = locationGranted && smsGranted
        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
        ) { Text(if (allGranted) "Continue" else "Continue anyway") }
    }
}

// One card per permission. Written once and used twice, so both behave the same way.
@Composable
private fun PermissionCard(
    @DrawableRes icon: Int,
    title: String,
    reason: String,
    deniedText: String,
    granted: Boolean,
    denied: Boolean,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(icon), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            Text(reason, style = MaterialTheme.typography.bodyMedium)
            // Explain the "no" path. After repeated refusals Android stops showing the popup,
            // and the app's settings page is then the only way to allow it.
            if (denied && !granted) {
                Text(
                    deniedText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = onOpenSettings) { Text("Open app settings") }
            }
            Button(
                onClick = onAllow,
                enabled = !granted,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.large,
            ) { Text(if (granted) "Allowed" else "Allow") }
        }
    }
}
