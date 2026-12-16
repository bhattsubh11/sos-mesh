package com.sosmesh.app

import com.sosmesh.app.location.isRecentEnough
import com.sosmesh.app.util.MapsLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MapsLinkTest {

    @Test fun buildsTheLinkWithSixDecimals() {
        assertEquals("https://maps.google.com/?q=22.572600,88.363900", MapsLink.build(22.5726, 88.3639))
    }

    @Test fun keepsNegativeCoordinates() {
        assertEquals("https://maps.google.com/?q=-33.868800,-70.000000", MapsLink.build(-33.8688, -70.0))
    }

    @Test fun usesDotsEvenWhenThePhoneLanguageUsesCommas() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("https://maps.google.com/?q=22.500000,88.250000", MapsLink.build(22.5, 88.25))
        } finally {
            Locale.setDefault(before) // never leave global settings changed for other tests
        }
    }

    @Test fun rejectsImpossibleCoordinates() {
        assertThrows(IllegalArgumentException::class.java) { MapsLink.build(91.0, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { MapsLink.build(0.0, 181.0) }
    }

    @Test fun lastKnownLocationIsUsedOnlyIfUnderFiveMinutesOld() {
        assertTrue(isRecentEnough(0))
        assertTrue(isRecentEnough(5 * 60 * 1000L))
        assertFalse(isRecentEnough(5 * 60 * 1000L + 1))
    }
}
