package com.example.securitymonitor.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import com.example.securitymonitor.domain.model.EventType
import com.example.securitymonitor.domain.model.ParseStatus
import com.example.securitymonitor.domain.model.Severity
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "authorized_senders", indices = [Index(value = ["phoneNumber"], unique = true)])
data class AuthorizedSender(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val branchCode: String,
    val branchName: String,
    val phoneNumber: String,
    val carrier: String?,
    val enabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "security_events",
    foreignKeys = [
        ForeignKey(entity = AuthorizedSender::class, parentColumns = ["id"], childColumns = ["senderId"]),
    ],
    indices = [
        Index("senderId"),
        Index("branchCode"),
        Index("severity"),
        Index("receivedAt"),
        Index(value = ["fingerprint"], unique = true),
        Index(value = ["transportFingerprint", "receivedAt"]),
    ],
)
data class SecurityEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val senderId: Long,
    val senderPhoneNumber: String,
    val branchCode: String,
    val branchName: String,
    val rawMessage: String,
    val eventDate: String?,
    val eventTime: String?,
    val occurredAt: Long?,
    val smsTimestamp: Long?,
    val receivedAt: Long,
    val area: String?,
    val eventType: EventType,
    val severity: Severity,
    val description: String?,
    val performedBy: String?,
    val parseStatus: ParseStatus,
    val isReviewed: Boolean = false,
    val fingerprint: String,
    val transportFingerprint: String?,
    val createdAt: Long,
    val isSimulated: Boolean,
)

data class EventStats(val total: Int, val critical: Int, val high: Int, val info: Int, val pending: Int)

@Dao
interface SenderDao {
    @Query("SELECT * FROM authorized_senders ORDER BY branchCode, branchName, id")
    fun observeAll(): Flow<List<AuthorizedSender>>

    @Query("SELECT * FROM authorized_senders WHERE id = :id")
    suspend fun find(id: Long): AuthorizedSender?

    @Query("SELECT * FROM authorized_senders WHERE phoneNumber = :phoneNumber")
    suspend fun findByNumber(phoneNumber: String): AuthorizedSender?

    @Insert
    suspend fun insert(sender: AuthorizedSender): Long

    @Update
    suspend fun update(sender: AuthorizedSender)

    @Query("UPDATE authorized_senders SET enabled = :enabled, updatedAt = :now WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean, now: Long)
}

@Dao
interface SecurityEventDao {
    @Query(
        """
        SELECT * FROM security_events
        WHERE (:severity IS NULL OR severity = :severity)
          AND (:branchCode IS NULL OR branchCode = :branchCode)
          AND (NOT :pendingOnly OR isReviewed = 0)
          AND (:query = '' OR instr(lower(rawMessage), lower(:query)) > 0
                     OR instr(lower(description), lower(:query)) > 0
                     OR instr(lower(area), lower(:query)) > 0)
        ORDER BY receivedAt DESC, id DESC
        """,
    )
    fun observeFiltered(
        severity: Severity?,
        branchCode: String?,
        query: String,
        pendingOnly: Boolean,
    ): Flow<List<SecurityEvent>>

    @Query("SELECT DISTINCT branchCode FROM security_events ORDER BY branchCode")
    fun observeBranchCodes(): Flow<List<String>>

    @Query("SELECT * FROM security_events ORDER BY receivedAt DESC, id DESC LIMIT 5")
    fun observeRecent(): Flow<List<SecurityEvent>>

    @Query("SELECT * FROM security_events WHERE isSimulated = 0 ORDER BY receivedAt DESC, id DESC LIMIT 1")
    fun observeLastReceivedSms(): Flow<SecurityEvent?>

    @Query("SELECT * FROM security_events WHERE id = :id")
    fun observe(id: Long): Flow<SecurityEvent?>

    @Query(
        """
        SELECT COUNT(CASE WHEN isSimulated = 0 THEN 1 END) AS total,
               COUNT(CASE WHEN isSimulated = 0 AND severity = 'CRITICAL' THEN 1 END) AS critical,
               COUNT(CASE WHEN isSimulated = 0 AND severity = 'HIGH' THEN 1 END) AS high,
               COUNT(CASE WHEN isSimulated = 0 AND severity = 'INFO' THEN 1 END) AS info,
               COUNT(CASE WHEN isReviewed = 0 THEN 1 END) AS pending
        FROM security_events
        WHERE receivedAt >= :start AND receivedAt < :end
        """,
    )
    fun observeStats(start: Long, end: Long): Flow<EventStats>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM security_events
            WHERE transportFingerprint = :fingerprint AND receivedAt BETWEEN :from AND :until
        )
        """,
    )
    suspend fun isRecentReplay(fingerprint: String, from: Long, until: Long): Boolean

    @Insert
    suspend fun insert(event: SecurityEvent): Long

    @Query("UPDATE security_events SET isReviewed = 1 WHERE id = :id")
    suspend fun markReviewed(id: Long)

    @Query("DELETE FROM security_events")
    suspend fun deleteAll()
}

@Database(entities = [AuthorizedSender::class, SecurityEvent::class], version = 1)
abstract class MonitorDatabase : RoomDatabase() {
    abstract fun senders(): SenderDao
    abstract fun events(): SecurityEventDao
}
