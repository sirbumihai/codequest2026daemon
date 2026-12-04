package ro.hackathon.taskvault

import android.app.Application
import ro.hackathon.taskvault.crypto.DbKeyProvider
import ro.hackathon.taskvault.data.AuditLogger
import ro.hackathon.taskvault.data.AuthRepository
import ro.hackathon.taskvault.data.TaskRepository
import ro.hackathon.taskvault.data.local.AppDatabase
import ro.hackathon.taskvault.data.remote.ApiClient

/** Container simplu de dependențe (fără Hilt, ca să nu pierdem timp la hackathon). */
class TaskVaultApp : Application() {
    lateinit var db: AppDatabase
        private set
    lateinit var audit: AuditLogger
        private set
    lateinit var auth: AuthRepository
        private set
    lateinit var tasks: TaskRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val passphrase = DbKeyProvider.getOrCreate(this)
        db = AppDatabase.build(this, passphrase)
        audit = AuditLogger(db.auditDao())
        auth = AuthRepository(ApiClient.api, db.identityDao(), audit)
        tasks = TaskRepository(ApiClient.api, db.taskDao(), db.cacheDao(), audit)
        Notifier.init(this)
    }
}
