package com.sosmesh.app.packet

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToLong

// MODEL: one SOS alert as exactly 22 bytes, the same on every phone.
//
// Why bytes and not text or JSON: a nearby-phone link (and later maybe Bluetooth LE or LoRa) can only
// carry a few dozen bytes. The price is that sender and receiver must agree on the layout EXACTLY,
// so the layout is written down once, here, and locked by SosPacketTest.
//
// Layout (big-endian: the biggest byte of a number comes first, like writing 1,234 not 4,321):
//   byte  0      type       1 = SOS
//   bytes 1-4    messageId  random per SOS, so a receiver can ignore a repeat of the same alert
//   byte  5      ttl        hops left. Always 1 for now; the byte is reserved for a future multi-hop mesh
//   bytes 6-9    latE7      latitude  x 10,000,000, as a signed Int
//   bytes 10-13  lngE7      longitude x 10,000,000, as a signed Int
//   bytes 14-17  timestamp  Unix SECONDS, unsigned (works until the year 2106)
//   bytes 18-21  senderId   random id of this phone (never the phone number: nothing personal on the air)
//
// FUTURE: extra data (battery %, a short text) would go AFTER senderId as a "payload". Do not just
// make the packet longer: an old phone rejects any length but 22. Use a new type number (say 2) so old
// and new phones can tell the two layouts apart.
//
// This is NOT encrypted and NOT signed (see SECURITY.md): anyone nearby could read or forge one.
data class SosPacket(
    // Fields that live in ONE byte on the wire are Ints here (0..255). A Kotlin Byte is signed
    // (-128..127), which is confusing, so we only convert at the very edge, in encode/decode.
    val type: Int,
    val messageId: Int,
    val ttl: Int,
    // In memory we keep friendly degrees (Double). Only encode/decode turn them into whole numbers.
    val latitude: Double,
    val longitude: Double,
    // Seconds, not milliseconds: 4 bytes of milliseconds would overflow in weeks. A Long in memory
    // because an unsigned 32-bit number does not fit in a Kotlin Int (max 2.1 billion).
    val timestampSeconds: Long,
    val senderId: Int,
) {
    // A packet that cannot be written to the wire must not exist at all. Failing here, loudly, beats
    // silently sending a wrong location (e.g. 91 degrees) to someone who is trying to find you.
    // (NaN fails the coordinate checks too, because "NaN in range" is always false.)
    init {
        require(type in 0..MAX_BYTE) { "type must fit in one byte (0..$MAX_BYTE), was $type" }
        require(ttl in 0..MAX_BYTE) { "ttl must fit in one byte (0..$MAX_BYTE), was $ttl" }
        require(latitude in -90.0..90.0) { "latitude must be -90..90, was $latitude" }
        require(longitude in -180.0..180.0) { "longitude must be -180..180, was $longitude" }
        require(timestampSeconds in 0L..MAX_TIMESTAMP_SECONDS) {
            "timestampSeconds must fit in 4 unsigned bytes (0..$MAX_TIMESTAMP_SECONDS), was $timestampSeconds"
        }
    }

    // Turn this packet into its 22 bytes. ByteBuffer writes each number in the order we pick
    // (BIG_ENDIAN, set explicitly so nobody has to remember the default). Each call moves the write
    // position forward, so the order of these lines IS the layout above.
    fun encode(): ByteArray = ByteBuffer.allocate(SIZE)
        .order(ByteOrder.BIG_ENDIAN)
        .put(type.toByte())
        .putInt(messageId)
        .put(ttl.toByte())
        .putInt(toE7(latitude))
        .putInt(toE7(longitude))
        // toInt() keeps the low 32 bits, which is exactly the unsigned 4-byte pattern we want.
        .putInt(timestampSeconds.toInt())
        .putInt(senderId)
        .array()

    companion object {
        const val SIZE = 22
        const val TYPE_SOS = 1
        const val MAX_BYTE = 255
        const val MAX_TIMESTAMP_SECONDS = 4_294_967_295L // 0xFFFFFFFF

        // Why whole numbers: a Double on the wire would be 8 bytes each and could round differently
        // on another device. 10,000,000 steps per degree gives about 1 cm, and 180 x 1e7 = 1.8 billion
        // still fits in a signed Int (max 2.1 billion).
        private const val E7 = 10_000_000.0
        private const val MAX_LAT_E7 = 900_000_000
        private const val MAX_LNG_E7 = 1_800_000_000

        private fun toE7(degrees: Double): Int = (degrees * E7).roundToLong().toInt()

        // Read 22 bytes back into a packet, or return null if they are not a valid SOS packet.
        // Bytes arrive from the air, so we must expect garbage: this function NEVER throws.
        // It checks everything BEFORE building the packet, because the constructor would throw.
        fun decode(bytes: ByteArray): SosPacket? {
            if (bytes.size != SIZE) return null

            // Read in exactly the same order encode() wrote.
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
            // "and 0xFF" turns a signed byte (-128..127) back into 0..255.
            val type = buffer.get().toInt() and MAX_BYTE
            val messageId = buffer.getInt()
            val ttl = buffer.get().toInt() and MAX_BYTE
            val latE7 = buffer.getInt()
            val lngE7 = buffer.getInt()
            // Same trick for 4 bytes: widen to Long first, then cut off the sign bits.
            val timestampSeconds = buffer.getInt().toLong() and MAX_TIMESTAMP_SECONDS
            val senderId = buffer.getInt()

            if (type != TYPE_SOS) return null
            if (latE7 !in -MAX_LAT_E7..MAX_LAT_E7) return null
            if (lngE7 !in -MAX_LNG_E7..MAX_LNG_E7) return null

            return SosPacket(
                type = type,
                messageId = messageId,
                ttl = ttl,
                latitude = latE7 / E7,
                longitude = lngE7 / E7,
                timestampSeconds = timestampSeconds,
                senderId = senderId,
            )
        }
    }
}
