package ro.hackathon.taskvault.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.hackathon.taskvault.BuildConfig
import ro.hackathon.taskvault.Notifier
import ro.hackathon.taskvault.data.MAX_DELEGATION_DEPTH
import ro.hackathon.taskvault.data.Roles
import ro.hackathon.taskvault.data.Rules
import ro.hackathon.taskvault.data.Target
import ro.hackathon.taskvault.data.TaskStatus
import ro.hackathon.taskvault.data.TaskView
import ro.hackathon.taskvault.data.local.recipientIds
import ro.hackathon.taskvault.data.remote.AuditDto
import ro.hackathon.taskvault.data.remote.GroupDto
import ro.hackathon.taskvault.data.remote.UserDto
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HeaderGradient = Brush.linearGradient(listOf(Palette.IndigoDark, Palette.Indigo, Palette.Teal))

// ======================================================================
// AUTENTIFICARE
// ======================================================================

@Composable
fun AuthScreen(state: UiState, vm: AppViewModel) {
    var tab by remember { mutableStateOf(0) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // antet cu gradient
        Box(Modifier.fillMaxWidth().background(HeaderGradient).padding(top = 48.dp, bottom = 72.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Lock, null, tint = Color.White, modifier = Modifier.size(36.dp)) }
                Spacer(Modifier.height(12.dp))
                Text("TaskVault", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                Text("Task-uri criptate end-to-end", color = Color.White.copy(alpha = 0.85f))
            }
        }
        // formular suprapus peste antet
        ElevatedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-48).dp)) {
            Column(Modifier.padding(20.dp)) {
                TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Autentificare") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Cont nou") })
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = username, onValueChange = { username = it.trim() },
                    label = { Text("Username") }, singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Person, null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text("Parolă") }, singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Lock, null) },
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) { Text(if (showPassword) "Ascunde" else "Arată") }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = { if (tab == 1) Text("Minim 8 caractere") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (tab == 1) {
                    Spacer(Modifier.height(8.dp))
                    HintBox(
                        "Primul cont creat pe server devine ADMIN; toate celelalte pornesc ca USER. Rolul de MANAGER " +
                            "îl acordă administratorul.\nCheile de criptare (X25519 + Ed25519) se generează pe acest " +
                            "telefon și sunt protejate cu parola ta. Nu părăsesc dispozitivul.",
                        Icons.Default.Info,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { if (tab == 0) vm.login(username, password) else vm.register(username, password) },
                    enabled = !state.busy && username.isNotBlank() && password.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) { Text(if (tab == 0) "Intră în cont" else "Creează cont", fontSize = 16.sp) }
            }
        }
        // conexiunea
        Column(Modifier.padding(horizontal = 16.dp).offset(y = (-32).dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Server", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(BuildConfig.BASE_URL, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                }
                OutlinedButton(onClick = { vm.checkServer() }, enabled = !state.busy) { Text("Testează") }
            }
            state.serverStatus?.let {
                Text(it, fontSize = 12.sp, color = if (it.startsWith("✔")) Palette.Green else Palette.Red,
                    modifier = Modifier.padding(top = 4.dp))
            }
            TlsCard(state.tls)
        }
    }
}

// ======================================================================
// LISTA DE TASK-URI
// ======================================================================

private enum class TaskFilter(val label: String) {
    ACTIVE("Active"), RECEIVED("Primite"), CREATED("Create de mine"), CLOSED("Închise"), ALL("Toate");

