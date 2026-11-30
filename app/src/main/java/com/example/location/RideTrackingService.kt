package com.example.location

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.DawnRideApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.TrackPointEntity
import com.example.data.repository.SaveRideOutcome
import com.example.data.worker.RideBackupWorker
import com.example.domain.GeoCoordinate
import com.example.domain.PlanEntitlementResolver
import com.example.domain.RouteComparator
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class RideTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    @Volatile
    private var historicalPointsCache: List<TrackPointEntity> = emptyList()

    private var isLocationUpdatesActive = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            val app = application as DawnRideApplication
            val currentState = app.container.trackingStateHolder.state.value
            if (currentState.status is TrackingStatus.Idle) return

            val coordinate = GeoCoordinate(
                latitude = location.latitude,
                longitude = location.longitude,
            )
            val isNewRoad = RouteComparator.isUnexploredCoordinate(
                candidate = coordinate,
                historicalPoints = historicalPointsCache,
            )
            val newPoint = TrackPointEntity(
                rideId = 0L,
                sequenceIndex = currentState.livePoints.size,
                latitude = coordinate.latitude,
                longitude = coordinate.longitude,
                isNewRoad = isNewRoad,
                recordedAtMillis = System.currentTimeMillis(),
            )

            app.container.trackingStateHolder.appendPoint(newPoint)
            updateNotification(
                vehicleName = currentState.activeVehicleName,
                hasNewRoad = currentState.hasDetectedNewRoad || isNewRoad,
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_STOP -> handleStopAndSave()
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        val vehicleId = intent.getLongExtra(EXTRA_VEHICLE_ID, 0L)
        val vehicleName = intent.getStringExtra(EXTRA_VEHICLE_NAME).orEmpty().ifBlank { "Motorcycle" }
        val vehicleColorIndex = intent.getIntExtra(EXTRA_VEHICLE_COLOR_INDEX, 0)
        val planName = intent.getStringExtra(EXTRA_PLAN_TIER) ?: PlanTier.FREE.name
        val planTier = runCatching { PlanTier.valueOf(planName) }.getOrDefault(PlanTier.FREE)

        val notification = buildNotification(vehicleName = vehicleName, hasNewRoad = false)
        startForegroundCompat(notification)

        if (!hasLocationPermission()) {
            val app = application as DawnRideApplication
            app.container.trackingStateHolder.reportError("Location permission denied")
            stopForegroundAndSelf()
            return
        }

        val app = application as DawnRideApplication
        app.container.trackingStateHolder.beginSession(
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            vehicleColorIndex = vehicleColorIndex,
            planTier = planTier,
            startedAtMillis = System.currentTimeMillis(),
        )

        serviceScope.launch {
            val rider = app.container.riderRepository.getRiderOrDefault()
            val entitlement = PlanEntitlementResolver.resolve(rider)
            historicalPointsCache = app.container.rideRepository
                .getHistoricalPointsForComparison(plan = entitlement.effectivePlan)
        }

        startLocationUpdates()
    }

    private fun startLocationUpdates() {
        if (isLocationUpdatesActive) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MS)
            .setMinUpdateIntervalMillis(MIN_UPDATE_INTERVAL_MS)
            .setMinUpdateDistanceMeters(MIN_UPDATE_DISTANCE_METERS)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper(),
            )
            isLocationUpdatesActive = true
        } catch (_: SecurityException) {
            val app = application as DawnRideApplication
            app.container.trackingStateHolder.reportError("Location permission unavailable")
            stopForegroundAndSelf()
        }
    }

    private fun handleStopAndSave() {
        if (isLocationUpdatesActive) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
            isLocationUpdatesActive = false
        }

        val app = application as DawnRideApplication
        val trackingStateHolder = app.container.trackingStateHolder
        val snapshot = trackingStateHolder.state.value
        trackingStateHolder.resetToIdle()

        if (snapshot.livePoints.isNotEmpty() && snapshot.startedAtMillis > 0L) {
            serviceScope.launch {
                try {
                    val outcome = app.container.rideRepository.attemptSaveCompletedRide(
                        vehicleId = snapshot.activeVehicleId,
                        vehicleName = snapshot.activeVehicleName,
                        vehicleColorIndex = snapshot.activeVehicleColorIndex,
                        startedAtMillis = snapshot.startedAtMillis,
                        endedAtMillis = System.currentTimeMillis(),
                        points = snapshot.livePoints,
                        trackingStateHolder = trackingStateHolder,
                    )
                    if (outcome is SaveRideOutcome.Saved) {
                        val rider = app.container.riderRepository.getRiderOrDefault()
                        val entitlement = PlanEntitlementResolver.resolve(rider)
                        if (entitlement.canUseCloudBackup) {
                            RideBackupWorker.enqueue(applicationContext)
                        }
                    }
                } finally {
                    stopForegroundAndSelf()
                }
            }
        } else {
            stopForegroundAndSelf()
        }
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.tracking_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.tracking_channel_description)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(vehicleName: String, hasNewRoad: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(
            NOTIFICATION_ID,
            buildNotification(vehicleName = vehicleName, hasNewRoad = hasNewRoad),
        )
    }

    private fun buildNotification(vehicleName: String, hasNewRoad: Boolean): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = createStopIntent(this)
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val statusDetail = if (hasNewRoad) {
            "$vehicleName: New road detected"
        } else {
            vehicleName
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.tracking_notification_title))
            .setContentText(statusDetail)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppPendingIntent)
            .addAction(0, getString(R.string.tracking_notification_stop), stopPendingIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        if (isLocationUpdatesActive) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
            isLocationUpdatesActive = false
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "ride_tracking_channel"
        private const val NOTIFICATION_ID = 1001
        private const val UPDATE_INTERVAL_MS = 3_000L
        private const val MIN_UPDATE_INTERVAL_MS = 1_500L
        private const val MIN_UPDATE_DISTANCE_METERS = 5f

        const val ACTION_START = "com.example.location.ACTION_START_TRACKING"
        const val ACTION_STOP = "com.example.location.ACTION_STOP_TRACKING"
        const val EXTRA_VEHICLE_ID = "extra_vehicle_id"
        const val EXTRA_VEHICLE_NAME = "extra_vehicle_name"
        const val EXTRA_VEHICLE_COLOR_INDEX = "extra_vehicle_color_index"
        const val EXTRA_PLAN_TIER = "extra_plan_tier"

        fun createStartIntent(
            context: Context,
            vehicleId: Long,
            vehicleName: String,
            vehicleColorIndex: Int,
            planTier: PlanTier,
        ): Intent = Intent(context, RideTrackingService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_VEHICLE_ID, vehicleId)
            putExtra(EXTRA_VEHICLE_NAME, vehicleName)
            putExtra(EXTRA_VEHICLE_COLOR_INDEX, vehicleColorIndex)
            putExtra(EXTRA_PLAN_TIER, planTier.name)
        }

        fun createStopIntent(context: Context): Intent =
            Intent(context, RideTrackingService::class.java).apply {
                action = ACTION_STOP
            }
    }
}
