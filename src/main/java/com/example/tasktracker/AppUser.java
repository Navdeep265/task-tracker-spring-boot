package com.example.tasktracker;

import jakarta.persistence.*;

@Entity
@Table(name = "app_users")
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(nullable = false, unique = true, length = 254) String email;
    @Column(nullable = false, length = 100) String displayName;
    @Column(nullable = false, length = 100) String passwordHash;
}
