package com.sosmesh.app

import com.sosmesh.app.location.LocationFix
import com.sosmesh.app.packet.SosPacket
import com.sosmesh.app.packet.SosPacketFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

// Plain tests: the factory is pure (time and ids come in as arguments), so every answer is exact.
class SosPacketFactoryTest {

    private val fix = LocationFix(latitude = 52.5200066, longitude = 13.404954, accuracyMeters = 8f)

    private fun packet(
        fix: LocationFix = this.fix,
        senderId: Int = 4242,
        nowMillis: Long = 1_766_000_123_456L,
        messageId: Int = 777,
    ) = SosPacketFactory.fromFix(fix, senderId, nowMillis, messageId)

    @Test fun copiesTheFixAndTheIdsIntoTheRightFields() {
        val packet = packet()

        assertEquals(SosPacket.TYPE_SOS, packet.type)
        assertEquals(52.5200066, packet.latitude, 0.0)
        assertEquals(13.404954, packet.longitude, 0.0)
        assertEquals(4242, packet.senderId)
        assertEquals(777, packet.messageId)
    }

    @Test fun ttlIsOneBecauseNobodyForwardsYet() {
        assertEquals(1, packet().ttl)
    }

    @Test fun theTimestampIsInSecondsNotMilliseconds() {
        assertEquals(1_766_000_123L, packet(nowMillis = 1_766_000_123_456L).timestampSeconds)
    }

    @Test fun leftoverMillisecondsAreDroppedNotRoundedUp() {
        assertEquals(1_766_000_123L, packet(nowMillis = 1_766_000_123_999L).timestampSeconds)
    }

    @Test fun theAccuracyAndLastKnownFlagAreNotPartOfThePacket() {
        val rough = fix.copy(accuracyMeters = 900f, isLastKnown = true)

        assertEquals(packet(), packet(fix = rough)) // only the two coordinates matter
    }

    @Test fun theBuiltPacketSurvivesTheTripThroughBytes() {
        val packet = packet()

        assertEquals(packet, SosPacket.decode(packet.encode()))
    }

    @Test fun anImpossibleFixIsRefusedInsteadOfBecomingAWrongPacket() {
        assertThrows(IllegalArgumentException::class.java) { packet(fix = fix.copy(latitude = 91.0)) }
        assertThrows(IllegalArgumentException::class.java) { packet(fix = fix.copy(longitude = Double.NaN)) }
    }
}
