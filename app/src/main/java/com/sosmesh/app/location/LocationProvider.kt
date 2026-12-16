package com.sosmesh.app.location

// A position. isLastKnown = true means "not measured just now", so the UI and SOS text can say so.
data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val isLastKnown: Boolean = false,
)

// An INTERFACE says WHAT we need, not HOW. The app uses FusedLocationProvider (real GPS);
// tests use a fake, so they can simulate "no signal" or "location switched off" on a PC.
interface LocationProvider {
    fun isLocationEnabled(): Boolean

    // null = we could not get a trustworthy position.
    suspend fun currentFix(): LocationFix?
}

// The rule for old positions: an old location could send help to the wrong place.
const val MAX_LAST_KNOWN_AGE_MILLIS = 5 * 60 * 1000L

fun isRecentEnough(ageMillis: Long): Boolean = ageMillis in 0..MAX_LAST_KNOWN_AGE_MILLIS
