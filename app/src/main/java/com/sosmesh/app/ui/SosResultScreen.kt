package com.sosmesh.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sosmesh.app.R
import com.sosmesh.app.data.Contact
import com.sosmesh.app.ui.theme.Success
import com.sosmesh.app.ui.theme.Warning

// VIEW: what happened after the countdown (designs: sending.html / sent.html).
// The design says "contacts received your SOS". We only know it was sent, so we never claim more.
@Composable
fun SendingScreen() {
    SosLayout(
        content = {
            CircularProgressIndicator()
            Title("Sending your SOS...")
        },
        buttons = {},
    )
}

@Composable
fun SosResultScreen(
    total: Int,
    failed: Int,
    unsent: UnsentSms?,
    phoneAccessMissing: Boolean,
    onMessageContact: (Contact) -> Unit,
    onAllowPhoneAccess: () -> Unit,
    onDone: () -> Unit,
) {
    val allFailed = failed == total
    SosLayout(
        content = {
            when {
                allFailed -> StatusIcon(R.drawable.ic_error, MaterialTheme.colorScheme.error)
                failed > 0 -> StatusIcon(R.drawable.ic_warning, Warning)
                else -> StatusIcon(R.drawable.ic_check_circle, Success)
            }
            Title(if (allFailed) "SOS was not sent" else "SOS sent")
            when {
                allFailed -> Body("Your phone did not confirm any message.")
                failed > 0 -> Body("$failed of $total messages were not confirmed as sent.")
                else -> Body(if (total == 1) "Your SOS text was sent to 1 contact." else "Your SOS text was sent to $total contacts.")
            }
            if (failed > 0) Body("Tap a name to open Messages with your SOS ready, then tap Send. Or call for help.")
            if (failed > 0 && phoneAccessMissing) Body("Some phones also need Phone access to send.")
            if (!allFailed) Body("This does not confirm it arrived. Call someone if you can.")
        },
        buttons = {
            if (failed > 0) {
                // One button per person. Why not one for all: the Messages app may keep only one of several
                // numbers (seen in testing), and someone would silently miss the SOS.
                unsent?.contacts?.forEach { contact ->
                    BigButton("Message ${contact.name}") { onMessageContact(contact) }
                }
                if (phoneAccessMissing) TextButton(onClick = onAllowPhoneAccess) { Text("Allow Phone access") }
                TextButton(onClick = onDone) { Text("Done") }
            } else {
                BigButton("Done", onDone)
            }
        },
    )
}

// SOS could not even start: say why, and offer the fix.
@Composable
fun SosBlockedScreen(reason: BlockReason, onFix: () -> Unit, onClose: () -> Unit) {
    val noContacts = reason == BlockReason.NO_CONTACTS
    SosLayout(
        content = {
            StatusIcon(R.drawable.ic_warning, Warning)
            Title(if (noContacts) "No trusted contacts" else "Cannot send SMS")
            Body(
                if (noContacts) "Nothing was sent. Add someone for SOS to alert."
                else "Nothing can be sent until you allow SMS messages."
            )
        },
        buttons = {
            BigButton(if (noContacts) "Add contacts" else "Allow SMS", onFix)
            TextButton(onClick = onClose) { Text("Close") }
        },
    )
}

@Composable
private fun StatusIcon(@DrawableRes icon: Int, tint: Color) {
    Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(64.dp))
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
}

@Composable
private fun BigButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.large,
    ) { Text(label) }
}
