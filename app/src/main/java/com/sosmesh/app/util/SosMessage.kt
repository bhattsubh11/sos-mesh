package com.sosmesh.app.util

import com.sosmesh.app.location.LocationFix

// One job: write the text your contacts receive. Pure Kotlin, so a PC can test every wording.
//
// Why plain English letters only: one SMS holds 160 of them. A single special character (an emoji,
// a curly quote) switches the whole SMS to another encoding that holds only 70, and it would be split.
object SosMessage {

    // null means "we could not get a position". The message is still worth sending.
    fun build(fix: LocationFix?): String {
        if (fix == null) return "I need help! My location is not available."

        val link = MapsLink.build(fix.latitude, fix.longitude)
        // Be honest about old positions, so helpers know you may have moved since.
        val label = if (fix.isLastKnown) "My last known location" else "My location"
        return "I need help! $label: $link"
    }
}
