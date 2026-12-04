package ro.hackathon.taskvault.data

import ro.hackathon.taskvault.data.remote.GroupDto
import ro.hackathon.taskvault.data.remote.UserDto
import java.time.LocalDate
import java.time.format.DateTimeParseException

object Roles {
    const val USER = "USER"
    const val MANAGER = "MANAGER"
    const val ADMIN = "ADMIN"
    /** ADMIN NU apare aici: se acordă doar direct în baza de date (bootstrap). */
    val GRANTABLE = listOf(USER, MANAGER)
}

/**
 * Regulile de business, într-un singur loc. Aplicația le folosește ca să arate doar opțiunile permise.
 * SERVERUL le impune (server-patch/daemon-rules.patch), deci un client modificat nu le poate ocoli.
 */
object Rules {
    /** USER < MANAGER < ADMIN */
    fun rank(role: String?): Int = when (role) {
        Roles.ADMIN -> 2
        Roles.MANAGER -> 1
        else -> 0
    }

    fun isActive(u: UserDto) = u.active != false

    /** Poți aloca/delega doar către același nivel sau mai jos, către conturi active, nu către tine. */
    fun canAssign(me: UserDto?, target: UserDto): Boolean =
        me != null && target.id != me.id && isActive(target) && rank(target.role) <= rank(me.role)

    fun allowedUsers(me: UserDto?, users: List<UserDto>, exclude: Set<String> = emptySet()): List<UserDto> =
        users.filter { canAssign(me, it) && it.id !in exclude }.sortedBy { it.username }

    /**
     * La creare serverul îl scoate pe creator din grup; la delegare nu, deci un grup care te conține
     * (sau conține pe cineva care a primit deja task-ul) e respins.
     */
    fun allowedGroups(me: UserDto?, groups: List<GroupDto>, forCreation: Boolean, exclude: Set<String> = emptySet()): List<GroupDto> {
        if (me == null) return emptyList()
        return groups.filter { g ->
            val active = g.members.orEmpty().filter(::isActive)
            val recipients = if (forCreation) active.filter { it.id != me.id } else active
            recipients.isNotEmpty() &&
                recipients.all { rank(it.role) <= rank(me.role) } &&
                recipients.none { it.id in exclude }
        }.sortedBy { it.name }
    }

    /** Termenul e obligatoriu, AAAA-LL-ZZ, cel puțin azi. (Serverul nu îl vede: e criptat E2E.) */
    fun validateDeadline(deadline: String): LocalDate {
        val d = try {
            LocalDate.parse(deadline.trim())
        } catch (_: DateTimeParseException) {
            throw IllegalArgumentException("Alege termenul din calendar")
        }
        require(!d.isBefore(LocalDate.now())) { "Termenul nu poate fi în trecut ($d)" }
        return d
    }

    fun normalizeTitle(t: String) = t.trim().lowercase().replace(Regex("\\s+"), " ")
}
