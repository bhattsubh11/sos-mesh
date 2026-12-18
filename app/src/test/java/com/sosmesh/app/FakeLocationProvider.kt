package com.sosmesh.app

import com.sosmesh.app.location.LocationFix
import com.sosmesh.app.location.LocationProvider
import kotlinx.coroutines.CompletableDeferred

// A pretend GPS that the test controls: it can be "off", and it answers only when we tell it to.
// Shared by the LocationViewModel and SosViewModel tests.
class FakeLocationProvider(var enabled: Boolean = true) : LocationProvider {
    var answer = CompletableDeferred<LocationFix?>()
    override fun isLocationEnabled() = enabled
    override suspend fun currentFix() = answer.await()
}
