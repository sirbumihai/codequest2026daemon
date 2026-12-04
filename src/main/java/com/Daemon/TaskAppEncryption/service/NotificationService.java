package com.Daemon.TaskAppEncryption.service;

import com.Daemon.TaskAppEncryption.entity.Notification;
import com.Daemon.TaskAppEncryption.repository.NotificationRepository;
import com.Daemon.TaskAppEncryption.dto.ApiModels.NotificationView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import java.util.*;
import static com.Daemon.TaskAppEncryption.service.ApiAccess.*;
@Service @RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository notifications;
    private final ApiAccess access;
    @Transactional(readOnly=true) public List<NotificationView> list(String name) { return notifications.findAllByUser_IdOrderByCreatedAtDesc(access.actor(name).getId()).stream().map(NotificationService::view).toList(); }
    @Transactional public NotificationView read(String name,UUID id) {
        Notification n=notifications.findByIdAndUser_Id(id,access.actor(name).getId()).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Notification not found")); n.setRead(true); return view(n);
    }
    private static NotificationView view(Notification n) { return new NotificationView(n.getId(),n.getTask().getId(),n.getCreatedAt(),n.isRead()); }
}
