package com.sosmesh.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

// The real implementation, using Google Play services. It works without internet (GPS satellites),
// although the first fix can then be slower, especially indoors.
class FusedLocationProvider(context: Context) : LocationProvider {

    private val appContext = context.applicationContext
    private val client = LocationServices.getFusedLocationProviderClient(appContext)

    override fun isLocationEnabled(): Boolean {
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return LocationManagerCompat.isLocationEnabled(manager)
    }

    // The permission is checked by the caller before this runs; SecurityException is still caught
    // because the user can revoke it at any moment.
    @SuppressLint("MissingPermission")
    override suspend fun currentFix(): LocationFix? = try {
        freshFix() ?: lastKnownFix()
    } catch (e: SecurityException) {
        null
    } catch (e: com.google.android.gms.common.api.ApiException) {
        null // Play services unavailable or location settings refused the request
    }

    // Never wait forever in an emergency: give up after 10 seconds.
    @SuppressLint("MissingPermission")
    private suspend fun freshFix(): LocationFix? = withTimeoutOrNull(10_000) {
        val cancel = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancel.token).await(cancel)?.toFix()
    }

    @SuppressLint("MissingPermission")
    private suspend fun lastKnownFix(): LocationFix? {
        val last = client.lastLocation.await() ?: return null
        // elapsedRealtime cannot be changed by the user or the network, unlike the wall clock.
        val ageMillis = (SystemClock.elapsedRealtimeNanos() - last.elapsedRealtimeNanos) / 1_000_000
        return if (isRecentEnough(ageMillis)) last.toFix(isLastKnown = true) else null
    }

    private fun Location.toFix(isLastKnown: Boolean = false) =
        LocationFix(latitude, longitude, if (hasAccuracy()) accuracy else null, isLastKnown)
}
