package com.Daemon.TaskAppEncryption.repository;

import com.Daemon.TaskAppEncryption.entity.Task;
import com.Daemon.TaskAppEncryption.enums.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {

    List<Task> findAllByCreator_Id(UUID creatorId);

    List<Task> findAllByStatus(TaskStatus status);

    List<Task> findAllByCreator_IdAndStatus(
            UUID creatorId,
            TaskStatus status
    );
}