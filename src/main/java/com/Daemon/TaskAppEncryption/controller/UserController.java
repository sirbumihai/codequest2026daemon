package com.Daemon.TaskAppEncryption.controller;

import com.Daemon.TaskAppEncryption.service.UserService;
import com.Daemon.TaskAppEncryption.dto.ApiModels.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import java.util.*;

@RestController @RequiredArgsConstructor
public class UserController {
    private final UserService users;
    @GetMapping("/api/users") public List<PublicUser> list() { return users.list(); }
    @GetMapping("/api/users/{id}") public PublicUser get(@PathVariable UUID id) { return users.get(id); }
    @DeleteMapping("/api/admin/users/{id}") public PublicUser deactivate(Authentication a,@PathVariable UUID id) { return users.deactivate(a.getName(),id); }
    @PatchMapping("/api/admin/users/{id}/role") public PublicUser role(Authentication a,@PathVariable UUID id,@Valid @RequestBody RoleRequest r) { return users.changeRole(a.getName(),id,r.role()); }
}
