package com.example.tasktracker;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "auth_sessions")
public class AuthSession {
    @Id @Column(length = 64) String tokenHash;
    @Column(nullable = false) Long userId;
    @Column(nullable = false) Instant expiresAt;
}
