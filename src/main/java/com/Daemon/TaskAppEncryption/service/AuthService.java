package com.Daemon.TaskAppEncryption.service;

import com.Daemon.TaskAppEncryption.dto.request.RegisterRequest;
import com.Daemon.TaskAppEncryption.dto.response.UserResponse;
import com.Daemon.TaskAppEncryption.entity.User;
import com.Daemon.TaskAppEncryption.enums.Role;
import com.Daemon.TaskAppEncryption.enums.AuditAction;
import com.Daemon.TaskAppEncryption.repository.UserRepository;
import com.Daemon.TaskAppEncryption.security.CryptoFormat;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;

import static com.Daemon.TaskAppEncryption.service.ApiAccess.*;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CryptoFormat crypto;
    private final AuditService audit;

    @Transactional
    public UserResponse register(RegisterRequest r) {

        require(
                !userRepository.existsByUsername(r.username()),
                HttpStatus.CONFLICT,
                "Username already exists"
        );

        require(
                r.password().getBytes(StandardCharsets.UTF_8).length <= 72,
                HttpStatus.BAD_REQUEST,
                "Password exceeds BCrypt limit"
        );

        crypto.validateKeys(r.publicKeyEnc(), r.publicKeySign());

        // Primul utilizator devine ADMIN.
        // Toti utilizatorii urmatori primesc rolul USER.
        Role assignedRole = userRepository.count() == 0
                ? Role.ADMIN
                : Role.USER;

        User u = userRepository.saveAndFlush(
                User.builder()
                        .username(r.username())
                        .passwordHash(passwordEncoder.encode(r.password()))
                        .role(assignedRole)
                        .active(true)
                        .publicKeyEnc(r.publicKeyEnc())
                        .publicKeySign(r.publicKeySign())
                        .build()
        );

        audit.record(u, AuditAction.REGISTER, u.getId());

        return toResponse(u);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String username) {
        return toResponse(find(username));
    }

    @Transactional
    public UserResponse login(String username) {

        User u = find(username);

        audit.record(u, AuditAction.LOGIN, u.getId());

        return toResponse(u);
    }

    private User find(String username) {

        return userRepository.findByUsername(username)
                .orElseThrow(() -> error(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

    private UserResponse toResponse(User u) {

        return new UserResponse(
                u.getId(),
                u.getUsername(),
                u.getRole(),
                u.getPublicKeyEnc(),
                u.getPublicKeySign()
        );
    }
}