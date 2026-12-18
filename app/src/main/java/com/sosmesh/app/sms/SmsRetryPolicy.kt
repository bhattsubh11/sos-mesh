package com.sosmesh.app.sms

import com.sosmesh.app.data.Contact

// MODEL: the RULES for trying failed SOS texts again.
//
// This class never sends, never waits and never touches Android. It only answers questions:
// "should we try again?" and "who still has no text?". The ViewModel does the waiting and the sending.
// Why keep the rules apart: a plain test can check every rule in a few milliseconds, with no fake
// clock and no fake phone. And if we change the rules later (say 3 tries, 60 s apart), only this file changes.
//
// The numbers are constructor parameters with defaults, so the app uses 5 tries / 30 s, while a test
// can build a smaller policy to prove the rules are not hard-wired.
class SmsRetryPolicy(
    // Pause between one attempt finishing and the next one starting.
    val delaySeconds: Int = 30,
    // Total attempts, and the FIRST send counts as attempt 1. So 5 means the first send plus 4 retries.
    // Counting the first send keeps "attempt 3 of 5" on the screen true for the user.
    val maxAttempts: Int = 5,
) {
    init {
        // Fail loudly at start-up rather than retry forever or never: both would be a safety bug.
        require(delaySeconds >= 1) { "delaySeconds must be at least 1, was $delaySeconds" }
        require(maxAttempts >= 1) { "maxAttempts must be at least 1 (the first send counts), was $maxAttempts" }
    }

    // THE stop rule. We stop when nobody is left unsent, or when the attempts have run out.
    // (The user pressing Stop is not a rule here: the ViewModel simply cancels its coroutine.)
    // attemptsMade = how many attempts have already finished, the first send included.
    fun shouldRetry(attemptsMade: Int, unsentCount: Int): Boolean =
        unsentCount > 0 && attemptsMade < maxAttempts

    // How many more tries are allowed. Never below 0, so a screen can safely show it.
    fun retriesLeft(attemptsMade: Int): Int = (maxAttempts - attemptsMade).coerceAtLeast(0)

    // Which contacts still need a text. We retry ONLY these: texting someone who already got the SOS
    // again would scare them and cost money.
    // Input is "contact to sent?" pairs, the same shape the sender produces, and the original order is
    // kept so the buttons on the screen do not jump around between attempts.
    fun stillUnsent(results: List<Pair<Contact, Boolean>>): List<Contact> =
        results.filterNot { (_, sent) -> sent }.map { (contact, _) -> contact }
}
