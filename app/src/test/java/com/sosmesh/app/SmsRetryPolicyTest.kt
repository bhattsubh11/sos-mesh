package com.sosmesh.app

import com.sosmesh.app.data.Contact
import com.sosmesh.app.sms.SmsRetryPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

// Plain tests: the policy has no clock and no phone, so there is nothing to fake.
class SmsRetryPolicyTest {

    private val policy = SmsRetryPolicy()
    private val anna = Contact("Anna", "11111")
    private val ben = Contact("Ben", "22222")
    private val cleo = Contact("Cleo", "33333")

    @Test fun defaultsAreFiveAttemptsThirtySecondsApart() {
        assertEquals(30, policy.delaySeconds)
        assertEquals(5, policy.maxAttempts) // the first send plus 4 retries
    }

    @Test fun retriesWhenSomeoneIsUnsentAndAttemptsRemain() {
        assertTrue(policy.shouldRetry(attemptsMade = 1, unsentCount = 1))
    }

    @Test fun doesNotRetryWhenEveryoneWasSent() {
        assertFalse(policy.shouldRetry(attemptsMade = 1, unsentCount = 0))
    }

    @Test fun theFourthAttemptStillAllowsTheLastOne() {
        assertTrue(policy.shouldRetry(attemptsMade = 4, unsentCount = 2))
    }

    @Test fun stopsWhenTheAttemptsRunOut() {
        assertFalse(policy.shouldRetry(attemptsMade = 5, unsentCount = 2))
        assertFalse(policy.shouldRetry(attemptsMade = 6, unsentCount = 2)) // never "more than allowed"
    }

    @Test fun countsTheRetriesLeftDownToZero() {
        assertEquals(listOf(4, 3, 2, 1, 0), (1..5).map { policy.retriesLeft(attemptsMade = it) })
        assertEquals(0, policy.retriesLeft(attemptsMade = 9)) // never negative
    }

    @Test fun keepsOnlyTheContactsWhoFailed() {
        val results = listOf(anna to true, ben to false, cleo to false)

        assertEquals(listOf(ben, cleo), policy.stillUnsent(results))
    }

    @Test fun keepsTheOriginalOrderOfTheFailedContacts() {
        val results = listOf(cleo to false, anna to false, ben to true)

        assertEquals(listOf(cleo, anna), policy.stillUnsent(results))
    }

    @Test fun nobodyIsUnsentWhenEveryTextWasSent() {
        assertTrue(policy.stillUnsent(listOf(anna to true, ben to true)).isEmpty())
    }

    @Test fun aCustomPolicyUsesItsOwnNumbers() {
        val short = SmsRetryPolicy(delaySeconds = 10, maxAttempts = 2)

        assertTrue(short.shouldRetry(attemptsMade = 1, unsentCount = 1))
        assertFalse(short.shouldRetry(attemptsMade = 2, unsentCount = 1))
    }

    @Test fun onlyOneAttemptMeansNoRetries() {
        val once = SmsRetryPolicy(maxAttempts = 1)

        assertFalse(once.shouldRetry(attemptsMade = 1, unsentCount = 3))
    }

    @Test fun refusesSettingsThatCouldNeverWork() {
        assertThrows(IllegalArgumentException::class.java) { SmsRetryPolicy(maxAttempts = 0) }
        assertThrows(IllegalArgumentException::class.java) { SmsRetryPolicy(delaySeconds = 0) }
    }
}
