package com.example.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.Flow

data class AppItem(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val isLocked: Boolean = false
)

class LockerRepository(private val lockerDao: LockerDao) {

    val lockedAppsFlow: Flow<List<LockedApp>> = lockerDao.getLockedAppsFlow()
    val approvalRequestsFlow: Flow<List<ApprovalRequest>> = lockerDao.getApprovalRequestsFlow()

    suspend fun lockApp(packageName: String, appName: String) {
        lockerDao.lockApp(LockedApp(packageName, appName))
    }

    suspend fun unlockApp(packageName: String) {
        lockerDao.unlockApp(packageName)
    }

    suspend fun isAppLocked(packageName: String): Boolean {
        return lockerDao.isAppLocked(packageName)
    }

    suspend fun createApprovalRequest(
        packageName: String,
        appName: String,
        requestReason: String,
        benefit1: String,
        benefit2: String,
        benefit3: String
    ): Long {
        val request = ApprovalRequest(
            packageName = packageName,
            appName = appName,
            requestReason = requestReason,
            benefit1 = benefit1,
            benefit2 = benefit2,
            benefit3 = benefit3,
            status = "PENDING"
        )
        return lockerDao.insertApprovalRequest(request)
    }

    suspend fun updateRequestStatus(id: Long, status: String) {
        lockerDao.updateRequestStatus(id, status)
    }

    suspend fun deleteRequest(id: Long) {
        lockerDao.deleteRequestById(id)
    }

    suspend fun hasRecentApproval(packageName: String): Boolean {
        // Checking for any approved request regardless of timestamp (time-based expiration removed)
        return lockerDao.getActiveApprovedRequest(packageName) != null
    }

    suspend fun revokeApprovals(packageName: String) {
        lockerDao.revokeApprovals(packageName)
    }

    fun getInstalledApps(context: Context): List<AppItem> {
        val pm = context.packageManager
        val packages = pm.getInstalledPackages(0)
        val appList = mutableListOf<AppItem>()

        for (pkg in packages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg.packageName)
            if (launchIntent != null && pkg.packageName != context.packageName) {
                val appName = pkg.applicationInfo?.loadLabel(pm)?.toString() ?: pkg.packageName
                val isSystem = pkg.applicationInfo?.let { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 } ?: false
                appList.add(
                    AppItem(
                        packageName = pkg.packageName,
                        appName = appName,
                        isSystemApp = isSystem
                    )
                )
            }
        }
        return appList.sortedBy { it.appName.lowercase() }
    }
}
