package ro.hackathon.taskvault.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Un rând pentru fiecare cont care s-a înregistrat pe acest telefon.
 * Cheile private sunt în vault*, criptate cu o cheie derivată (Argon2id) din parola contului.
 * Pe deasupra, toată baza e criptată cu SQLCipher.
 */
@Entity(tableName = "local_identities")
data class LocalIdentity(
    @PrimaryKey val username: String,      // lowercase
    val userId: String,
    val role: String,
    val publicKeyEnc: String,              // base64 X25519
    val publicKeySign: String,             // base64 Ed25519
    val vaultSalt: String,
    val vaultNonce: String,
    val vaultCiphertext: String,
    val kdfMemoryKiB: Int,
    val kdfIterations: Int,
    val kdfParallelism: Int,
    val createdAt: Long,
)

/**
 * Cache local pentru TASKS. Păstrăm CIPHERTEXT-ul, nu textul în clar: decriptarea se face doar la afișare,
 * cu cheile private ale utilizatorului logat. Dacă pe telefon sunt mai multe conturi, fiecare are copia lui
 * (cheia primară include ownerUserId) și nu poate citi task-urile celuilalt.
 */
@Entity(tableName = "tasks", primaryKeys = ["id", "ownerUserId"])
data class TaskEntity(
    val id: String,
    val ownerUserId: String,
    val creatorId: String,
    val encryptedPayload: String,
    val ivNonce: String,
    val authTag: String,
    val signature: String,
    val encryptedTek: String?,     // TEK-ul împachetat pentru ownerUserId
    val status: String,            // OPEN | PENDING | CLOSED
    val createdAt: String?,
    val syncedAt: Long,
)

@Entity(tableName = "assignments", primaryKeys = ["id", "ownerUserId"])
data class AssignmentEntity(
    val id: String,
    val ownerUserId: String,
    val taskId: String,
    val parentAssignmentId: String?,
    val fromUserId: String,
    val toUserId: String?,
    val toGroupId: String?,
    val depth: Int,
    val assignedAt: String?,
    val recipientIdsCsv: String,   // cine a primit efectiv prin alocarea asta (pentru grupuri: membrii de atunci)
)

fun AssignmentEntity.recipientIds(): List<String> = recipientIdsCsv.split(',').filter { it.isNotBlank() }

/** Cache pentru nume și chei publice (ca să afișăm lanțul și să verificăm semnături offline). */
@Entity(tableName = "users_cache")
data class CachedUser(
    @PrimaryKey val id: String,
    val username: String,
    val role: String,
    val publicKeyEnc: String,
    val publicKeySign: String,
)

@Entity(tableName = "groups_cache")
data class CachedGroup(
    @PrimaryKey val id: String,
    val name: String,
    val managerId: String?,
    val memberIdsCsv: String,
)

/** Jurnal local cu lanț de hash-uri (vezi crypto/AuditChain). */
@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    val id: String,
    val username: String,
    val action: String,
    val targetId: String?,
    val details: String?,
    val timestamp: Long,
    val prevHash: String,
    val hash: String,
)
