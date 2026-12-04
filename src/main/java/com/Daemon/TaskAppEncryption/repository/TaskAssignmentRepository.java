package com.Daemon.TaskAppEncryption.repository;

import com.Daemon.TaskAppEncryption.entity.TaskAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TaskAssignmentRepository
        extends JpaRepository<TaskAssignment, UUID> {

    List<TaskAssignment> findAllByTask_Id(UUID taskId);

    List<TaskAssignment> findAllByToUser_Id(UUID userId);

    List<TaskAssignment> findAllByToGroup_Id(UUID groupId);

    List<TaskAssignment> findAllByParentAssignment_Id(UUID parentId);

    boolean existsByTask_IdAndToUser_Id(UUID taskId, UUID userId);

    boolean existsByTask_IdAndToGroup_Id(UUID taskId, UUID groupId);
}