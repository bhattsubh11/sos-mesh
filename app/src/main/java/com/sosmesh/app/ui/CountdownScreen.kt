package com.sosmesh.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// VIEW: the countdown (design: countdown.html). The whole screen turns red, so it is obvious that
// something is about to happen.
// secondsLeft = null means the countdown is over and we are still waiting for GPS.
@Composable
fun CountdownScreen(secondsLeft: Int?, contactCount: Int?, onCancel: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        SosLayout(
            content = {
                Text("Emergency alert", style = MaterialTheme.typography.titleLarge)
                Box(
                    modifier = Modifier
                        .size(192.dp)
                        .border(4.dp, MaterialTheme.colorScheme.onPrimary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (secondsLeft != null) {
                        Text(
                            "$secondsLeft",
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 96.sp, lineHeight = 104.sp),
                        )
                    } else {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
                Text(
                    text = when {
                        contactCount == null -> "Finding your location..."
                        contactCount == 1 -> "Sending your location to 1 contact"
                        else -> "Sending your location to $contactCount contacts"
                    },
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center,
                )
            },
            buttons = {
                // White on red and extra tall: the one button that must be easy to hit in a panic.
                Button(
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) { Text("CANCEL", style = MaterialTheme.typography.headlineSmall) }
            },
        )
    }
}
