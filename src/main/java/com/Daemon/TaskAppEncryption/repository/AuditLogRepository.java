package com.Daemon.TaskAppEncryption.repository;

import com.Daemon.TaskAppEncryption.entity.AuditLog;
import com.Daemon.TaskAppEncryption.enums.AuditAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AuditLogRepository
        extends JpaRepository<AuditLog, UUID> {

    List<AuditLog> findAllByUser_IdOrderByTimestampDesc(UUID userId);

    List<AuditLog> findAllByTargetIdOrderByTimestampDesc(UUID targetId);

    List<AuditLog> findAllByActionOrderByTimestampDesc(AuditAction action);
}