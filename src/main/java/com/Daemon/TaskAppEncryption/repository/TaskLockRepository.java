package com.Daemon.TaskAppEncryption.repository;

import com.Daemon.TaskAppEncryption.entity.Task;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface TaskLockRepository extends JpaRepository<Task,UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Task t where t.id = :id")
    Optional<Task> lockById(@Param("id") UUID id);
}
