package com.Daemon.TaskAppEncryption.entity;

import com.Daemon.TaskAppEncryption.enums.Role;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private Role role = Role.USER;

    @Column(name = "public_key_enc",
            nullable = false,
            columnDefinition = "TEXT")
    private String publicKeyEnc;

    @Column(name = "public_key_sign",
            nullable = false,
            columnDefinition = "TEXT")
    private String publicKeySign;
}