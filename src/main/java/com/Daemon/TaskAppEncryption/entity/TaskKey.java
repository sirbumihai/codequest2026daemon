package com.Daemon.TaskAppEncryption.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "task_keys")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskKey {

    @EmbeddedId
    private TaskKeyId id;

    @MapsId("taskId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "encrypted_tek",
            nullable = false,
            columnDefinition = "TEXT")
    private String encryptedTek;
}