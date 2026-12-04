package ro.hackathon.taskvault.data.remote

// Oglinda exactă a DTO-urilor din serverul Daemon:
//   dto/ApiModels.java, dto/request/RegisterRequest.java, dto/response/UserResponse.java
// UUID-urile vin ca string, Instant-urile ca ISO-8601, enum-urile ca text.

/** POST /api/auth/register. Fără rol: serverul pune întotdeauna USER. */
data class RegisterRequest(
    val username: String,
    val password: String,
    val publicKeyEnc: String,
    val publicKeySign: String,
)

/** UserResponse și PublicUser au aceeași formă. */
data class UserDto(
    val id: String,
    val username: String,
    val role: String,              // ADMIN | MANAGER | USER
    val publicKeyEnc: String,
    val publicKeySign: String,
    val active: Boolean? = null,   // false = cont dezactivat („șters”) de admin
)

data class RoleRequest(val role: String)

data class GroupRequest(val name: String, val managerId: String?)

data class GroupDto(
    val id: String,
    val name: String,
    val managerId: String?,
    val members: List<UserDto>?,
)

data class MemberRequest(val userId: String)

/** Exact unul dintre câmpuri e setat. */
data class Recipient(val userId: String?, val groupId: String?)

data class WrappedKey(val userId: String, val encryptedTek: String)

/** POST /api/tasks: task-ul se creează direct alocat (depth 1). keys = creator + toți destinatarii. */
data class CreateTaskRequest(
    val id: String,
    val encryptedPayload: String,
    val ivNonce: String,
    val authTag: String,
    val signature: String,
    val recipient: Recipient,
    val keys: List<WrappedKey>,
)

/** POST /api/tasks/{id}/delegate. keys = exact destinatarii noi. */
data class DelegateRequest(
    val parentAssignmentId: String,
    val recipient: Recipient,
    val keys: List<WrappedKey>,
)

data class StatusRequest(val status: String)   // OPEN | PENDING | CLOSED

data class AssignmentDto(
    val id: String,
    val parentAssignmentId: String?,
    val fromUserId: String,
    val toUserId: String?,
    val toGroupId: String?,
    val depth: Int,
    val assignedAt: String?,
    val recipientIds: List<String>?,   // utilizatorii care au primit efectiv prin această alocare
)

data class TaskDto(
    val id: String,
    val creatorId: String,
    val encryptedPayload: String,
    val ivNonce: String,
    val authTag: String,
    val signature: String,
    val status: String,
    val createdAt: String?,
    val encryptedTek: String?,         // rândul din TASK_KEYS al apelantului
)

data class NotificationDto(val id: String, val taskId: String, val createdAt: String?, val read: Boolean)

data class AuditDto(val id: String, val userId: String?, val action: String, val targetId: String?, val timestamp: String?)

data class HealthDto(val status: String?, val application: String?)

/** Toate erorile serverului: {"error": "..."} */
data class ErrorDto(val error: String?)
