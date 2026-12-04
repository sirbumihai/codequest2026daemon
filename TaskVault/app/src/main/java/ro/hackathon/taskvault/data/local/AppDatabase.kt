package ro.hackathon.taskvault.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        LocalIdentity::class, TaskEntity::class, AssignmentEntity::class,
        CachedUser::class, CachedGroup::class, AuditLogEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun identityDao(): IdentityDao
    abstract fun taskDao(): TaskDao
    abstract fun cacheDao(): CacheDao
    abstract fun auditDao(): AuditDao

    companion object {
        const val NAME = "taskvault.db"

        /**
         * Deschide baza prin SQLCipher: întreg fișierul (pagini, indecși, jurnal) e criptat cu AES-256.
         * Fără passphrase, /data/data/.../databases/taskvault.db e doar zgomot.
         */
        fun build(context: Context, passphrase: ByteArray): AppDatabase {
            System.loadLibrary("sqlcipher")
            val factory = SupportOpenHelperFactory(passphrase)
            return Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .openHelperFactory(factory)
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
