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

    /** Soft delete: un cont dezactivat nu se mai poate autentifica și nu mai poate primi task-uri,
     *  dar istoricul (task-uri, delegări, audit) rămâne consistent. */
    @Column(name = "active", nullable = false, columnDefinition = "boolean not null default true")
    @Builder.Default
    private boolean active = true;

    @Column(name = "public_key_sign",
            nullable = false,
            columnDefinition = "TEXT")
    private String publicKeySign;
}