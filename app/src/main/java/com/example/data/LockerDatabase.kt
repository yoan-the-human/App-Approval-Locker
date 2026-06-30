package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Database
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "locked_apps")
data class LockedApp(
    @PrimaryKey val packageName: String,
    val appName: String,
    val lockedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "approval_requests")
data class ApprovalRequest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val requestReason: String, // Yoan's core request text
    val benefit1: String,
    val benefit2: String,
    val benefit3: String,
    val status: String, // "PENDING", "APPROVED", "DENIED", "EXPIRED"
    val timestamp: Long = System.currentTimeMillis(),
    val requestedDurationMinutes: Int = 15,
    val isExtension: Boolean = false
)

@Dao
interface LockerDao {
    @Query("SELECT * FROM locked_apps ORDER BY lockedAt DESC")
    fun getLockedAppsFlow(): Flow<List<LockedApp>>

    @Query("SELECT * FROM locked_apps")
    suspend fun getLockedAppsSync(): List<LockedApp>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun lockApp(app: LockedApp)

    @Query("DELETE FROM locked_apps WHERE packageName = :packageName")
    suspend fun unlockApp(packageName: String)

    @Query("SELECT EXISTS(SELECT 1 FROM locked_apps WHERE packageName = :packageName LIMIT 1)")
    suspend fun isAppLocked(packageName: String): Boolean

    // Approval Request queries
    @Query("SELECT * FROM approval_requests ORDER BY timestamp DESC")
    fun getApprovalRequestsFlow(): Flow<List<ApprovalRequest>>

    @Query("SELECT * FROM approval_requests WHERE packageName = :packageName AND status = 'APPROVED' AND timestamp > :sinceTimestamp LIMIT 1")
    suspend fun getRecentApprovedRequest(packageName: String, sinceTimestamp: Long): ApprovalRequest?

    @Query("SELECT * FROM approval_requests WHERE packageName = :packageName AND status = 'APPROVED' LIMIT 1")
    suspend fun getActiveApprovedRequest(packageName: String): ApprovalRequest?

    @Query("SELECT * FROM approval_requests WHERE packageName = :packageName AND status = 'PENDING' LIMIT 1")
    suspend fun getPendingRequest(packageName: String): ApprovalRequest?

    @Query("SELECT * FROM approval_requests WHERE status = 'APPROVED'")
    suspend fun getActiveApprovedRequests(): List<ApprovalRequest>

    @Query("UPDATE approval_requests SET status = 'EXPIRED' WHERE packageName = :packageName AND status = 'APPROVED'")
    suspend fun revokeApprovals(packageName: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApprovalRequest(request: ApprovalRequest): Long

    @Query("UPDATE approval_requests SET status = :status, timestamp = :timestamp WHERE id = :requestId")
    suspend fun updateRequestStatus(requestId: Long, status: String, timestamp: Long)

    @Query("UPDATE approval_requests SET status = 'PENDING', requestedDurationMinutes = :minutes, isExtension = 1, timestamp = :timestamp WHERE id = :id")
    suspend fun requestExtension(id: Long, minutes: Int, timestamp: Long)

    @Query("DELETE FROM approval_requests WHERE id = :id")
    suspend fun deleteRequestById(id: Long)
}

@Database(entities = [LockedApp::class, ApprovalRequest::class], version = 2, exportSchema = false)
abstract class LockerDatabase : RoomDatabase() {
    abstract val lockerDao: LockerDao
}
