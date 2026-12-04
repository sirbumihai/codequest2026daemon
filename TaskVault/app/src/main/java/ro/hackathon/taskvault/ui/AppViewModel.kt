package ro.hackathon.taskvault.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ro.hackathon.taskvault.BuildConfig
import ro.hackathon.taskvault.Notifier
import ro.hackathon.taskvault.TaskVaultApp
import ro.hackathon.taskvault.crypto.DbKeyProvider
import ro.hackathon.taskvault.crypto.TaskPayload
import ro.hackathon.taskvault.data.AuditAction
import ro.hackathon.taskvault.data.Roles
import ro.hackathon.taskvault.data.SessionHolder
import ro.hackathon.taskvault.data.Target
import ro.hackathon.taskvault.data.TaskStatus
import ro.hackathon.taskvault.data.TaskView
import ro.hackathon.taskvault.data.local.AuditLogEntity
import ro.hackathon.taskvault.data.remote.ApiClient
import ro.hackathon.taskvault.data.remote.AuditDto
import ro.hackathon.taskvault.data.remote.GroupDto
import ro.hackathon.taskvault.data.remote.TlsInfo
import ro.hackathon.taskvault.data.remote.UserDto

sealed interface Screen {
    data object Auth : Screen
    data object Tasks : Screen
    data object CreateTask : Screen
    data class TaskDetail(val taskId: String) : Screen
    data object Groups : Screen
    data object Logs : Screen
    data object Admin : Screen
}

data class UiState(
    val screen: Screen = Screen.Auth,
    val busy: Boolean = false,
    val message: String? = null,
    val serverStatus: String? = null,
    val me: UserDto? = null,
    val tasks: List<TaskView> = emptyList(),
    val groups: List<GroupDto> = emptyList(),
    val users: List<UserDto> = emptyList(),
    val userNames: Map<String, String> = emptyMap(),
    val groupNames: Map<String, String> = emptyMap(),
    val searchResults: List<UserDto> = emptyList(),
    val logs: List<AuditLogEntity> = emptyList(),
    val serverLogs: List<AuditDto> = emptyList(),
    val adminLogs: List<AuditDto> = emptyList(),
    val chainBrokenAt: Int? = null,
    val chainChecked: Boolean = false,
    val keystoreLevel: String = "",
    val tls: TlsInfo? = null,
    val lastSync: Long? = null,           // ultima sincronizare reușită (automată sau manuală)
    val syncError: String? = null,        // ultima eroare a sincronizării automate (null = ok)
    val notificationsEnabled: Boolean = true,
) {
    val isAdmin get() = me?.role == Roles.ADMIN
    val isManager get() = me?.role == Roles.MANAGER
}

