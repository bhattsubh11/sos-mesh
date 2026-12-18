package com.sosmesh.app.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

object Permissions {
    // Asked together: the user may answer "Precise" or "Approximate".
    val LOCATION = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    // Approximate alone is still useful, so ANY of the two counts.
    fun hasLocation(context: Context): Boolean =
        LOCATION.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    // Asked together. READ_PHONE_STATE is here because some phones refuse to send a text without it.
    val SMS = arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.READ_PHONE_STATE)

    // Everything we ask for was allowed. Decides what the permission screen shows.
    fun hasSms(context: Context): Boolean = SMS.all { isGranted(context, it) }

    // Is it worth trying to send? Only SEND_SMS is essential: most phones do not need the other one, so an
    // SOS is never blocked over it. If a phone does refuse, the result screen offers another way.
    fun canTrySms(context: Context): Boolean = isGranted(context, Manifest.permission.SEND_SMS)

    private fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
