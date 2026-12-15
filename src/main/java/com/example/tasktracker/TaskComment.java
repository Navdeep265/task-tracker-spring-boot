package com.example.tasktracker;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "task_comments")
public class TaskComment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(nullable = false) Long taskId;
    @Column(nullable = false) Long authorId;
    @Column(nullable = false, length = 2000) String body;
    @Column(nullable = false) Instant createdAt;
}
