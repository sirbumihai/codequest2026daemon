package ro.hackathon.taskvault.data

import android.util.Log
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ro.hackathon.taskvault.crypto.AuditChain
import ro.hackathon.taskvault.data.local.AuditDao
import ro.hackathon.taskvault.data.local.AuditLogEntity
import java.util.UUID

/**
 * Jurnalizare locală. Intrările stau în baza SQLCipher (deci sunt criptate la repaus)
 * și sunt legate printr-un lanț de hash-uri (deci orice modificare e detectabilă).
 *
 * Regulă: în jurnal NU scriem titluri, descrieri, parole sau tokenuri, doar acțiuni și id-uri.
 */
class AuditLogger(private val dao: AuditDao) {
    private val mutex = Mutex()

    suspend fun log(username: String, action: String, targetId: String? = null, details: String? = null) {
        mutex.withLock {
            val prev = dao.last()?.hash ?: AuditChain.GENESIS
            val id = UUID.randomUUID().toString()
            val ts = System.currentTimeMillis()
            val hash = AuditChain.computeHash(prev, id, username, action, targetId, details, ts)
            dao.insert(AuditLogEntity(0, id, username, action, targetId, details, ts, prev, hash))
        }
        Log.i("AUDIT", "$action target=${targetId ?: "-"}")
    }

    /** null = lanț intact; altfel poziția primei intrări compromise. */
    suspend fun verify(): Int? = AuditChain.firstBroken(
        dao.all().map {
            AuditChain.Entry(it.id, it.username, it.action, it.targetId, it.details, it.timestamp, it.prevHash, it.hash)
        }
    )

    suspend fun entriesFor(username: String) = dao.forUser(username)
}

object AuditAction {
    const val REGISTER = "REGISTER"
    const val LOGIN = "LOGIN"
    const val LOGIN_FAILED = "LOGIN_FAILED"
    const val LOGOUT = "LOGOUT"
    const val CREATE_TASK = "CREATE_TASK"
    const val DELEGATE = "DELEGATE"
    const val COMPLETE = "CLOSE_TASK"
    const val STATUS = "UPDATE_TASK_STATUS"
    const val REMOVE_MEMBER = "REMOVE_MEMBER"
    const val CHANGE_ROLE = "CHANGE_ROLE"
    const val DEACTIVATE_USER = "DEACTIVATE_USER"
    const val CREATE_GROUP = "CREATE_GROUP"
    const val ADD_MEMBER = "ADD_MEMBER"
    const val SYNC = "SYNC"
    const val INTEGRITY_FAIL = "INTEGRITY_FAIL"
    const val NOTIFIED = "NOTIFIED"
}
