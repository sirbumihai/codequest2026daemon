package ro.hackathon.taskvault.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.hackathon.taskvault.data.Roles
import ro.hackathon.taskvault.data.TaskStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// ---------------------------------------------------------------------------------------------
// Avatar cu inițiale (culoare stabilă derivată din nume)
// ---------------------------------------------------------------------------------------------

private val AvatarColors = listOf(
    Color(0xFF4F46E5), Color(0xFF0D9488), Color(0xFFDB2777), Color(0xFFD97706),
    Color(0xFF7C3AED), Color(0xFF0284C7), Color(0xFF65A30D), Color(0xFFDC2626),
)

@Composable
fun Avatar(name: String, size: Dp = 32.dp, dimmed: Boolean = false) {
    val color = AvatarColors[Math.floorMod(name.hashCode(), AvatarColors.size)]
    val initials = name.split('.', '_', '-', ' ').filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(if (dimmed) Palette.Slate else color),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.38f).sp)
    }
}

// ---------------------------------------------------------------------------------------------
// Pastile: rol, status, termen
// ---------------------------------------------------------------------------------------------

@Composable
fun Pill(text: String, fg: Color, bg: Color, icon: ImageVector? = null) {
    Row(
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun RoleBadge(role: String) = when (role) {
    Roles.ADMIN -> Pill("ADMIN", Palette.Red, Palette.RedLight)
    Roles.MANAGER -> Pill("MANAGER", Palette.IndigoDark, Palette.IndigoLight)
    else -> Pill("USER", Palette.Slate, Palette.SlateLight)
}

fun statusColor(status: String): Color = when (status) {
    TaskStatus.OPEN -> Palette.Indigo
    TaskStatus.PENDING -> Palette.Amber
    TaskStatus.CLOSED -> Palette.Green
    else -> Palette.Slate
}

/** Termen relativ: „Depășit cu 2 zile”, „Azi”, „Mâine”, „În 5 zile”. */
@Composable
fun DeadlineBadge(deadline: String, closed: Boolean) {
    val date = runCatching { LocalDate.parse(deadline) }.getOrNull()
    if (date == null) {
        Pill("Fără termen", Palette.Slate, Palette.SlateLight, Icons.Default.DateRange)
        return
    }
    if (closed) {
        Pill("Termen $date", Palette.Slate, Palette.SlateLight, Icons.Default.DateRange)
        return
    }
    val days = ChronoUnit.DAYS.between(LocalDate.now(), date)
    when {
        days < 0 -> Pill("Depășit cu ${-days} ${if (days == -1L) "zi" else "zile"}", Palette.Red, Palette.RedLight, Icons.Default.DateRange)
        days == 0L -> Pill("Azi", Palette.Amber, Palette.AmberLight, Icons.Default.DateRange)
        days == 1L -> Pill("Mâine", Palette.Amber, Palette.AmberLight, Icons.Default.DateRange)
        days <= 7 -> Pill("În $days zile", Palette.IndigoDark, Palette.IndigoLight, Icons.Default.DateRange)
        else -> Pill(date.toString(), Palette.Slate, Palette.SlateLight, Icons.Default.DateRange)
    }
}

// ---------------------------------------------------------------------------------------------
// Pașii statusului: OPEN → ÎN LUCRU → CLOSED
// ---------------------------------------------------------------------------------------------

@Composable
fun StatusStepper(status: String) {
    val steps = listOf(TaskStatus.OPEN to "Deschis", TaskStatus.PENDING to "În lucru", TaskStatus.CLOSED to "Închis")
    val current = steps.indexOfFirst { it.first == status }.coerceAtLeast(0)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        steps.forEachIndexed { i, (_, label) ->
            val done = i <= current
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
                Box(
                    Modifier.size(26.dp).clip(CircleShape)
                        .background(if (done) statusColor(steps[i].first) else MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (i < current || (i == current && status == TaskStatus.CLOSED)) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    } else {
                        Text("${i + 1}", color = if (done) Color.White else Palette.Slate, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(label, fontSize = 11.sp, color = if (done) MaterialTheme.colorScheme.onSurface else Palette.Slate,
                    textAlign = TextAlign.Center)
            }
            if (i < steps.lastIndex) {
                Box(
                    Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (i < current) statusColor(steps[i + 1].first) else MaterialTheme.colorScheme.surfaceVariant)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Containere
// ---------------------------------------------------------------------------------------------

@Composable
fun SectionCard(title: String, icon: ImageVector? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(title, style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun StatTile(label: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.16f)).padding(12.dp),
    ) {
        Text("$value", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            Text(label, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center)
    }
}

/** Notă discretă cu iconiță, pentru explicații de securitate / reguli. */
@Composable
fun HintBox(text: String, icon: ImageVector, tint: Color = MaterialTheme.colorScheme.primary, bg: Color = MaterialTheme.colorScheme.primaryContainer) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(bg).padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}
