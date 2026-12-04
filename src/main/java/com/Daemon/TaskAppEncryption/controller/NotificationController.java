package com.Daemon.TaskAppEncryption.controller;

import com.Daemon.TaskAppEncryption.service.NotificationService;
import com.Daemon.TaskAppEncryption.dto.ApiModels.NotificationView;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import java.util.*;

@RestController @RequestMapping("/api/notifications") @RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notifications;
    @GetMapping public List<NotificationView> list(Authentication a) { return notifications.list(a.getName()); }
    @PatchMapping("/{id}/read") public NotificationView read(Authentication a,@PathVariable UUID id) { return notifications.read(a.getName(),id); }
}
