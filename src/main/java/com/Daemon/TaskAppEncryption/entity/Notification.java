package com.Daemon.TaskAppEncryption.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;
import java.time.Instant;
@Entity
@Table(name="notifications", uniqueConstraints=@UniqueConstraint(columnNames={"task_id","user_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Notification {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="task_id", nullable=false) private Task task;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id", nullable=false) private User user;
    @Column(nullable=false) @Builder.Default private Instant createdAt=Instant.now();
    @Column(nullable=false, name="is_read") private boolean read;
}
