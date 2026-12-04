package com.Daemon.TaskAppEncryption.dto.request;

import jakarta.validation.constraints.*;

public record RegisterRequest(

        @NotBlank
        @Size(min = 3, max = 50)
        @Pattern(regexp = "^[a-zA-Z0-9_.-]+$")
        String username,

        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @NotBlank
        @Size(max = 1024)
        String publicKeyEnc,

        @NotBlank
        @Size(max = 1024)
        String publicKeySign

) {}