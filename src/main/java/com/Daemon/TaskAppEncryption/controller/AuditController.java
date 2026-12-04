package com.Daemon.TaskAppEncryption.controller;

import com.Daemon.TaskAppEncryption.service.AuditService;
import com.Daemon.TaskAppEncryption.service.ApiAccess;
import com.Daemon.TaskAppEncryption.dto.ApiModels.AuditView;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import java.util.*;

@RestController @RequiredArgsConstructor
public class AuditController {
    private final AuditService audit;
    private final ApiAccess access;
    @GetMapping("/api/audit/me") public List<AuditView> mine(Authentication a) { return audit.mine(access.actor(a.getName()).getId()); }
    @GetMapping("/api/admin/audit") @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')") public List<AuditView> all() { return audit.all(); }
}
