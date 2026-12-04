package ro.hackathon.taskvault.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Rutele serverului Daemon (fișierele din pachetul controller).
 * Autentificare: HTTP Basic pe fiecare cerere (SecurityConfig.httpBasic), adăugată de ApiClient.
 */
interface ApiService {
    // --- public ---
    @GET("api/health")
    suspend fun health(): HealthDto

    @POST("api/auth/register")
    suspend fun register(@Body body: RegisterRequest): UserDto

    // --- autentificare ---
    /** Verifică user/parolă și scrie LOGIN în audit. Header-ul e dat explicit (încă nu există sesiune). */
    @GET("api/auth/login")
    suspend fun login(@Header("Authorization") basicAuth: String): UserDto

    @GET("api/auth/me")
    suspend fun me(): UserDto

    // --- utilizatori ---
    @GET("api/users")
    suspend fun users(): List<UserDto>

    @GET("api/users/{id}")
    suspend fun user(@Path("id") id: String): UserDto

    // --- grupuri ---
    @GET("api/groups")
    suspend fun groups(): List<GroupDto>

    @POST("api/groups")
    suspend fun createGroup(@Body body: GroupRequest): GroupDto

    @POST("api/groups/{id}/members")
    suspend fun addMember(@Path("id") groupId: String, @Body body: MemberRequest): GroupDto

    @DELETE("api/groups/{id}/members/{userId}")
    suspend fun removeMember(@Path("id") groupId: String, @Path("userId") userId: String): GroupDto

    // --- task-uri ---
    @GET("api/tasks")
    suspend fun tasks(): List<TaskDto>

    @POST("api/tasks")
    suspend fun createTask(@Body body: CreateTaskRequest): TaskDto

    @GET("api/tasks/{id}/flow")
    suspend fun flow(@Path("id") taskId: String): List<AssignmentDto>

    @POST("api/tasks/{id}/delegate")
    suspend fun delegate(@Path("id") taskId: String, @Body body: DelegateRequest): AssignmentDto

    @PATCH("api/tasks/{id}/status")
    suspend fun setStatus(@Path("id") taskId: String, @Body body: StatusRequest): TaskDto

    // --- notificări ---
    @GET("api/notifications")
    suspend fun notifications(): List<NotificationDto>

    @PATCH("api/notifications/{id}/read")
    suspend fun markRead(@Path("id") id: String): NotificationDto

    // --- audit ---
    @GET("api/audit/me")
    suspend fun myAudit(): List<AuditDto>

    // --- doar ADMIN ---
    @PATCH("api/admin/users/{id}/role")
    suspend fun changeRole(@Path("id") userId: String, @Body body: RoleRequest): UserDto

    /** „Ștergere” = dezactivare (soft delete): contul nu se mai poate loga și nu mai primește task-uri. */
    @DELETE("api/admin/users/{id}")
    suspend fun deactivateUser(@Path("id") userId: String): UserDto

    @GET("api/admin/audit")
    suspend fun allAudit(): List<AuditDto>
}
