package com.example.admin.mfs

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

object MfsSmsSyncStatus {
    const val PENDING = "PENDING"
    const val SYNCED = "SYNCED"
    const val FAILED = "FAILED"
}

/**
 * Offline Room queue storing ONLY parsed metadata from verified trusted bKash/Nagad SMS.
 * Untrusted or personal SMS are NEVER stored here.
 */
@Entity(
    tableName = "queued_mfs_sms",
    indices = [Index(value = ["dedupeKey"], unique = true)],
)
data class QueuedMfsSmsEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0L,
    val dedupeKey: String, // "${provider}_${trxId}"
    val provider: String, // "BKASH" or "NAGAD"
    val senderAddress: String,
    val trxId: String,
    val amountBdt: Double,
    val referenceCode: String,
    val receivedAtMs: Long,
    val syncStatus: String = MfsSmsSyncStatus.PENDING,
    val retryCount: Int = 0,
    val lastError: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class MfsQueueCounts(
    val pending: Int = 0,
    val synced: Int = 0,
    val failed: Int = 0,
)

@Dao
interface MfsSmsDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: QueuedMfsSmsEntity): Long

    @Query("SELECT * FROM queued_mfs_sms WHERE syncStatus = 'PENDING' OR (syncStatus = 'FAILED' AND retryCount < 6) ORDER BY receivedAtMs ASC LIMIT 50")
    suspend fun getRetryableBatch(): List<QueuedMfsSmsEntity>

    @Query("UPDATE queued_mfs_sms SET syncStatus = :status, retryCount = :retryCount, lastError = :lastError WHERE localId IN (:ids)")
    suspend fun updateStatusBatch(ids: List<Long>, status: String, retryCount: Int, lastError: String)

    @Query("UPDATE queued_mfs_sms SET syncStatus = 'SYNCED', lastError = '' WHERE localId IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    @Query("UPDATE queued_mfs_sms SET syncStatus = 'FAILED', retryCount = retryCount + 1, lastError = :error WHERE localId IN (:ids)")
    suspend fun markFailedIncrement(ids: List<Long>, error: String)

    @Query("UPDATE queued_mfs_sms SET syncStatus = 'PENDING', retryCount = 0, lastError = '' WHERE syncStatus = 'FAILED'")
    suspend fun resetFailedToPending(): Int

    @Query("SELECT COUNT(*) FROM queued_mfs_sms WHERE syncStatus = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM queued_mfs_sms WHERE syncStatus = 'SYNCED'")
    fun observeSyncedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM queued_mfs_sms WHERE syncStatus = 'FAILED'")
    fun observeFailedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM queued_mfs_sms WHERE syncStatus = 'PENDING'")
    suspend fun countPending(): Int

    @Query("SELECT COUNT(*) FROM queued_mfs_sms WHERE syncStatus = 'SYNCED'")
    suspend fun countSynced(): Int

    @Query("SELECT COUNT(*) FROM queued_mfs_sms WHERE syncStatus = 'FAILED'")
    suspend fun countFailed(): Int

    @Query("DELETE FROM queued_mfs_sms WHERE syncStatus = 'SYNCED' AND createdAtMs < :olderThanMs")
    suspend fun pruneOldSynced(olderThanMs: Long)
}

@Database(
    entities = [QueuedMfsSmsEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class MfsSmsDatabase : RoomDatabase() {
    abstract fun smsDao(): MfsSmsDao

    companion object {
        @Volatile
        private var INSTANCE: MfsSmsDatabase? = null

        fun getInstance(context: Context): MfsSmsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MfsSmsDatabase::class.java,
                    "mfs_sms_queue.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
