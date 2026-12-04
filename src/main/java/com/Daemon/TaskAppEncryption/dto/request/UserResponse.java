package com.Daemon.TaskAppEncryption.dto.response;

import com.Daemon.TaskAppEncryption.enums.Role;

import java.util.UUID;

public record UserResponse(

        UUID id,
        String username,
        Role role,
        String publicKeyEnc,
        String publicKeySign

) {}