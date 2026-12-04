package ro.hackathon.taskvault.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

@Dao
interface IdentityDao {
    @Query("SELECT * FROM local_identities WHERE username = :username")
    suspend fun find(username: String): LocalIdentity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(identity: LocalIdentity)
}

@Dao
abstract class TaskDao {
    @Query("SELECT * FROM tasks WHERE ownerUserId = :owner ORDER BY createdAt DESC")
    abstract suspend fun tasks(owner: String): List<TaskEntity>

    @Query("SELECT * FROM assignments WHERE ownerUserId = :owner ORDER BY depth ASC, assignedAt ASC")
    abstract suspend fun assignments(owner: String): List<AssignmentEntity>

    @Query("UPDATE tasks SET status = :status WHERE id = :taskId AND ownerUserId = :owner")
    abstract suspend fun updateStatus(owner: String, taskId: String, status: String)

    @Query("DELETE FROM tasks WHERE ownerUserId = :owner")
    abstract suspend fun deleteTasks(owner: String)

    @Query("DELETE FROM assignments WHERE ownerUserId = :owner")
    abstract suspend fun deleteAssignments(owner: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTasks(tasks: List<TaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAssignments(a: List<AssignmentEntity>)

    /** Sincronizare completă: serverul e sursa de adevăr pentru ce task-uri vede userul. */
    @Transaction
    open suspend fun replaceAll(owner: String, tasks: List<TaskEntity>, assignments: List<AssignmentEntity>) {
        deleteTasks(owner)
        deleteAssignments(owner)
        insertTasks(tasks)
        insertAssignments(assignments)
    }
}

@Dao
interface CacheDao {
    @Upsert
    suspend fun upsertUsers(users: List<CachedUser>)

    @Query("SELECT * FROM users_cache")
    suspend fun users(): List<CachedUser>

    @Query("SELECT * FROM users_cache WHERE id = :id")
    suspend fun user(id: String): CachedUser?

    @Upsert
    suspend fun upsertGroups(groups: List<CachedGroup>)

    @Query("SELECT * FROM groups_cache")
    suspend fun groups(): List<CachedGroup>
}

@Dao
interface AuditDao {
    @Insert
    suspend fun insert(e: AuditLogEntity)

    @Query("SELECT * FROM audit_logs ORDER BY seq DESC LIMIT 1")
    suspend fun last(): AuditLogEntity?

    @Query("SELECT * FROM audit_logs ORDER BY seq ASC")
    suspend fun all(): List<AuditLogEntity>

    @Query("SELECT * FROM audit_logs WHERE username = :username ORDER BY seq DESC LIMIT 300")
    suspend fun forUser(username: String): List<AuditLogEntity>
}
