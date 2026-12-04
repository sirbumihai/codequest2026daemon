package com.Daemon.TaskAppEncryption.dto;

import java.util.*;
import java.time.Instant;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import com.Daemon.TaskAppEncryption.enums.Role;
import com.Daemon.TaskAppEncryption.enums.TaskStatus;
import com.Daemon.TaskAppEncryption.enums.AuditAction;
public final class ApiModels {
    private ApiModels() {}
    public record PublicUser(UUID id, String username, Role role, String publicKeyEnc, String publicKeySign, boolean active) {}
    public record RoleRequest(@NotNull Role role) {}
    public record GroupRequest(@NotBlank @Size(max=100) String name, UUID managerId) {}
    public record GroupView(UUID id, String name, UUID managerId, List<PublicUser> members) {}
    public record MemberRequest(@NotNull UUID userId) {}
    public record Recipient(UUID userId, UUID groupId) {}
    public record WrappedKey(@NotNull UUID userId, @NotBlank @Size(max=256) String encryptedTek) {}
    public record CreateTask(@NotNull UUID id, @NotBlank @Size(max=1000000) String encryptedPayload,
        @NotBlank @Size(max=24) String ivNonce, @NotBlank @Size(max=32) String authTag, @NotBlank @Size(max=88) String signature,
        @NotNull @Valid Recipient recipient, @NotEmpty @Size(max=500) List<@NotNull @Valid WrappedKey> keys) {}
    public record DelegateTask(@NotNull UUID parentAssignmentId, @NotNull @Valid Recipient recipient,
        @NotEmpty @Size(max=500) List<@NotNull @Valid WrappedKey> keys) {}
    public record StatusRequest(@NotNull TaskStatus status) {}
    public record AssignmentView(UUID id, UUID parentAssignmentId, UUID fromUserId, UUID toUserId,
        UUID toGroupId, int depth, Instant assignedAt, List<UUID> recipientIds) {}
    public record TaskView(UUID id, UUID creatorId, String encryptedPayload, String ivNonce,
        String authTag, String signature, TaskStatus status, Instant createdAt, String encryptedTek) {}
    public record NotificationView(UUID id, UUID taskId, Instant createdAt, boolean read) {}
    public record AuditView(UUID id, UUID userId, AuditAction action, UUID targetId, Instant timestamp) {}
}
