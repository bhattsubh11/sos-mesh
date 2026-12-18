package com.sosmesh.app.packet

import com.sosmesh.app.location.LocationFix

// MODEL: turns "what the phone knows right now" into a SosPacket.
//
// It is PURE: it never asks the clock, never rolls a random number, never reads the disk. The time and
// both ids are handed in. Why: a test can then say "at this exact moment, with these ids, the packet
// must be exactly this", with no luck and no waiting. The ViewModel is the one that asks the real
// clock and the real random source, and passes the answers here.
object SosPacketFactory {

    // Always 1 for now: nobody forwards packets yet. The byte is reserved for a future multi-hop mesh.
    const val DEFAULT_TTL = 1

    // Only a real fix makes a packet: "no location" alerts stay SMS-only, so there is no overload for null.
    // Accuracy and "last known" are not in the 22 bytes (there is no room), so the fix gives only its two numbers.
    //
    // Throws IllegalArgumentException if the fix is impossible (a GPS glitch such as latitude 91): the
    // SosPacket constructor refuses it. The caller decides what to do (the ViewModel carries on with SMS only).
    fun fromFix(fix: LocationFix, senderId: Int, nowMillis: Long, messageId: Int): SosPacket = SosPacket(
        type = SosPacket.TYPE_SOS,
        messageId = messageId,
        ttl = DEFAULT_TTL,
        latitude = fix.latitude,
        longitude = fix.longitude,
        // The packet counts SECONDS (4 bytes of milliseconds would overflow in weeks). Whole-number division
        // simply drops the leftover milliseconds, which is what "Unix time in seconds" means.
        timestampSeconds = nowMillis / 1000,
        senderId = senderId,
    )
}
