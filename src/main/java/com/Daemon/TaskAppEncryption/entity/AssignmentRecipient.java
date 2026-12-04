package com.Daemon.TaskAppEncryption.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;
@Entity
@Table(name="assignment_recipients", uniqueConstraints=@UniqueConstraint(columnNames={"task_id","user_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AssignmentRecipient {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="assignment_id", nullable=false) private TaskAssignment assignment;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="task_id", nullable=false) private Task task;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id", nullable=false) private User user;
}
