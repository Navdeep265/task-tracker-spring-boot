package com.example.tasktracker;

import jakarta.persistence.*;

@Entity
@Table(name = "teams")
public class Team {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(nullable = false, length = 120) String name;
    @Column(length = 1000) String description;
    @Column(nullable = false) Long ownerId;
}
