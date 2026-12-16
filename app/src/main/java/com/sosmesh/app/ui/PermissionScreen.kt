package com.sosmesh.app.ui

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
// Only LOCATION for now. SMS is added on Day 4, when the app can actually send: asking for a permission
// before the feature exists is confusing and makes people say no.
@Composable
fun PermissionScreen(
    granted: Boolean,
    wasDenied: Boolean,
    onAllow: () -> Unit,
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
        Text("Allow location to get started", style = MaterialTheme.typography.displaySmall)
        Text(
            "SOS Mesh works without internet. It only needs mobile signal to send your location by text.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_location), contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Location", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    "Finds your GPS coordinates so trusted contacts know where you are.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                // Explain the "no" path. After repeated refusals Android stops showing the popup,
                // and the app's settings page is then the only way to allow it.
                if (wasDenied && !granted) {
                    Text(
                        "Without location, your SOS cannot say where you are. You can also allow it in Settings.",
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

        // Never trap the user here: the app must stay usable even if they refuse.
        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
        ) { Text(if (granted) "Continue" else "Continue without location") }
    }
}
