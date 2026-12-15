package com.example.tasktracker;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "task_attachments")
public class TaskAttachment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(nullable = false) Long taskId;
    @Column(nullable = false) Long uploaderId;
    @Column(nullable = false, length = 255) String fileName;
    @Column(nullable = false) long fileSize;
    @Column(nullable = false, columnDefinition = "bytea") byte[] content;
    @Column(nullable = false) Instant createdAt;
}
