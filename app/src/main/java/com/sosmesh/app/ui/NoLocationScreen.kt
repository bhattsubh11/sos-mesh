package com.sosmesh.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sosmesh.app.R
import com.sosmesh.app.ui.theme.Warning

// VIEW: GPS failed (design: location_not_available.html).
// Added to the design: the auto-send timer, and Cancel in case SOS was tapped by mistake.
@Composable
fun NoLocationScreen(
    autoSendIn: Int,
    onSendWithoutLocation: () -> Unit,
    onTryAgain: () -> Unit,
    onCancel: () -> Unit,
) {
    SosLayout(
        content = {
            Icon(
                painterResource(R.drawable.ic_warning),
                contentDescription = null,
                tint = Warning,
                modifier = Modifier.size(64.dp),
            )
            Text(
                "Location not available",
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
            )
            Text(
                "Check that your phone's location is on. You can also send your SOS without a location link.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                "Sending without location in $autoSendIn s",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
        },
        buttons = {
            Button(
                onClick = onSendWithoutLocation,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.large,
            ) { Text("Send without location") }
            Button(
                onClick = onTryAgain,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) { Text("Try again") }
            TextButton(onClick = onCancel) { Text("Cancel SOS") }
        },
    )
}
