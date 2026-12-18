package com.sosmesh.app

import com.sosmesh.app.location.LocationFix
import com.sosmesh.app.util.SosMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SosMessageTest {

    private val fix = LocationFix(22.5726, 88.3639, accuracyMeters = 10f)

    @Test fun freshLocation() {
        assertEquals(
            "I need help! My location: https://maps.google.com/?q=22.572600,88.363900",
            SosMessage.build(fix),
        )
    }

    @Test fun oldLocationSaysSo() {
        assertEquals(
            "I need help! My last known location: https://maps.google.com/?q=22.572600,88.363900",
            SosMessage.build(fix.copy(isLastKnown = true)),
        )
    }

    @Test fun noLocation() {
        assertEquals("I need help! My location is not available.", SosMessage.build(null))
    }

    @Test fun everyMessageFitsInOneSms() {
        // Longest possible case: both coordinates negative with the most digits.
        val longest = LocationFix(-90.0, -180.0, accuracyMeters = null, isLastKnown = true)
        listOf(SosMessage.build(longest), SosMessage.build(fix), SosMessage.build(null)).forEach { text ->
            assertTrue("too long: $text", text.length <= 160)
            assertTrue("not plain ASCII: $text", text.all { it.code < 128 })
        }
    }
}
