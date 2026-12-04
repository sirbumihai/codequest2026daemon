package com.Daemon.TaskAppEncryption.controller;

import com.Daemon.TaskAppEncryption.dto.request.RegisterRequest;
import com.Daemon.TaskAppEncryption.dto.response.UserResponse;
import com.Daemon.TaskAppEncryption.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import java.util.*;

@RestController @RequestMapping("/api/auth") @RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;
    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED) public UserResponse register(@Valid @RequestBody RegisterRequest r) { return auth.register(r); }
    @GetMapping("/login") public UserResponse login(Authentication a) { return auth.login(a.getName()); }
    @GetMapping("/me") public UserResponse me(Authentication a) { return auth.getCurrentUser(a.getName()); }
}
