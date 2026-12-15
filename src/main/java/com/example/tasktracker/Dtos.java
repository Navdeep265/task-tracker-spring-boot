package com.example.tasktracker;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;
import org.springframework.data.domain.Page;

public final class Dtos {
    private Dtos() {}

    public record Register(@NotBlank @Email @Size(max = 254) String email,
                           @NotBlank @Size(max = 100) String displayName,
                           @NotBlank @Size(min = 8, max = 72) String password) {}
    public record Login(@NotBlank @Email @Size(max = 254) String email,
                        @NotBlank @Size(max = 72) String password) {}
    public record ProfileUpdate(@NotBlank @Size(max = 100) String displayName) {}
    public record UserView(Long id, String email, String displayName) {
        static UserView of(AppUser u) { return new UserView(u.id, u.email, u.displayName); }
    }
    public record LoginResponse(String accessToken, String tokenType, Instant expiresAt, UserView user) {}
    public record TeamInput(@NotBlank @Size(max = 120) String name, @Size(max = 1000) String description) {}
    public record TeamView(Long id, String name, String description, Long ownerId) {
        static TeamView of(Team t) { return new TeamView(t.id, t.name, t.description, t.ownerId); }
    }
    public record InviteInput(@NotBlank @Email @Size(max = 254) String email) {}
    public record InviteView(Long id, Long teamId, String email, InvitationStatus status) {
        static InviteView of(Invitation i) { return new InviteView(i.id, i.teamId, i.email, i.status); }
    }
    public record TaskInput(@NotBlank @Size(max = 200) String title, @Size(max = 4000) String description,
                            @NotNull LocalDate dueDate, @Positive Long teamId, @Positive Long assigneeId) {}
    public record TaskUpdate(@NotBlank @Size(max = 200) String title, @Size(max = 4000) String description,
                             @NotNull LocalDate dueDate, @NotNull TaskStatus status) {}
    public record StatusInput(@NotNull TaskStatus status) {}
    public record AssignInput(@NotNull @Positive Long assigneeId) {}
    public record TaskView(Long id, String title, String description, LocalDate dueDate, TaskStatus status,
                           Long teamId, Long creatorId, Long assigneeId, Instant createdAt, Instant updatedAt) {
        static TaskView of(Task t) { return new TaskView(t.id, t.title, t.description, t.dueDate, t.status,
                t.teamId, t.creatorId, t.assigneeId, t.createdAt, t.updatedAt); }
    }
    public record CommentInput(@NotBlank @Size(max = 2000) String body) {}
    public record CommentView(Long id, Long taskId, Long authorId, String body, Instant createdAt) {
        static CommentView of(TaskComment c) { return new CommentView(c.id, c.taskId, c.authorId, c.body, c.createdAt); }
    }
    public record AttachmentView(Long id, Long taskId, Long uploaderId, String fileName, long fileSize, Instant createdAt) {
        static AttachmentView of(TaskAttachment a) { return new AttachmentView(a.id, a.taskId, a.uploaderId, a.fileName, a.fileSize, a.createdAt); }
        static AttachmentView of(TaskAttachmentRepository.Metadata a) { return new AttachmentView(a.getId(), a.getTaskId(), a.getUploaderId(), a.getFileName(), a.getFileSize(), a.getCreatedAt()); }
    }
    public record PageView<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        static <T> PageView<T> of(Page<T> p) { return new PageView<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages()); }
    }
}
