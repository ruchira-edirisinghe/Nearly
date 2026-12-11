package app.nearly.tracking

import android.annotation.SuppressLint
import android.content.Context
import app.nearly.data.GeoPoint
import app.nearly.ui.screens.Perms
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

object LocationOnce {
    /** Best quick guess of where the phone is: a fresh fix if one comes within a few seconds, else the last known. */
    @SuppressLint("MissingPermission")
    suspend fun get(context: Context): GeoPoint? {
        if (!Perms.location(context)) return null
        val client = LocationServices.getFusedLocationProviderClient(context)
        val fresh = withTimeoutOrNull(8_000) {
            runCatching {
                client.getCurrentLocation(
                    CurrentLocationRequest.Builder()
                        .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                        .setMaxUpdateAgeMillis(60_000)
                        .build(),
                    null,
                ).await()
            }.getOrNull()
        }
        val loc = fresh ?: runCatching { client.lastLocation.await() }.getOrNull()
        return loc?.let { GeoPoint(it.latitude, it.longitude) }
    }
}
