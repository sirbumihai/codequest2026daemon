package com.Daemon.TaskAppEncryption.repository;

import com.Daemon.TaskAppEncryption.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface NotificationRepository extends JpaRepository<Notification,UUID> {
    List<Notification> findAllByUser_IdOrderByCreatedAtDesc(UUID userId);
    Optional<Notification> findByIdAndUser_Id(UUID id, UUID userId);
}
