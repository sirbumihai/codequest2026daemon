package com.Daemon.TaskAppEncryption.repository;

import com.Daemon.TaskAppEncryption.entity.TaskKey;
import com.Daemon.TaskAppEncryption.entity.TaskKeyId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskKeyRepository
        extends JpaRepository<TaskKey, TaskKeyId> {

    List<TaskKey> findAllByUser_Id(UUID userId);

    List<TaskKey> findAllByTask_Id(UUID taskId);

    Optional<TaskKey> findByTask_IdAndUser_Id(
            UUID taskId,
            UUID userId
    );

    boolean existsByTask_IdAndUser_Id(UUID taskId, UUID userId);
}