package com.sosmesh.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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

// VIEW: some texts failed and the app is sending them again by itself (no design exists for this screen,
// so it reuses the look of "Sending" and the warning style of "Location not available").
// It only DRAWS the state: the waiting, counting and sending all happen in the ViewModel.
@Composable
fun SosRetryingScreen(
    secondsLeft: Int,
    attempt: Int,
    maxAttempts: Int,
    total: Int,
    unsent: UnsentSms,
    phoneAccessMissing: Boolean,
    onStop: () -> Unit,
) {
    // secondsLeft == 0 is the ViewModel's way of saying "the try is running right now".
    val tryingNow = secondsLeft == 0
    SosLayout(
        content = {
            // A spinner only while something is really happening; while we wait, a calm warning icon,
            // so the screen never pretends to be busy.
            if (tryingNow) CircularProgressIndicator() else StatusIcon(R.drawable.ic_warning, Warning)
            Title(if (tryingNow) "Trying again now..." else "Retrying in $secondsLeft s...")
            // Same honest wording as the result screen: we know the phone did not CONFIRM the text, no more.
            Body(
                if (unsent.contacts.size == total) "Your phone did not confirm any message."
                else "${unsent.contacts.size} of $total messages were not confirmed as sent."
            )
            Body("Still waiting: ${unsent.contacts.joinToString(", ") { it.name }}")
            Body("Attempt $attempt of $maxAttempts")
            // The limit, in plain words: there is no background service, so the retries are only sure
            // to run while this screen is in front.
            Body("Keep this screen open. Retrying only works while SOS Mesh is open.")
            if (phoneAccessMissing) Body("Some phones also need Phone access to send. Tap Stop to fix it.")
        },
        buttons = {
            // Quieter than a red button: Stop only ends the AUTOMATIC retrying. It leads to the result
            // screen with the "Message <name>" buttons, so nobody is left without a way to send.
            QuietBigButton("Stop retrying", onStop)
        },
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

// Same size as BigButton, but grey instead of red: for an action that should be easy to find
// without looking like the main one. A separate function (not an extra parameter) so the existing
// BigButton calls, some of which pass the click as the 2nd argument, stay exactly as they were.
@Composable
private fun QuietBigButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.large,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) { Text(label) }
}
