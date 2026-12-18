package com.sosmesh.app

import com.sosmesh.app.packet.SosPacket
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.random.Random

// Plain tests: the packet is pure bytes and numbers, so no phone, clock or fake is needed.
class SosPacketTest {

    // A realistic alert (Berlin). Its coordinates have 7 decimals, so they survive the round trip EXACTLY.
    private val berlin = SosPacket(
        type = SosPacket.TYPE_SOS,
        messageId = 123_456_789,
        ttl = 1,
        latitude = 52.5200066,
        longitude = 13.4049540,
        timestampSeconds = 1_766_000_000L,
        senderId = -987_654_321, // negative on purpose: ids are any 32-bit pattern
    )

    // A packet whose bytes are easy to read by eye. See knownBytes below.
    private val known = SosPacket(
        type = SosPacket.TYPE_SOS,
        messageId = 0x01020304,
        ttl = 1,
        latitude = 1.0, // 1.0 x 10,000,000 = 10,000,000 = 0x00989680
        longitude = -1.0, // -10,000,000 in two's complement = 0xFF676980
        timestampSeconds = 0x0A0B0C0DL,
        senderId = 0x11223344,
    )

    // Writing bytes as Ints lets us type 0xFF without the "is it signed?" fight Kotlin's Byte causes.
    private fun bytesOf(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    // The 22 bytes of `known`, written by hand from the layout table. If anyone reorders a field in
    // SosPacket, THIS array no longer matches and the test fails: that is what "locks the layout" means.
    private val knownBytes = bytesOf(
        0x01, // type
        0x01, 0x02, 0x03, 0x04, // messageId
        0x01, // ttl
        0x00, 0x98, 0x96, 0x80, // latE7
        0xFF, 0x67, 0x69, 0x80, // lngE7
        0x0A, 0x0B, 0x0C, 0x0D, // timestamp
        0x11, 0x22, 0x33, 0x44, // senderId
    )

    // Copy of `bytes` with 4 bytes at `offset` replaced, to build packets the constructor would refuse.
    private fun withInt(bytes: ByteArray, offset: Int, value: Int): ByteArray {
        val copy = bytes.copyOf()
        ByteBuffer.wrap(copy).putInt(offset, value)
        return copy
    }

    // ---------- the layout ----------

    @Test fun encodedSizeIsExactly22() {
        assertEquals(22, SosPacket.SIZE)
        assertEquals(22, berlin.encode().size)
    }

    @Test fun firstByteIsTheTypeOne() {
        assertEquals(1, berlin.encode()[0].toInt())
    }

    @Test fun encodeMatchesTheHandWrittenBytes() {
        assertArrayEquals(knownBytes, known.encode())
    }

    @Test fun decodeReadsTheHandWrittenBytes() {
        assertEquals(known, SosPacket.decode(knownBytes))
    }

    // ---------- round trips ----------

    @Test fun roundTripGivesBackAnEqualPacket() {
        assertEquals(berlin, SosPacket.decode(berlin.encode()))
    }

    @Test fun southernAndWesternCoordinatesSurvive() {
        val sydney = berlin.copy(latitude = -33.8688197, longitude = 151.2092955)
        val buenosAires = berlin.copy(latitude = -34.6036844, longitude = -58.3815591)

        assertEquals(sydney, SosPacket.decode(sydney.encode()))
        assertEquals(buenosAires, SosPacket.decode(buenosAires.encode()))
    }

    @Test fun extremeValuesSurvive() {
        val corners = listOf(90.0 to 180.0, 90.0 to -180.0, -90.0 to 180.0, -90.0 to -180.0, 0.0 to 0.0)
        for ((lat, lng) in corners) {
            val extreme = SosPacket(
                type = SosPacket.TYPE_SOS,
                messageId = Int.MAX_VALUE,
                ttl = 255,
                latitude = lat,
                longitude = lng,
                timestampSeconds = SosPacket.MAX_TIMESTAMP_SECONDS,
                senderId = Int.MIN_VALUE,
            )

            assertEquals(extreme, SosPacket.decode(extreme.encode()))
        }
    }

    @Test fun aTimestampPastTheSignedLimitStaysPositive() {
        // 2^31 seconds is January 2038: the moment a SIGNED 32-bit time would wrap to negative.
        val later = berlin.copy(timestampSeconds = 2_147_483_648L)

        assertEquals(2_147_483_648L, SosPacket.decode(later.encode())?.timestampSeconds)
    }

    @Test fun coordinatesLoseLessThanOneE7Step() {
        // 9 decimals in, but the wire keeps 7: the error must stay under 1e-7 degrees (about 1 cm).
        val precise = berlin.copy(latitude = 52.123456789, longitude = -13.987654321)
        val back = SosPacket.decode(precise.encode())!!

        assertTrue(abs(back.latitude - precise.latitude) <= 1e-7)
        assertTrue(abs(back.longitude - precise.longitude) <= 1e-7)
    }

    // ---------- bad bytes are rejected, never a crash ----------

    @Test fun wrongLengthIsRejected() {
        assertNull(SosPacket.decode(ByteArray(0)))
        assertNull(SosPacket.decode(ByteArray(1)))
        assertNull(SosPacket.decode(knownBytes.copyOf(21))) // one byte short
        assertNull(SosPacket.decode(knownBytes.copyOf(23))) // one byte long
        assertNull(SosPacket.decode(knownBytes + knownBytes)) // two packets glued together
    }

    @Test fun unknownTypeIsRejected() {
        assertNull(SosPacket.decode(berlin.copy(type = 0).encode()))
        assertNull(SosPacket.decode(berlin.copy(type = 2).encode()))
        assertNull(SosPacket.decode(berlin.copy(type = 255).encode()))
    }

    @Test fun outOfRangeCoordinatesAreRejected() {
        val validBytes = berlin.encode()

        // Latitude lives at bytes 6-9, longitude at bytes 10-13.
        assertNull(SosPacket.decode(withInt(validBytes, 6, 900_000_001))) // just past +90
        assertNull(SosPacket.decode(withInt(validBytes, 6, -900_000_001))) // just past -90
        assertNull(SosPacket.decode(withInt(validBytes, 6, Int.MAX_VALUE)))
        assertNull(SosPacket.decode(withInt(validBytes, 10, 1_800_000_001))) // just past +180
        assertNull(SosPacket.decode(withInt(validBytes, 10, -1_800_000_001))) // just past -180
        assertNull(SosPacket.decode(withInt(validBytes, 10, Int.MIN_VALUE)))
    }

    @Test fun theLimitsThemselvesAreAccepted() {
        val validBytes = berlin.encode()

        assertNotNull(SosPacket.decode(withInt(validBytes, 6, 900_000_000)))
        assertNotNull(SosPacket.decode(withInt(validBytes, 10, -1_800_000_000)))
    }

    @Test fun randomGarbageNeverCrashesAndAnythingAcceptedEncodesBackToTheSameBytes() {
        val random = Random(42) // fixed seed: a failure can be repeated
        var accepted = 0
        repeat(20_000) {
            val bytes = random.nextBytes(SosPacket.SIZE)
            bytes[0] = 1 // force the type, otherwise 255 of 256 tries die on the first check

            val packet = SosPacket.decode(bytes) // must not throw, whatever the bytes are
            if (packet != null) {
                accepted++
                assertArrayEquals(bytes, packet.encode())
            }
        }
        assertTrue("fuzz never produced a valid packet, the test proves nothing", accepted > 1_000)
    }

    // ---------- the constructor refuses what cannot be sent ----------

    @Test fun theConstructorRefusesValuesThatCannotBeEncoded() {
        assertThrows(IllegalArgumentException::class.java) { berlin.copy(latitude = 90.1) }
        assertThrows(IllegalArgumentException::class.java) { berlin.copy(latitude = Double.NaN) }
        assertThrows(IllegalArgumentException::class.java) { berlin.copy(longitude = -180.1) }
        assertThrows(IllegalArgumentException::class.java) { berlin.copy(ttl = 256) }
        assertThrows(IllegalArgumentException::class.java) { berlin.copy(ttl = -1) }
        assertThrows(IllegalArgumentException::class.java) { berlin.copy(type = 256) }
        assertThrows(IllegalArgumentException::class.java) { berlin.copy(timestampSeconds = -1L) }
        assertThrows(IllegalArgumentException::class.java) {
            berlin.copy(timestampSeconds = SosPacket.MAX_TIMESTAMP_SECONDS + 1)
        }
    }
}