    fun matches(t: TaskView, me: String?): Boolean = when (this) {
        ACTIVE -> t.status != TaskStatus.CLOSED
        RECEIVED -> me != null && t.assignments.any { me in it.recipientIds() || it.toUserId == me }
        CREATED -> t.creatorId == me
        CLOSED -> t.status == TaskStatus.CLOSED
        ALL -> true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(state: UiState, vm: AppViewModel) {
    var filter by remember { mutableStateOf(TaskFilter.ACTIVE) }
    val me = state.me?.id
    val shown = state.tasks
        .filter { filter.matches(it, me) }
        .sortedWith(compareBy<TaskView>({ it.status == TaskStatus.CLOSED }, { it.deadline.ifBlank { "9999" } }))

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // antet: salut + statistici
            Column(Modifier.fillMaxWidth().background(HeaderGradient).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(state.me?.username ?: "?", 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Salut, ${state.me?.username ?: ""}", color = Color.White, style = MaterialTheme.typography.titleLarge)
                        Text(state.me?.role ?: "", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                    IconButton(onClick = { vm.refresh() }) { Icon(Icons.Default.Refresh, "Sincronizează", tint = Color.White) }
                    IconButton(onClick = { vm.logout() }) { Icon(Icons.AutoMirrored.Filled.ExitToApp, "Delogare", tint = Color.White) }
                }
                SyncStatus(state)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Deschise", state.tasks.count { it.status == TaskStatus.OPEN }, Palette.IndigoLight, Modifier.weight(1f))
                    StatTile("În lucru", state.tasks.count { it.status == TaskStatus.PENDING }, Palette.Amber, Modifier.weight(1f))
                    StatTile("Închise", state.tasks.count { it.status == TaskStatus.CLOSED }, Palette.GreenLight, Modifier.weight(1f))
                }
            }
            if (!state.notificationsEnabled) {
                val ctx = LocalContext.current
                Row(
                    Modifier.fillMaxWidth().background(Palette.AmberLight).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Warning, null, tint = Palette.Amber, modifier = Modifier.size(18.dp))
                    Text("  Notificările sunt blocate pentru aplicație", fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { Notifier.openSettings(ctx) }) { Text("Permite") }
                }
            }
            // filtre
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TaskFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text("${f.label} (${state.tasks.count { f.matches(it, me) }})") },
                    )
                }
            }
            PullToRefreshBox(
                isRefreshing = state.busy,
                onRefresh = { vm.refresh() },
                modifier = Modifier.weight(1f),
            ) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (shown.isEmpty()) {
                        item {
                            EmptyState(
                                Icons.AutoMirrored.Filled.List,
                                if (state.tasks.isEmpty()) "Niciun task încă" else "Nimic în „${filter.label}”",
                                if (state.tasks.isEmpty()) "Creează primul task cu butonul de jos sau trage în jos pentru sincronizare."
                                else "Încearcă alt filtru.",
                            )
                        }
                    }
                    items(shown, key = { it.id }) { t -> TaskCard(t, state) { vm.navigate(Screen.TaskDetail(t.id)) } }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { vm.navigate(Screen.CreateTask) },
            icon = { Icon(Icons.Default.Add, null) },
            text = { Text("Task nou") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

/** „● Sincronizat la 22:41:05 · automat la 10 s” sau eroarea ultimei sincronizări automate. */
@Composable
private fun SyncStatus(state: UiState) {
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.ROOT) }
    val err = state.syncError
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (err == null) Palette.GreenLight else Palette.Red))
        Text(
            if (err != null) "  Sincronizare eșuată: $err"
            else "  Sincronizat la ${state.lastSync?.let { fmt.format(Date(it)) } ?: "—"} · automat la ${POLL_MS / 1000} s",
            color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TaskCard(t: TaskView, state: UiState, onClick: () -> Unit) {
    val broken = t.integrityError != null
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = if (broken) Palette.RedLight else MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(statusColor(t.status)))
            Column(Modifier.padding(12.dp)) {
                // lanțul de alocare, DEASUPRA conținutului cardului
                FlowTree(t, state.me?.id, state.userNames, state.groupNames)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        t.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusChip(t.status)
                }
                if (t.description.isNotBlank()) {
                    Text(
                        t.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DeadlineBadge(t.deadline, t.status == TaskStatus.CLOSED)
                    Spacer(Modifier.weight(1f))
                    val creator = state.userNames[t.creatorId] ?: "?"
                    Text("de la ", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Avatar(creator, 20.dp)
                    Text(" $creator", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (broken) {
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, null, tint = Palette.Red, modifier = Modifier.size(14.dp))
                        Text(" ${t.integrityError}", color = Palette.Red, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

// ======================================================================
// CREARE TASK
// ======================================================================

@Composable
fun CreateTaskScreen(state: UiState, vm: AppViewModel) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("") }
    var target by remember { mutableStateOf<Target?>(null) }
    LaunchedEffect(Unit) { vm.loadGroups() }
    val users = Rules.allowedUsers(state.me, state.users)
    val groups = Rules.allowedGroups(state.me, state.groups, forCreation = true)

    Column(Modifier.fillMaxSize()) {
        Bar("Task nou", onBack = { vm.back() })
        Column(
            Modifier.padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard("Conținut", Icons.Default.Edit) {
                OutlinedTextField(title, { title = it }, label = { Text("Titlu") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(description, { description = it }, label = { Text("Descriere") }, minLines = 3,
                    modifier = Modifier.fillMaxWidth())
            }
            SectionCard("Termen", Icons.Default.DateRange) {
                DeadlineField(deadline) { deadline = it }
                if (deadline.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    DeadlineBadge(deadline, closed = false)
                }
            }
            SectionCard("Destinatar", Icons.Default.Person) {
                TargetPicker(target, { target = it }, users, groups)
            }
            HintBox(
                "Titlul, descrierea și termenul se criptează pe telefon (AES-256-GCM) și se semnează (Ed25519). " +
                    "Serverul primește doar ciphertext; cheia task-ului e împachetată (HPKE) separat pentru fiecare destinatar.",
                Icons.Default.Lock, Palette.Teal, Palette.TealLight,
            )
            Button(
                onClick = { target?.let { vm.createTask(title, description, deadline, it) } },
                enabled = !state.busy && title.isNotBlank() && deadline.isNotBlank() && target != null,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, null)
                Text("  Criptează și trimite", fontSize = 16.sp)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ======================================================================
// DETALII TASK
// ======================================================================

@Composable
fun TaskDetailScreen(state: UiState, vm: AppViewModel, taskId: String) {
    val t = state.tasks.firstOrNull { it.id == taskId }
    var target by remember { mutableStateOf<Target?>(null) }
    LaunchedEffect(Unit) { vm.loadGroups() }

    Column(Modifier.fillMaxSize()) {
        Bar("Detalii task", onBack = { vm.back() })
        if (t == null) {
            EmptyState(Icons.Default.Warning, "Task-ul nu mai există", "A fost șters sau nu mai ai acces la el.")
        } else {
            TaskDetailBody(t, state, vm, target) { target = it }
        }
    }
}

@Composable
private fun TaskDetailBody(t: TaskView, state: UiState, vm: AppViewModel, target: Target?, setTarget: (Target?) -> Unit) {
    val me = state.me?.id
    val incoming = t.assignments.firstOrNull { me != null && (me in it.recipientIds() || it.toUserId == me) }
    val nextDepth = (incoming?.depth ?: 0) + 1
    val closed = t.status == TaskStatus.CLOSED
    val broken = t.integrityError != null
    val canDelegate = !closed && !broken && incoming != null && nextDepth <= MAX_DELEGATION_DEPTH
    val participants = buildSet {
        add(t.creatorId)
        t.assignments.forEach { a -> addAll(a.recipientIds()); a.toUserId?.let(::add) }
    }
    val creator = state.userNames[t.creatorId] ?: t.creatorId.take(8)

    Column(
        Modifier.padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // antet
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(t.title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(creator, 24.dp)
                    Text("  creat de $creator", fontSize = 13.sp, modifier = Modifier.weight(1f))
                    DeadlineBadge(t.deadline, closed)
                }
                Spacer(Modifier.height(16.dp))
                StatusStepper(t.status)
            }
        }
        if (broken) {
            HintBox("Verificare criptografică eșuată: ${t.integrityError}", Icons.Default.Warning, Palette.Red, Palette.RedLight)
        }

        SectionCard("Descriere", Icons.Default.Edit) {
            Text(t.description.ifBlank { "Fără descriere." }, style = MaterialTheme.typography.bodyMedium)
        }

        SectionCard("Flow de alocare", Icons.AutoMirrored.Filled.Send) {
            FlowTree(t, me, state.userNames, state.groupNames)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("creator", Color.White, Palette.Indigo)
                Pill("tu", Color.White, Palette.Teal)
                Pill("${participants.size} participanți", Palette.Slate, Palette.SlateLight)
            }
        }

        // acțiuni pe status: doar destinatarii
        if (!closed && !broken) {
            SectionCard("Progres", Icons.Default.CheckCircle) {
                if (incoming == null) {
                    Text(
                        "Ai alocat acest task. Doar destinatarii îl pot porni sau închide. Tu primești notificare la închidere.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (t.status == TaskStatus.OPEN) {
                            OutlinedButton(onClick = { vm.startWork(t) }, enabled = !state.busy, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.PlayArrow, null); Text(" Încep lucrul")
                            }
                        }
                        Button(
                            onClick = { vm.close(t) }, enabled = !state.busy, modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Palette.Green),
                        ) {
                            Icon(Icons.Default.CheckCircle, null); Text(" Închide")
                        }
                    }
                }
            }
        }

        SectionCard(
            if (incoming != null && nextDepth <= MAX_DELEGATION_DEPTH) "Deleagă (nivel $nextDepth din $MAX_DELEGATION_DEPTH)" else "Delegare",
            Icons.Default.Person,
        ) {
            if (canDelegate) {
                TargetPicker(
                    target, setTarget,
                    Rules.allowedUsers(state.me, state.users, exclude = participants),
                    Rules.allowedGroups(state.me, state.groups, forCreation = false, exclude = participants),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { target?.let { vm.delegate(t, it); setTarget(null) } },
                    enabled = !state.busy && target != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Deleagă (re-criptez cheia pentru destinatari)") }
            } else {
                Text(
                    when {
                        closed -> "Task închis."
                        incoming == null && t.creatorId == me -> "Creatorul alocă la creare. Mai departe deleagă doar cine a primit task-ul."
                        incoming == null -> "Nu ai primit acest task direct, deci nu îl poți delega."
                        else -> "Limita de $MAX_DELEGATION_DEPTH niveluri de delegare a fost atinsă."
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ======================================================================
// GRUPURI
// ======================================================================

@Composable
private fun AvatarStack(names: List<String>, max: Int = 5) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        names.take(max).forEachIndexed { i, n ->
            Box(Modifier.offset(x = (-8 * i).dp)) { Avatar(n, 26.dp) }
        }
        if (names.size > max) {
            Text("+${names.size - max}", fontSize = 12.sp, modifier = Modifier.offset(x = (-8 * max + 4).dp))
        }
    }
}

@Composable
fun GroupsScreen(state: UiState, vm: AppViewModel) {
    var newName by remember { mutableStateOf("") }
    var managerId by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf<String?>(null) }
    val canCreate = state.isAdmin || state.isManager

    LaunchedEffect(Unit) { vm.loadGroups() }

    Column(Modifier.fillMaxSize()) {
        Bar("Grupuri")
        Column(
            Modifier.padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (canCreate) {
                SectionCard("Grup nou", Icons.Default.Add) {
                    OutlinedTextField(newName, { newName = it }, label = { Text("Nume grup") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    if (state.isAdmin) {
                        Spacer(Modifier.height(8.dp))
                        val managers = listOfNotNull(state.me) +
                            state.users.filter { it.role == Roles.MANAGER && Rules.isActive(it) }.sortedBy { it.username }
                        Dropdown(
                            label = "Manager al grupului",
                            items = managers,
                            selected = managers.firstOrNull { it.id == (managerId ?: state.me?.id) },
                            itemLabel = { if (it.id == state.me?.id) "eu (${it.username})" else userLabel(it) },
                            onSelect = { managerId = if (it.id == state.me?.id) null else it.id },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { vm.createGroup(newName, managerId); newName = "" },
                        enabled = !state.busy && newName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Creează grupul") }
                }
            } else {
                HintBox("Doar MANAGER și ADMIN pot crea grupuri. Cere-i administratorului rolul de manager.", Icons.Default.Info)
            }

            if (state.groups.isEmpty()) {
                EmptyState(Icons.Default.Person, "Niciun grup", "Grupurile apar aici după ce un manager le creează.")
            }
            state.groups.forEach { g: GroupDto ->
                val canManage = state.isAdmin || (state.isManager && g.managerId == state.me?.id)
                val members = g.members.orEmpty()
                val isOpen = expanded == g.id
                ElevatedCard(onClick = { expanded = if (isOpen) null else g.id }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(g.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "manager: ${g.managerId?.let { state.userNames[it] ?: it.take(8) } ?: "—"} · ${members.size} membri",
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (canManage) Pill("administrezi", Palette.Teal, Palette.TealLight)
                        }
                        Spacer(Modifier.height(8.dp))
                        AvatarStack(members.map { it.username })
                        if (isOpen) {
                            HorizontalDivider(Modifier.padding(vertical = 10.dp))
                            members.forEach { m ->
                                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(m.username, 28.dp, dimmed = !Rules.isActive(m))
                                    Text("  ${m.username}", modifier = Modifier.weight(1f))
                                    if (m.id == g.managerId) Pill("manager", Palette.IndigoDark, Palette.IndigoLight) else RoleBadge(m.role)
                                    if (canManage && m.id != g.managerId) {
                                        TextButton(onClick = { vm.removeMember(g, m) }, enabled = !state.busy) {
                                            Text("Scoate", color = Palette.Red)
                                        }
                                    }
                                }
                            }
                            if (canManage) {
                                Spacer(Modifier.height(8.dp))
                                Dropdown(
                                    label = "Adaugă membru",
                                    items = state.users.filter { u -> Rules.isActive(u) && members.none { it.id == u.id } }
                                        .sortedBy { it.username },
                                    selected = null,
                                    itemLabel = ::userLabel,
                                    onSelect = { vm.addMember(g, it) },
                                    emptyText = "Toți utilizatorii activi sunt deja în grup",
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ======================================================================
// ADMINISTRARE
// ======================================================================

@Composable
fun AdminScreen(state: UiState, vm: AppViewModel) {
    var tab by remember { mutableStateOf(0) }
    var toDeactivate by remember { mutableStateOf<UserDto?>(null) }
    LaunchedEffect(Unit) { vm.loadAdmin() }

    toDeactivate?.let { u ->
        AlertDialog(
            onDismissRequest = { toDeactivate = null },
            icon = { Icon(Icons.Default.Warning, null, tint = Palette.Red) },
            title = { Text("Dezactivezi „${u.username}”?") },
            text = {
                Text(
                    "Contul nu se va mai putea autentifica, va fi scos din toate grupurile și nu va mai putea primi " +
                        "task-uri. Task-urile și auditul existente rămân, pentru trasabilitate."
                )
            },
            confirmButton = {
                Button(
                    onClick = { vm.deactivateUser(u); toDeactivate = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Red),
                ) { Text("Dezactivează") }
            },
            dismissButton = { TextButton(onClick = { toDeactivate = null }) { Text("Renunță") } },
        )
    }

    Column(Modifier.fillMaxSize()) {
        Bar("Administrare") {
            IconButton(onClick = { vm.loadAdmin() }) { Icon(Icons.Default.Refresh, "Reîncarcă") }
        }
        if (!state.isAdmin) {
            EmptyState(Icons.Default.Lock, "Acces restricționat", "Doar administratorul vede acest ecran.")
        } else {
            val active = state.users.filter(Rules::isActive)
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminStat("Useri", active.count { it.role == Roles.USER }, Palette.Slate, Modifier.weight(1f))
                AdminStat("Manageri", active.count { it.role == Roles.MANAGER }, Palette.Indigo, Modifier.weight(1f))
                AdminStat("Inactivi", state.users.size - active.size, Palette.Red, Modifier.weight(1f))
            }
            TabRow(selectedTabIndex = tab, modifier = Modifier.padding(top = 8.dp)) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Utilizatori") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Audit global") })
            }
            if (tab == 0) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                    item {
                        HintBox(
                            "Poți face USER ↔ MANAGER și poți dezactiva conturi. ADMIN nu se acordă din aplicație, " +
                                "iar alți admini nu pot fi modificați.",
                            Icons.Default.Info,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    items(state.users.sortedWith(compareBy({ !Rules.isActive(it) }, { it.username })), key = { it.id }) { u ->
                        UserAdminRow(u, state, onRole = { r -> vm.changeRole(u, r) }, onDeactivate = { toDeactivate = u })
                    }
                }
            } else {
                AuditList(state.adminLogs, state.userNames)
            }
        }
    }
}

@Composable
private fun AdminStat(label: String, value: Int, color: Color, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            Text("$value", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = color)
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UserAdminRow(u: UserDto, state: UiState, onRole: (String) -> Unit, onDeactivate: () -> Unit) {
    val active = Rules.isActive(u)
    val isMe = u.id == state.me?.id
    val editable = active && u.role != Roles.ADMIN && !isMe
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(u.username, 36.dp, dimmed = !active)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    u.username + if (isMe) " (tu)" else "",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (active) MaterialTheme.colorScheme.onSurface else Palette.Slate,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RoleBadge(u.role)
                    if (!active) Pill("DEZACTIVAT", Palette.Red, Palette.RedLight)
                }
            }
            if (editable) {
                TextButton(onClick = onDeactivate, enabled = !state.busy) { Text("Dezactivează", color = Palette.Red) }
            }
        }
        if (editable) {
            Row(Modifier.padding(start = 48.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Roles.GRANTABLE.forEach { r ->
                    FilterChip(
                        selected = u.role == r,
                        enabled = !state.busy && u.role != r,
                        onClick = { onRole(r) },
                        label = { Text(r) },
                    )
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun AuditList(entries: List<AuditDto>, userNames: Map<String, String>) {
    if (entries.isEmpty()) {
        EmptyState(Icons.Default.Info, "Nicio intrare", "Acțiunile apar aici pe măsură ce se întâmplă.")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        items(entries, key = { it.id }) { e ->
            val bad = e.action == "LOGIN_FAILED" || e.action == "ACCESS_DENIED" || e.action == "DEACTIVATE_USER"
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (bad) Palette.Red else Palette.Teal))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(e.action, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (bad) Palette.Red else Color.Unspecified)
                    Text(
                        "${e.timestamp?.replace('T', ' ')?.take(19) ?: ""} · " +
                            "${e.userId?.let { userNames[it] ?: it.take(8) } ?: "—"}" +
                            (e.targetId?.let { " → ${userNames[it] ?: it.take(8)}" } ?: ""),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider()
        }
    }
}

// ======================================================================
// JURNAL
// ======================================================================

@Composable
fun LogsScreen(state: UiState, vm: AppViewModel) {
    var tab by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { vm.loadLogs() }
    val fmt = remember { SimpleDateFormat("dd.MM HH:mm:ss", Locale.ROOT) }

    Column(Modifier.fillMaxSize()) {
        Bar("Jurnal și securitate") {
            IconButton(onClick = { vm.loadLogs() }) { Icon(Icons.Default.Refresh, "Reverifică") }
        }
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Pe telefon") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Pe server") })
        }
        if (tab == 0) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                item {
                    if (state.chainChecked) {
                        if (state.chainBrokenAt == null) {
                            HintBox("Lanțul de hash-uri al jurnalului este intact: nicio intrare nu a fost modificată sau ștearsă.",
                                Icons.Default.CheckCircle, Palette.Green, Palette.GreenLight)
                        } else {
                            HintBox("Jurnal modificat! Prima intrare invalidă: #${state.chainBrokenAt}",
                                Icons.Default.Warning, Palette.Red, Palette.RedLight)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TlsCard(state.tls)
                    SectionCard("Stocare locală", Icons.Default.Lock) {
                        Text("Bază de date: SQLCipher (AES-256)", fontSize = 12.sp)
                        Text("Cheia bazei: Android Keystore, ${state.keystoreLevel}", fontSize = 12.sp)
                        Text("Chei private: seif per utilizator, Argon2id + AES-256-GCM", fontSize = 12.sp)
                        Text("Jurnal: intrări înlănțuite SHA-256", fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Ultimele acțiuni", style = MaterialTheme.typography.titleSmall)
                }
                items(state.logs, key = { it.seq }) { e ->
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(10.dp).clip(CircleShape)
                                .background(if (e.action.contains("FAIL")) Palette.Red else Palette.Indigo)
                        )
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(e.action, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                fmt.format(Date(e.timestamp)) +
                                    (listOfNotNull(e.targetId?.take(8), e.details).joinToString(" · ").let { if (it.isBlank()) "" else " · $it" }),
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text("hash " + e.hash.take(16) + "…", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Palette.Slate)
                        }
                    }
                    HorizontalDivider()
                }
            }
        } else {
            AuditList(state.serverLogs, state.userNames)
        }
    }
}

// ======================================================================
// NAVIGARE JOS
// ======================================================================

data class NavItem(val screen: Screen, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

fun navItems(state: UiState): List<NavItem> = buildList {
    add(NavItem(Screen.Tasks, "Task-uri", Icons.AutoMirrored.Filled.List))
    add(NavItem(Screen.Groups, "Grupuri", Icons.Default.Person))
    add(NavItem(Screen.Logs, "Jurnal", Icons.Default.Lock))
    if (state.isAdmin) add(NavItem(Screen.Admin, "Admin", Icons.Default.Settings))
}
