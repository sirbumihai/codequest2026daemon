package com.Daemon.TaskAppEncryption.repository;

import com.Daemon.TaskAppEncryption.entity.AssignmentRecipient;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface AssignmentRecipientRepository extends JpaRepository<AssignmentRecipient,UUID> {
    List<AssignmentRecipient> findAllByAssignment_Id(UUID assignmentId);
    boolean existsByAssignment_IdAndUser_Id(UUID assignmentId, UUID userId);
    boolean existsByTask_IdAndUser_Id(UUID taskId, UUID userId);
}
