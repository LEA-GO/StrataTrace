package za.co.stratatrace.mobile.ui.feature.portfolio

import android.Manifest
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

/** Requests one foreground fix. No continuous background location tracking. */
@Composable
internal fun rememberDeviceLocationAction(
    onLocation: (Double, Double) -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val latestLocation = rememberUpdatedState(onLocation)
    val latestError = rememberUpdatedState(onError)

    fun getFix() {
        val fine = ContextCompat.checkSelfPermission(context,
            Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context,
            Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            latestError.value("Location permission is required. Allow it in Android settings and retry.")
            return
        }
        val locationManager = context.getSystemService(LocationManager::class.java)
        if (locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) != true &&
            locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) != true) {
            latestError.value("Turn on Location in your phone settings and try again.")
            return
        }
        try {
            val token = CancellationTokenSource()
            val provider = LocationServices.getFusedLocationProviderClient(context)
            provider.getCurrentLocation(
                if (fine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                token.token
            ).addOnSuccessListener { fix ->
                if (fix != null && fix.latitude in -90.0..90.0 && fix.longitude in -180.0..180.0) {
                    latestLocation.value(fix.latitude, fix.longitude)
                } else {
                    latestError.value("No location fix available. Move outdoors, enable precise location, or enter coordinates manually.")
                }
            }.addOnFailureListener { error ->
                latestError.value("Could not obtain location: ${error.localizedMessage ?: "location service unavailable"}")
            }
        } catch (error: SecurityException) {
            latestError.value("Location access was denied. Check StrataTrace permissions.")
        } catch (error: Exception) {
            latestError.value("Location service unavailable. Try again or enter coordinates manually.")
        }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) getFix()
        else latestError.value("Location permission denied. You can still enter structure coordinates manually.")
    }
    return {
        val allowed = listOf(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION).any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allowed) getFix() else launcher.launch(arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
        ))
    }
}