/** Intervalul de sincronizare automată. Pentru demo poți pune 5_000. */
const val POLL_MS = 10_000L

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app as TaskVaultApp
    private val auth = container.auth
    private val repo = container.tasks
    private val audit = container.audit

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    private var poller: Job? = null

    // ---------- utilitare ----------

    private fun launchBusy(block: suspend () -> Unit) = viewModelScope.launch {
        _state.update { it.copy(busy = true, message = null) }
        try {
            block()
        } catch (t: Throwable) {
            _state.update { it.copy(message = ApiClient.humanError(t)) }
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    fun navigate(s: Screen) = _state.update { it.copy(screen = s, message = null, searchResults = emptyList()) }
    fun back() = navigate(if (SessionHolder.current == null) Screen.Auth else Screen.Tasks)
    fun clearMessage() = _state.update { it.copy(message = null) }

    // ---------- conexiune / autentificare ----------

    fun checkServer() = launchBusy {
        val status = try {
            "✔ ${auth.health()} · ${BuildConfig.BASE_URL}"
        } catch (t: Throwable) {
            "✖ ${ApiClient.humanError(t)}"
        }
        _state.update { it.copy(serverStatus = status, tls = ApiClient.lastTls) }
    }

    fun register(username: String, password: String) = launchBusy {
        val u = auth.register(username, password)
        _state.update {
            it.copy(message = "Cont „${u.username}” creat cu rolul ${u.role}. Cheile au fost generate pe acest telefon. Te poți autentifica.")
        }
    }

    fun login(username: String, password: String) = launchBusy {
        val session = auth.login(username, password)
        _state.update {
            it.copy(me = session.user, screen = Screen.Tasks, keystoreLevel = DbKeyProvider.securityLevelDescription)
        }
        _state.update { it.copy(tasks = repo.decryptCached()) }   // instant, din cache
        // Polling-ul pornește ÎNAINTE de prima sincronizare: dacă aceasta eșuează, bucla reîncearcă singură.
        startPolling()
        try {
            syncNow(notify = false)
        } catch (t: Throwable) {
            _state.update { it.copy(syncError = ApiClient.humanError(t)) }
        }
    }

    fun logout() = launchBusy {
        poller?.cancel()
        auth.logout()
        _state.value = UiState(message = "Delogat. Cheile private și parola au fost șterse din memorie.")
    }

    // ---------- task-uri ----------

    private suspend fun syncNow(notify: Boolean) {
        val tasks = repo.sync()
        _state.update {
            it.copy(
                tasks = tasks, userNames = repo.userNames(), groupNames = repo.groupNames(), tls = ApiClient.lastTls,
                lastSync = System.currentTimeMillis(), syncError = null,
                notificationsEnabled = Notifier.enabled(getApplication()),
            )
        }
        val s = SessionHolder.current ?: return
        val pending = repo.pendingNotifications(tasks)
        for (n in pending) {
            val shown = notify && Notifier.taskDone(getApplication(), n.taskId, n.title)
            repo.markNotificationRead(n.notificationId)
            audit.log(s.username, AuditAction.NOTIFIED, n.taskId, if (shown) "system" else "in-app")
        }
        // Mesaj și ÎN aplicație, ca să se vadă chiar dacă notificările de sistem sunt blocate.
        if (notify && pending.isNotEmpty()) {
            val text = if (pending.size == 1) "✔ Task închis: „${pending[0].title}”" else "✔ ${pending.size} task-uri au fost închise"
            _state.update { it.copy(message = text) }
        }
    }

    fun refreshNotificationPermission() =
        _state.update { it.copy(notificationsEnabled = Notifier.enabled(getApplication())) }

    fun refresh() = launchBusy { syncNow(notify = true) }

    /** Polling cât timp aplicația e deschisă (serverul nu are push; are tabel de notificări). */
    private fun startPolling() {
        poller?.cancel()
        poller = viewModelScope.launch {
            while (isActive && SessionHolder.current != null) {
                delay(POLL_MS)
                try {
                    syncNow(notify = true)
                } catch (t: Throwable) {
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    // nu mai ascundem eroarea: apare în antetul listei de task-uri
                    _state.update { it.copy(syncError = ApiClient.humanError(t)) }
                }
            }
        }
    }

    fun createTask(title: String, description: String, deadline: String, target: Target) = launchBusy {
        require(title.isNotBlank()) { "Titlul e obligatoriu" }
        repo.createTask(TaskPayload(title.trim(), description.trim(), deadline.trim()), target)
        syncNow(notify = false)
        _state.update { it.copy(screen = Screen.Tasks, message = "Task creat, semnat și criptat E2E") }
    }

    fun delegate(task: TaskView, target: Target) = launchBusy {
        repo.delegate(task, target)
        syncNow(notify = false)
        _state.update { it.copy(message = "Task delegat (cheia a fost re-criptată pentru destinatari)") }
    }

    fun startWork(task: TaskView) = launchBusy {
        repo.advanceStatus(task, TaskStatus.PENDING)
        syncNow(notify = false)
    }

    fun close(task: TaskView) = launchBusy {
        repo.advanceStatus(task, TaskStatus.CLOSED)
        syncNow(notify = false)
        _state.update { it.copy(message = "Task închis. Toți participanții primesc notificare.") }
    }

    // ---------- utilizatori / grupuri ----------

    fun searchUsers(q: String) = launchBusy {
        _state.update { it.copy(searchResults = repo.searchUsers(q)) }
    }

    fun loadGroups() = launchBusy {
        val users = repo.refreshUsers()
        _state.update {
            it.copy(groups = repo.groups(), users = users, groupNames = repo.groupNames(), userNames = repo.userNames())
        }
    }

    fun createGroup(name: String, managerId: String?) = launchBusy {
        require(name.isNotBlank()) { "Numele grupului e obligatoriu" }
        repo.createGroup(name, managerId)
        _state.update { it.copy(groups = repo.groups(), groupNames = repo.groupNames()) }
    }

    fun addMember(group: GroupDto, user: UserDto) = launchBusy {
        repo.addMember(group.id, user)
        _state.update { it.copy(groups = repo.groups(), searchResults = emptyList()) }
    }

    fun removeMember(group: GroupDto, user: UserDto) = launchBusy {
        repo.removeMember(group.id, user.id)
        _state.update { it.copy(groups = repo.groups()) }
    }

    // ---------- administrare ----------

    fun loadAdmin() = launchBusy {
        val users = repo.refreshUsers()
        _state.update { it.copy(users = users, adminLogs = repo.serverAudit(all = true), userNames = repo.userNames()) }
    }

    fun changeRole(user: UserDto, role: String) = launchBusy {
        val updated = repo.changeRole(user, role)
        _state.update { st -> st.copy(users = st.users.map { if (it.id == updated.id) updated else it }) }
        _state.update { it.copy(message = "${updated.username} este acum ${updated.role}") }
    }

    fun deactivateUser(user: UserDto) = launchBusy {
        val updated = repo.deactivateUser(user)
        _state.update { st -> st.copy(users = st.users.map { if (it.id == updated.id) updated else it }) }
        _state.update { it.copy(message = "${updated.username} a fost dezactivat: nu se mai poate autentifica și nu mai primește task-uri.") }
    }

    // ---------- jurnal ----------

    fun loadLogs() = launchBusy {
        val me = SessionHolder.require().username
        _state.update { it.copy(logs = audit.entriesFor(me), chainBrokenAt = audit.verify(), chainChecked = true) }
        val server = runCatching { repo.serverAudit(all = false) }.getOrDefault(emptyList())
        _state.update { it.copy(serverLogs = server) }
    }

    override fun onCleared() {
        poller?.cancel()
        super.onCleared()
    }
}
