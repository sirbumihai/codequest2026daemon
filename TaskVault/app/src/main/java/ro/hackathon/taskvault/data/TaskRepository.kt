package ro.hackathon.taskvault.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ro.hackathon.taskvault.crypto.CryptoBox
import ro.hackathon.taskvault.crypto.EncryptedTask
import ro.hackathon.taskvault.crypto.IntegrityException
import ro.hackathon.taskvault.crypto.TaskCrypto
import ro.hackathon.taskvault.crypto.TaskPayload
import ro.hackathon.taskvault.data.local.AssignmentEntity
import ro.hackathon.taskvault.data.local.CacheDao
import ro.hackathon.taskvault.data.local.CachedGroup
import ro.hackathon.taskvault.data.local.CachedUser
import ro.hackathon.taskvault.data.local.TaskDao
import ro.hackathon.taskvault.data.local.TaskEntity
import ro.hackathon.taskvault.data.local.recipientIds
import ro.hackathon.taskvault.data.remote.ApiService
import ro.hackathon.taskvault.data.remote.AuditDto
import ro.hackathon.taskvault.data.remote.CreateTaskRequest
import ro.hackathon.taskvault.data.remote.DelegateRequest
import ro.hackathon.taskvault.data.remote.GroupDto
import ro.hackathon.taskvault.data.remote.GroupRequest
import ro.hackathon.taskvault.data.remote.MemberRequest
import ro.hackathon.taskvault.data.remote.Recipient
import ro.hackathon.taskvault.data.remote.RoleRequest
import ro.hackathon.taskvault.data.remote.StatusRequest
import ro.hackathon.taskvault.data.remote.UserDto
import ro.hackathon.taskvault.data.remote.WrappedKey
import java.util.UUID

/** Statusurile serverului (enums/TaskStatus.java). Tranziții permise: OPEN → PENDING → CLOSED. */
object TaskStatus {
    const val OPEN = "OPEN"        // creat și alocat, nimeni nu a început
    const val PENDING = "PENDING"  // în lucru
    const val CLOSED = "CLOSED"    // finalizat → serverul creează notificări pentru toți participanții
}


/** Serverul: require(parent.getDepth() < 3) → adâncimea maximă a unei alocări este 3. */
const val MAX_DELEGATION_DEPTH = 3

/** Task decriptat, gata de afișat. */
data class TaskView(
    val id: String,
    val creatorId: String,
    val title: String,
    val description: String,
    val deadline: String,
    val status: String,
    val createdAt: String?,
    val assignments: List<AssignmentEntity>,
    val integrityError: String? = null,
)

sealed interface Target {
    data class User(val user: UserDto) : Target
    data class Group(val group: GroupDto) : Target
}

data class DoneNotification(val notificationId: String, val taskId: String, val title: String)

