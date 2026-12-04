package ro.hackathon.taskvault.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.hackathon.taskvault.data.Target
import ro.hackathon.taskvault.data.TaskStatus
import ro.hackathon.taskvault.data.TaskView
import ro.hackathon.taskvault.data.local.AssignmentEntity
import ro.hackathon.taskvault.data.local.recipientIds
import ro.hackathon.taskvault.data.remote.GroupDto
import ro.hackathon.taskvault.data.remote.TlsInfo
import ro.hackathon.taskvault.data.remote.UserDto
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Bar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1) },
        navigationIcon = {
            if (onBack != null) IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Înapoi")
            }
        },
        actions = actions,
    )
}

@Composable
fun StatusChip(status: String) {
    val label = when (status) {
        TaskStatus.OPEN -> "DESCHIS"
        TaskStatus.PENDING -> "ÎN LUCRU"
        TaskStatus.CLOSED -> "ÎNCHIS"
        else -> status
    }
    val color = statusColor(status)
    Text(
        label,
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(color, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

// ---------------------------------------------------------------------------------------------
// Dropdown generic (utilizatori, grupuri, manageri)
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> Dropdown(
    label: String,
    items: List<T>,
    selected: T?,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit,
    emptyText: String = "Nicio opțiune disponibilă",
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selected?.let(itemLabel) ?: "",
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            placeholder = { Text(if (items.isEmpty()) emptyText else "Alege…") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            if (items.isEmpty()) {
                DropdownMenuItem(text = { Text(emptyText, color = Color.Gray) }, onClick = { expanded = false })
            }
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(itemLabel(item)) },
                    onClick = { onSelect(item); expanded = false },
                )
            }
        }
    }
}

fun userLabel(u: UserDto) = "${u.username}  ·  ${u.role}"
fun groupLabel(g: GroupDto) = "👥 ${g.name}  ·  ${g.members.orEmpty().size} membri"

/**
 * Alegerea destinatarului: Utilizator sau Grup, apoi dropdown.
 * Listele primite sunt DEJA filtrate cu Rules (roluri, activi, cine a primit deja).
 */
@Composable
fun TargetPicker(
    selected: Target?,
    onSelect: (Target?) -> Unit,
    users: List<UserDto>,
    groups: List<GroupDto>,
) {
    var groupMode by remember { mutableStateOf(selected is Target.Group) }
    Column(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !groupMode, onClick = { groupMode = false; onSelect(null) }, label = { Text("Utilizator") })
            FilterChip(selected = groupMode, onClick = { groupMode = true; onSelect(null) }, label = { Text("Grup") })
        }
        if (!groupMode) {
            Dropdown(
                label = "Utilizator",
                items = users,
                selected = (selected as? Target.User)?.user,
                itemLabel = ::userLabel,
                onSelect = { onSelect(Target.User(it)) },
                emptyText = "Niciun utilizator căruia să-i poți aloca",
            )
        } else {
            Dropdown(
                label = "Grup",
                items = groups,
                selected = (selected as? Target.Group)?.group,
                itemLabel = ::groupLabel,
                onSelect = { onSelect(Target.Group(it)) },
                emptyText = "Niciun grup permis pentru rolul tău",
            )
        }
        Text(
            "Apar doar destinatarii permiși: același rol sau mai mic, conturi active, care nu au primit deja task-ul.",
            fontSize = 11.sp, color = Color.Gray,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Calendar pentru termen: zilele din trecut nu se pot selecta
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeadlineField(value: String, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.DateRange, contentDescription = null)
        Text(if (value.isBlank()) "  Alege termenul" else "  Termen: $value")
    }
    if (open) {
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = if (value.isBlank()) todayUtc
            else runCatching { LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrDefault(todayUtc),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc
                override fun isSelectableYear(year: Int) = year >= LocalDate.now().year
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Renunță") } },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Dovada TLS
// ---------------------------------------------------------------------------------------------

@Composable
fun TlsCard(tls: TlsInfo?) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = if (tls != null) Palette.GreenLight else Palette.AmberLight),
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = if (tls != null) Palette.Green else Palette.Amber)
                Text(
                    if (tls != null) "  Conexiune criptată (HTTPS)" else "  Încă nicio conexiune. Apasă „Testează”",
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (tls != null) {
                val mono = Modifier.padding(top = 2.dp)
                Text("Protocol: ${tls.tlsVersion} · ${tls.httpProtocol}", fontSize = 12.sp, modifier = mono)
                Text("Cifru: ${tls.cipherSuite}", fontSize = 12.sp, modifier = mono)
                Text("Server: ${tls.peerSubject}", fontSize = 12.sp, modifier = mono)
                Text("Cert SHA-256 (pinned):", fontSize = 12.sp, modifier = mono)
                Text(tls.certSha256, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color.DarkGray)
                Text("HTTP în clar: blocat de Network Security Config", fontSize = 12.sp, modifier = mono)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Arborele de alocare
// ---------------------------------------------------------------------------------------------

@Composable
private fun NodeChip(label: String, highlight: Boolean, root: Boolean = false) {
    val bg = when {
        root -> Palette.Indigo
        highlight -> Palette.Teal
        else -> Palette.IndigoLight
    }
    val fg = if (root || highlight) Color.White else Palette.IndigoDark
    Text(
        label,
        color = fg,
        fontSize = 12.sp,
        modifier = Modifier
            .background(bg, RoundedCornerShape(8.dp))
            .border(1.dp, Palette.IndigoLight, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/**
 *   [X] → [Y] → [Z]
 *             ↘ [T]
 * Rădăcina e creatorul; copiii unei alocări sunt alocările cu parent_assignment_id = id-ul ei.
 */
@Composable
fun FlowTree(task: TaskView, me: String?, userNames: Map<String, String>, groupNames: Map<String, String>) {
    val children = task.assignments.groupBy { it.parentAssignmentId }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NodeChip("✎ " + (userNames[task.creatorId] ?: task.creatorId.take(8)), highlight = false, root = true)
        val roots = children[null].orEmpty()
        if (roots.isEmpty()) {
            Text("   (nealocat)", fontSize = 12.sp, color = Color.Gray)
        } else {
            FlowBranches(roots, children, me, userNames, groupNames)
        }
    }
}

private fun nodeLabel(a: AssignmentEntity, userNames: Map<String, String>, groupNames: Map<String, String>): String {
    val u = a.toUserId
    val g = a.toGroupId
    return when {
        u != null -> userNames[u] ?: u.take(8)
        g != null -> "👥 " + (groupNames[g] ?: g.take(8)) + " (${a.recipientIds().size})"
        else -> "?"
    }
}

@Composable
private fun FlowBranches(
    list: List<AssignmentEntity>,
    children: Map<String?, List<AssignmentEntity>>,
    me: String?,
    userNames: Map<String, String>,
    groupNames: Map<String, String>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        list.forEachIndexed { i, a ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (i == 0) "  →  " else "  ↘  ", color = Palette.Indigo, fontWeight = FontWeight.Bold)
                NodeChip(nodeLabel(a, userNames, groupNames), highlight = me != null && (a.toUserId == me || me in a.recipientIds()))
                val next = children[a.id].orEmpty()
                if (next.isNotEmpty()) FlowBranches(next, children, me, userNames, groupNames)
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}
