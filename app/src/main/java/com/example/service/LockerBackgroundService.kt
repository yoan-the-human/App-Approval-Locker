package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MyApplication
import com.example.LockerActivity
import com.example.data.LockerRepository
import kotlinx.coroutines.*

class LockerBackgroundService : Service() {

    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private var checkLoopJob: Job? = null
    
    private lateinit var repository: LockerRepository
    private var lastEventQueryTime = System.currentTimeMillis()

    override fun onCreate() {
        super.onCreate()
        repository = (application as MyApplication).repository
        startForegroundNotification()
        startCheckLoop()
    }

    private fun startForegroundNotification() {
        val channelId = "sego_app_locker_channel"
        val channelName = "App Approval Protection Service"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val chan = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_LOW)
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(chan)
        }

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Sego Locker Active")
            .setContentText("Monitoring locked applications for approval letters.")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

        startForeground(101, notification)
    }

    private suspend fun checkAndRevokeClosedApps() {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val now = System.currentTimeMillis()
        // Query from last query time (with 2 seconds overlap to prevent missing events) up to now
        val startTime = maxOf(now - 10 * 60 * 1000, lastEventQueryTime - 2000)
        lastEventQueryTime = now

        val events = usm.queryEvents(startTime, now)
        val event = android.app.usage.UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            // eventType 10 is TASK_REMOVED (swiped away from recents)
            if (event.eventType == 10) {
                val pkg = event.packageName
                if (pkg != null && pkg != packageName) {
                    repository.revokeApprovals(pkg)
                }
            }
        }
    }

    private fun startCheckLoop() {
        checkLoopJob = serviceScope.launch {
            while (isActive) {
                delay(900)
                try {
                    // Check for swiped away (closed) apps and revoke their approvals
                    checkAndRevokeClosedApps()

                    val foregroundPkg = getForegroundPackage()
                    if (foregroundPkg != null) {
                        if (foregroundPkg != packageName) {
                            val isLocked = repository.isAppLocked(foregroundPkg)
                            if (isLocked) {
                                val hasApproved = repository.hasRecentApproval(foregroundPkg)
                                if (!hasApproved) {
                                    val intent = Intent(this@LockerBackgroundService, LockerActivity::class.java).apply {
                                        putExtra("PACKAGE_NAME", foregroundPkg)
                                        val pm = packageManager
                                        val appLabel = try {
                                            val ai = pm.getApplicationInfo(foregroundPkg, 0)
                                            pm.getApplicationLabel(ai).toString()
                                        } catch (e: Exception) {
                                            foregroundPkg
                                        }
                                        putExtra("APP_NAME", appLabel)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    }
                                    startActivity(intent)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private fun getForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val time = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, time - 1000 * 10, time)
        if (!stats.isNullOrEmpty()) {
            var selectedStats = stats[0]
            for (s in stats) {
                if (s.lastTimeUsed > selectedStats.lastTimeUsed) {
                    selectedStats = s
                }
            }
            return selectedStats.packageName
        }
        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? {
         return null
    }

    override fun onDestroy() {
        super.onDestroy()
        checkLoopJob?.cancel()
        serviceJob.cancel()
    }
}