class TaskRepository(
    private val api: ApiService,
    private val taskDao: TaskDao,
    private val cacheDao: CacheDao,
    private val audit: AuditLogger,
) {
    private val reportedIntegrityFailures = mutableSetOf<String>()
    private val closedByMe = mutableSetOf<String>()

    // ===================== sincronizare =====================

    /** GET /api/tasks + GET /api/tasks/{id}/flow pentru fiecare; salvează ciphertext-ul local; decriptează. */
    suspend fun sync(): List<TaskView> = withContext(Dispatchers.IO) {
        val s = SessionHolder.require()
        refreshUsers()
        runCatching { cacheGroups(api.groups()) }

        val remote = api.tasks()
        val flows = remote.associate { t -> t.id to runCatching { api.flow(t.id) }.getOrDefault(emptyList()) }

        val now = System.currentTimeMillis()
        taskDao.replaceAll(
            s.userId,
            remote.map {
                TaskEntity(
                    it.id, s.userId, it.creatorId, it.encryptedPayload, it.ivNonce, it.authTag, it.signature,
                    it.encryptedTek, it.status, it.createdAt, now,
                )
            },
            remote.flatMap { t ->
                flows[t.id].orEmpty().map { a ->
                    AssignmentEntity(
                        a.id, s.userId, t.id, a.parentAssignmentId, a.fromUserId, a.toUserId, a.toGroupId,
                        a.depth, a.assignedAt, a.recipientIds.orEmpty().joinToString(","),
                    )
                }
            },
        )
        decryptCached()
    }

    /** Decriptează ce e în cache-ul local (funcționează și offline, după login). */
    suspend fun decryptCached(): List<TaskView> = withContext(Dispatchers.Default) {
        val s = SessionHolder.require()
        val users = cacheDao.users().associateBy { it.id }
        val assignments = taskDao.assignments(s.userId).groupBy { it.taskId }
        taskDao.tasks(s.userId).map { t ->
            val a = assignments[t.id].orEmpty()
            try {
                val wrapped = t.encryptedTek ?: throw IntegrityException("serverul nu a trimis cheia ta pentru acest task")
                val tek = TaskCrypto.unwrapTek(wrapped, t.id, s.userId, s.keys.encPriv, s.keys.encPub)
                val creator = users[t.creatorId] ?: throw IntegrityException("cheia publică a creatorului lipsește")
                val p = try {
                    TaskCrypto.decryptTask(
                        t.id, t.creatorId, EncryptedTask(t.encryptedPayload, t.ivNonce, t.authTag, t.signature),
                        tek, CryptoBox.unb64(creator.publicKeySign),
                    )
                } finally {
                    tek.fill(0)
                }
                TaskView(t.id, t.creatorId, p.title, p.description, p.deadline, t.status, t.createdAt, a)
            } catch (e: Exception) {
                if (reportedIntegrityFailures.add(t.id)) {
                    audit.log(s.username, AuditAction.INTEGRITY_FAIL, t.id, e.message)
                }
                TaskView(t.id, t.creatorId, "🔒 Task care nu poate fi verificat", "", "", t.status, t.createdAt, a, e.message)
            }
        }
    }

    // ===================== notificări =====================

    /**
     * GET /api/notifications. Serverul creează câte una pentru fiecare participant când un task devine CLOSED.
     * Notificarea conține doar taskId; titlul îl decriptăm local. După afișare o marcăm citită pe server.
     */
    suspend fun pendingNotifications(tasks: List<TaskView>): List<DoneNotification> = withContext(Dispatchers.IO) {
        val byId = tasks.associateBy { it.id }
        api.notifications().filter { !it.read }.mapNotNull { n ->
            if (n.taskId in closedByMe) {            // l-am închis chiar eu: nu mă notific
                runCatching { api.markRead(n.id) }
                null
            } else {
                DoneNotification(n.id, n.taskId, byId[n.taskId]?.title ?: "Task ${n.taskId.take(8)}")
            }
        }
    }

    suspend fun markNotificationRead(id: String) = withContext(Dispatchers.IO) {
        runCatching { api.markRead(id) }
    }

    // ===================== creare / delegare / status =====================

    /**
     * POST /api/tasks. Pe serverul Daemon un task se creează DIRECT alocat (recipient obligatoriu, depth 1).
     * keys = creatorul + fiecare destinatar. Pentru grup, serverul îl scoate pe creator din listă.
     */
    suspend fun createTask(payload: TaskPayload, target: Target) = withContext(Dispatchers.Default) {
        val s = SessionHolder.require()
        Rules.validateDeadline(payload.deadline)
        val recipients = recipientsOf(target).filter { it.id != s.userId && Rules.isActive(it) }
        if (recipients.isEmpty()) {
            throw IllegalStateException(
                if (target is Target.User) "Nu îți poți aloca singur un task" else "Grupul nu are alți membri activi în afară de tine"
            )
        }
        checkRoles(s.user, recipients)
        checkDuplicate(s.userId, payload.title, recipients)
        val taskId = UUID.randomUUID().toString()
        val tek = TaskCrypto.newTek()
        try {
            val enc = TaskCrypto.encryptTask(taskId, s.userId, payload, tek, s.keys.signPriv)
            val keys = listOf(WrappedKey(s.userId, TaskCrypto.wrapTek(tek, taskId, s.userId, s.keys.encPub))) +
                wrapFor(tek, taskId, recipients)
            api.createTask(
                CreateTaskRequest(taskId, enc.encryptedPayload, enc.ivNonce, enc.authTag, enc.signature, target.toRecipient(), keys)
            )
            audit.log(s.username, AuditAction.CREATE_TASK, taskId, "to=${target.describe()}")
        } finally {
            tek.fill(0)
        }
    }

    /** Alocarea prin care am primit task-ul (serverul cere ca delegatorul să fie destinatar al părintelui). */
    fun myIncoming(task: TaskView, me: String?): AssignmentEntity? =
        task.assignments.firstOrNull { me != null && (me in it.recipientIds() || it.toUserId == me) }

    /** POST /api/tasks/{id}/delegate. */
    suspend fun delegate(task: TaskView, target: Target) = withContext(Dispatchers.Default) {
        val s = SessionHolder.require()
        if (task.status == TaskStatus.CLOSED) throw IllegalStateException("Task-ul e deja închis")
        val parent = myIncoming(task, s.userId)
            ?: throw IllegalStateException("Poți delega doar un task primit (creatorul alocă la creare)")
        val depth = parent.depth + 1
        if (depth > MAX_DELEGATION_DEPTH) {
            throw IllegalStateException("Limita de $MAX_DELEGATION_DEPTH niveluri de delegare a fost atinsă")
        }

        val recipients = recipientsOf(target).filter { Rules.isActive(it) }
        if (recipients.isEmpty()) throw IllegalStateException("Grupul nu are membri activi")
        checkRoles(s.user, recipients)
        // „Unui utilizator nu îi poate fi delegat un task pe care l-a primit deja” (inclusiv creatorul și tu)
        val already = buildSet {
            add(task.creatorId)
            task.assignments.forEach { a -> addAll(a.recipientIds()); a.toUserId?.let(::add) }
        }
        val conflicts = recipients.filter { it.id in already }
        if (conflicts.isNotEmpty()) {
            throw IllegalStateException("Au primit deja task-ul: " + conflicts.joinToString { it.username })
        }

        val entity = taskDao.tasks(s.userId).firstOrNull { it.id == task.id }
            ?: throw IllegalStateException("Task-ul nu e în cache, fă refresh")
        val tek = TaskCrypto.unwrapTek(
            entity.encryptedTek ?: throw IntegrityException("lipsește cheia ta pentru task"),
            task.id, s.userId, s.keys.encPriv, s.keys.encPub,
        )
        try {
            val res = api.delegate(task.id, DelegateRequest(parent.id, target.toRecipient(), wrapFor(tek, task.id, recipients)))
            audit.log(s.username, AuditAction.DELEGATE, task.id, "assignment=${res.id} depth=${res.depth} to=${target.describe()}")
        } finally {
            tek.fill(0)
        }
    }

    /** PATCH /api/tasks/{id}/status. „Finalizează” dintr-un task OPEN face cele două tranziții. */
    suspend fun advanceStatus(task: TaskView, target: String) = withContext(Dispatchers.IO) {
        val s = SessionHolder.require()
        if (myIncoming(task, s.userId) == null) {
            throw IllegalStateException("Doar cine a primit task-ul îi poate schimba statusul")
        }
        if (target == TaskStatus.CLOSED && task.status == TaskStatus.OPEN) {
            api.setStatus(task.id, StatusRequest(TaskStatus.PENDING))
        }
        if (target == TaskStatus.CLOSED) closedByMe += task.id
        api.setStatus(task.id, StatusRequest(target))
        taskDao.updateStatus(s.userId, task.id, target)
        audit.log(s.username, if (target == TaskStatus.CLOSED) AuditAction.COMPLETE else AuditAction.STATUS, task.id, target)
    }

    private fun checkRoles(me: UserDto, recipients: List<UserDto>) {
        val higher = recipients.filter { Rules.rank(it.role) > Rules.rank(me.role) }
        if (higher.isNotEmpty()) {
            throw IllegalStateException(
                "Ca ${me.role} nu poți aloca task-uri unui rol superior: " + higher.joinToString { "${it.username} (${it.role})" }
            )
        }
    }

    /**
     * Anti-duplicat: nu poți aloca din nou un task DESCHIS cu același titlu acelorași persoane.
     * Verificarea se face pe telefon, pentru că titlul e criptat E2E și serverul nu îl poate compara.
     * Creatorul are cheile tuturor task-urilor create de el, deci le poate decripta și compara.
     */
    private suspend fun checkDuplicate(me: String, title: String, recipients: List<UserDto>) {
        val wanted = Rules.normalizeTitle(title)
        val names = recipients.associate { it.id to it.username }
        val clashes = decryptCached()
            .filter { it.creatorId == me && it.status != TaskStatus.CLOSED && it.integrityError == null }
            .filter { Rules.normalizeTitle(it.title) == wanted }
            .flatMap { t -> t.assignments.flatMap { a -> a.recipientIds() } }
            .filter { it in names }
            .toSet()
        if (clashes.isNotEmpty()) {
            throw IllegalStateException(
                "Există deja un task deschis „${title.trim()}” alocat lui: " +
                    clashes.joinToString { names[it] ?: it } + ". Închide-l pe cel vechi sau schimbă titlul."
            )
        }
    }

    private fun recipientsOf(target: Target): List<UserDto> = when (target) {
        is Target.User -> listOf(target.user)
        is Target.Group -> target.group.members.orEmpty()
    }

    private fun Target.toRecipient() = when (this) {
        is Target.User -> Recipient(user.id, null)
        is Target.Group -> Recipient(null, group.id)
    }

    private fun Target.describe() = when (this) {
        is Target.User -> "user:${user.id}"
        is Target.Group -> "group:${group.id}"
    }

    /** Împachetează TEK-ul pentru fiecare destinatar, folosind cheia publică de ÎNCREDERE (TOFU) din cache. */
    private suspend fun wrapFor(tek: ByteArray, taskId: String, recipients: List<UserDto>): List<WrappedKey> {
        upsertUsersTofu(recipients)
        val trusted = cacheDao.users().associateBy { it.id }
        return recipients.distinctBy { it.id }.map { r ->
            val pub = trusted[r.id]?.publicKeyEnc ?: r.publicKeyEnc
            WrappedKey(r.id, TaskCrypto.wrapTek(tek, taskId, r.id, CryptoBox.unb64(pub)))
        }
    }

    // ===================== utilizatori și grupuri =====================

    suspend fun refreshUsers(): List<UserDto> = withContext(Dispatchers.IO) {
        api.users().also { upsertUsersTofu(it) }
    }

    suspend fun searchUsers(q: String): List<UserDto> {
        val all = refreshUsers()
        val needle = q.trim().lowercase()
        return if (needle.isEmpty()) all else all.filter { needle in it.username.lowercase() }
    }

    suspend fun groups(): List<GroupDto> = withContext(Dispatchers.IO) {
        api.groups().also { cacheGroups(it) }
    }

    /** MANAGER: pentru sine. ADMIN: poate numi alt MANAGER (managerId). */
    suspend fun createGroup(name: String, managerId: String?): GroupDto = withContext(Dispatchers.IO) {
        val s = SessionHolder.require()
        api.createGroup(GroupRequest(name.trim(), managerId)).also {
            audit.log(s.username, AuditAction.CREATE_GROUP, it.id)
        }
    }

    suspend fun addMember(groupId: String, user: UserDto): GroupDto = withContext(Dispatchers.IO) {
        val s = SessionHolder.require()
        api.addMember(groupId, MemberRequest(user.id)).also {
            audit.log(s.username, AuditAction.ADD_MEMBER, groupId, "user=${user.id}")
        }
    }

    suspend fun removeMember(groupId: String, userId: String): GroupDto = withContext(Dispatchers.IO) {
        val s = SessionHolder.require()
        api.removeMember(groupId, userId).also {
            audit.log(s.username, AuditAction.REMOVE_MEMBER, groupId, "user=$userId")
        }
    }

    // ===================== administrare (doar ADMIN; serverul verifică) =====================

    suspend fun changeRole(user: UserDto, role: String): UserDto = withContext(Dispatchers.IO) {
        val s = SessionHolder.require()
        api.changeRole(user.id, RoleRequest(role)).also {
            audit.log(s.username, AuditAction.CHANGE_ROLE, user.id, "${user.role}->$role")
        }
    }

    suspend fun deactivateUser(user: UserDto): UserDto = withContext(Dispatchers.IO) {
        val s = SessionHolder.require()
        api.deactivateUser(user.id).also {
            audit.log(s.username, AuditAction.DEACTIVATE_USER, user.id)
        }
    }

    suspend fun serverAudit(all: Boolean): List<AuditDto> = withContext(Dispatchers.IO) {
        if (all) api.allAudit() else api.myAudit()
    }

    suspend fun userNames(): Map<String, String> = cacheDao.users().associate { it.id to it.username }
    suspend fun groupNames(): Map<String, String> = cacheDao.groups().associate { it.id to it.name }

    private suspend fun cacheGroups(groups: List<GroupDto>) {
        if (groups.isEmpty()) return
        cacheDao.upsertGroups(groups.map { g ->
            CachedGroup(g.id, g.name, g.managerId, g.members.orEmpty().joinToString(",") { it.id })
        })
        upsertUsersTofu(groups.flatMap { it.members.orEmpty() })
    }

    /**
     * Trust-On-First-Use: prima cheie publică văzută pentru un user rămâne cea de încredere.
     * Dacă serverul trimite mai târziu altă cheie pentru același user, o ignorăm și jurnalizăm incidentul.
     * Rolul și numele se actualizează normal (le schimbă adminul).
     */
    private suspend fun upsertUsersTofu(users: List<UserDto>) {
        if (users.isEmpty()) return
        val cached = cacheDao.users().associateBy { it.id }
        val ok = mutableListOf<CachedUser>()
        for (u in users.distinctBy { it.id }) {
            val c = cached[u.id]
            if (c != null && (c.publicKeyEnc != u.publicKeyEnc || c.publicKeySign != u.publicKeySign)) {
                SessionHolder.current?.let {
                    audit.log(it.username, AuditAction.INTEGRITY_FAIL, u.id, "cheie publică schimbată pe server - ignorată")
                }
                ok += c.copy(username = u.username, role = u.role)
                continue
            }
            ok += CachedUser(u.id, u.username, u.role, u.publicKeyEnc, u.publicKeySign)
        }
        cacheDao.upsertUsers(ok)
    }
}
