package com.Daemon.TaskAppEncryption.entity;

import com.Daemon.TaskAppEncryption.enums.TaskStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tasks")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Task {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "creator_id", nullable = false)
    private User creator;

    @Column(name = "encrypted_payload",
            nullable = false,
            columnDefinition = "TEXT")
    private String encryptedPayload;

    @Column(name = "iv_nonce", nullable = false)
    private String ivNonce;

    @Column(name = "auth_tag", nullable = false)
    private String authTag;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String signature;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private TaskStatus status = TaskStatus.OPEN;

    @Column(name = "created_at", nullable = false,
            updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Version
    private Long version;
}