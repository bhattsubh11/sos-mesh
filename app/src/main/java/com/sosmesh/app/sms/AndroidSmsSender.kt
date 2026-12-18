package com.sosmesh.app.sms

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

// The real implementation. SMS travels over the mobile network, so it works without internet.
//
// Why we wait for an answer: handing a text to Android proves nothing. Some phones drop it silently,
// and "no signal" or "airplane mode" only show up later. Android reports the result through a
// "sent intent": a message it sends back to our app when it knows what happened.
class AndroidSmsSender(context: Context) : SmsSender {

    private val appContext = context.applicationContext

    // Dispatchers.IO = a background thread, so the screen never freezes while Android takes the message.
    override suspend fun send(phone: String, message: String): Boolean = withContext(Dispatchers.IO) {
        try {
            sendAndWait(phone, message)
        } catch (e: CancellationException) {
            throw e // not a failure: the coroutine was cancelled
        } catch (e: Exception) {
            // Deliberately broad: permission revoked, no SIM, bad number, maker-specific errors.
            // Whatever it is, report "failed" so the other contacts still get their message.
            // Write the reason to Logcat, or a failure cannot be explained. Never log the number or the text.
            Log.e(TAG, "Android refused the SMS", e)
            false
        }
    }

    private suspend fun sendAndWait(phone: String, message: String): Boolean {
        val manager = smsManager()
        // A long text must be cut into SMS-sized parts; the other phone joins them again.
        // A short text simply gives a list with one part, so one code path handles both.
        val parts = manager.divideMessage(message)

        // A unique name per message, so answers for different contacts cannot be mixed up.
        val action = "${appContext.packageName}.SMS_SENT.${UUID.randomUUID()}"
        val answers = Channel<Int>(Channel.UNLIMITED) // a queue of result codes, one per part
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                answers.trySend(resultCode)
            }
        }
        // NOT_EXPORTED: other apps must not be able to fake a "sent" answer.
        ContextCompat.registerReceiver(appContext, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)

        try {
            val sentIntents = ArrayList(
                parts.indices.map { part ->
                    PendingIntent.getBroadcast(
                        appContext,
                        part,
                        Intent(action).setPackage(appContext.packageName),
                        PendingIntent.FLAG_IMMUTABLE,
                    )
                },
            )
            // The nulls: default service centre, and no "delivered" report.
            manager.sendMultipartTextMessage(phone, null, parts, sentIntents, null)

            // No answer at all counts as "not sent": better that the user tries another way.
            val codes = withTimeoutOrNull(ANSWER_TIMEOUT_MILLIS) { List(parts.size) { answers.receive() } }
            val sent = codes != null && codes.all { it == Activity.RESULT_OK }
            if (!sent) Log.e(TAG, "SMS not sent, result codes: ${codes ?: "no answer"}")
            return sent
        } finally {
            appContext.unregisterReceiver(receiver) // always, or the app leaks memory
        }
    }

    // Android 12 (API 31) changed how to get SmsManager; older phones only know the old way.
    private fun smsManager(): SmsManager =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }

    private companion object {
        const val TAG = "SosSms"
        const val ANSWER_TIMEOUT_MILLIS = 30_000L
    }
}
