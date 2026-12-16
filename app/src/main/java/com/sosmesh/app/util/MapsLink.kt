package com.sosmesh.app.util

import java.util.Locale

// One job: turn coordinates into a link your contacts can tap.
object MapsLink {

    fun build(latitude: Double, longitude: Double): String {
        require(latitude in -90.0..90.0) { "latitude out of range" }
        require(longitude in -180.0..180.0) { "longitude out of range" }
        // Locale.US is essential: on a phone set to German or French, the default format writes "22,572600"
        // with a comma, which silently produces a broken link. 6 decimals is about 10 cm, plenty.
        return "https://maps.google.com/?q=%.6f,%.6f".format(Locale.US, latitude, longitude)
    }
}
