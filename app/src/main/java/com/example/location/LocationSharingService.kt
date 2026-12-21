package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Geocoder
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.FirestoreFamilyRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground location service providing automatic background location updates
 * when the user grants foreground + background location permission and enables sharing.
 */
class LocationSharingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedClient: FusedLocationProviderClient
    private var activeFamilyId: String? = null
    private var callback: LocationCallback? = null

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTracking()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                activeFamilyId = intent.getStringExtra(EXTRA_FAMILY_ID)
                if (!hasForegroundLocationPermission(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundWithNotification()
                startTracking()
            }
        }
        return START_STICKY
    }

    private fun startForegroundWithNotification() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startTracking() {
        if (!hasForegroundLocationPermission(this)) return
        callback?.let { fusedClient.removeLocationUpdates(it) }

        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 5 * 60_000L)
            .setMinUpdateIntervalMillis(60_000L)
            .setMinUpdateDistanceMeters(30f)
            .build()

        val locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val familyId = activeFamilyId
                if (!familyId.isNullOrBlank() && Firebase.auth.currentUser != null) {
                    serviceScope.launch {
                        val place = resolvePlaceLabel(loc.latitude, loc.longitude)
                        runCatching {
                            FirestoreFamilyRepository(applicationContext).updateMyLocation(
                                familyId = familyId,
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                placeLabel = place,
                                accuracyMeters = loc.accuracy.toDouble(),
                                sharingEnabled = true
                            )
                        }.onFailure { err ->
                            Log.w("LocationService", "Failed to publish location: ${err.message}")
                        }
                    }
                }
            }
        }

        callback = locationCallback
        try {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            Log.w("LocationService", "Location permission revoked: ${e.message}")
            stopSelf()
        }
    }

    private fun stopTracking() {
        callback?.let { fusedClient.removeLocationUpdates(it) }
        callback = null
    }

    @Suppress("DEPRECATION")
    private fun resolvePlaceLabel(lat: Double, lon: Double): String {
        return try {
            val geocoder = Geocoder(this, Locale.JAPAN)
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            listOfNotNull(addr?.subLocality ?: addr?.locality, addr?.thoroughfare)
                .joinToString(" ")
                .ifBlank { "現在地" }
                .take(80)
        } catch (_: Exception) {
            "現在地"
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.location_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.location_channel_desc)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.location_notification_title))
            .setContentText(getString(R.string.location_notification_body))
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        stopTracking()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "location_sharing"
        private const val NOTIFICATION_ID = 2048
        const val ACTION_START = "com.example.location.START"
        const val ACTION_STOP = "com.example.location.STOP"
        const val EXTRA_FAMILY_ID = "extra_family_id"

        fun hasForegroundLocationPermission(context: Context): Boolean {
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
            return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
        }

        fun hasBackgroundLocationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_BACKGROUND_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        }

        fun start(context: Context, familyId: String) {
            if (!hasForegroundLocationPermission(context)) return
            val intent = Intent(context, LocationSharingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_FAMILY_ID, familyId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LocationSharingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        @SuppressLint("MissingPermission")
        fun fetchCurrentLocationOnce(
            context: Context,
            onResult: (lat: Double, lon: Double, accuracy: Double, label: String) -> Unit,
            onError: (String) -> Unit
        ) {
            if (!hasForegroundLocationPermission(context)) {
                onError("位置情報の権限が許可されていません。")
                return
            }
            val client = LocationServices.getFusedLocationProviderClient(context)
            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { location ->
                    if (location != null) {
                        val label = resolveLabelSafe(context, location.latitude, location.longitude)
                        onResult(location.latitude, location.longitude, location.accuracy.toDouble(), label)
                    } else {
                        client.lastLocation
                            .addOnSuccessListener { last ->
                                if (last != null) {
                                    val label = resolveLabelSafe(context, last.latitude, last.longitude)
                                    onResult(last.latitude, last.longitude, last.accuracy.toDouble(), label)
                                } else {
                                    onError("現在地を取得できませんでした。屋外やGPS設定をご確認ください。")
                                }
                            }
                            .addOnFailureListener { e ->
                                onError(e.localizedMessage ?: "現在地の取得に失敗しました。")
                            }
                    }
                }
                .addOnFailureListener { e ->
                    onError(e.localizedMessage ?: "現在地の取得に失敗しました。")
                }
        }

        @Suppress("DEPRECATION")
        private fun resolveLabelSafe(context: Context, lat: Double, lon: Double): String {
            return try {
                val geocoder = Geocoder(context, Locale.JAPAN)
                val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                listOfNotNull(addr?.subLocality ?: addr?.locality, addr?.thoroughfare)
                    .joinToString(" ")
                    .ifBlank { "現在地" }
                    .take(80)
            } catch (_: Exception) {
                "現在地"
            }
        }
    }
}
