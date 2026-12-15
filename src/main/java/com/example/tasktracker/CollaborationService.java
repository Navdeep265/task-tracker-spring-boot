package com.example.tasktracker;

import java.io.IOException;
import java.time.Instant;
import java.util.Objects;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import static com.example.tasktracker.Dtos.*;

@Service
public class CollaborationService {
    private final TaskService tasks;
    private final TeamService teams;
    private final TaskCommentRepository comments;
    private final TaskAttachmentRepository attachments;
    public CollaborationService(TaskService tasks, TeamService teams, TaskCommentRepository comments, TaskAttachmentRepository attachments) {
        this.tasks = tasks; this.teams = teams; this.comments = comments; this.attachments = attachments;
    }

    @Transactional
    public CommentView comment(Long user, Long taskId, CommentInput input) {
        tasks.visibleTask(user, taskId);
        TaskComment c = new TaskComment(); c.taskId = taskId; c.authorId = user; c.body = input.body().strip(); c.createdAt = Instant.now();
        return CommentView.of(comments.save(c));
    }

    @Transactional(readOnly = true)
    public PageView<CommentView> comments(Long user, Long taskId, Pageable page) {
        tasks.visibleTask(user, taskId); return PageView.of(comments.findByTaskId(taskId, page).map(CommentView::of));
    }

    @Transactional
    public AttachmentView upload(Long user, Long taskId, MultipartFile file) {
        tasks.visibleTask(user, taskId);
        if (file.isEmpty() || file.getSize() > 5L * 1024 * 1024) throw ApiException.bad("File must be between 1 byte and 5 MB");
        String name = Objects.toString(file.getOriginalFilename(), "attachment").replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "_").strip();
        if (name.isBlank() || name.equals(".") || name.equals("..") || name.length() > 255) throw ApiException.bad("Invalid attachment filename");
        TaskAttachment a = new TaskAttachment(); a.taskId = taskId; a.uploaderId = user; a.fileName = name;
        try { a.content = file.getBytes(); } catch (IOException e) { throw ApiException.bad("Could not read attachment"); }
        a.fileSize = a.content.length; a.createdAt = Instant.now(); return AttachmentView.of(attachments.save(a));
    }

    @Transactional(readOnly = true)
    public PageView<AttachmentView> attachments(Long user, Long taskId, Pageable page) {
        tasks.visibleTask(user, taskId); return PageView.of(attachments.findByTaskId(taskId, page).map(AttachmentView::of));
    }

    @Transactional(readOnly = true)
    public TaskAttachment download(Long user, Long taskId, Long attachmentId) {
        tasks.visibleTask(user, taskId); return findAttachment(taskId, attachmentId);
    }

    @Transactional
    public void delete(Long user, Long taskId, Long attachmentId) {
        Task t = tasks.visibleTask(user, taskId); TaskAttachment a = findAttachment(taskId, attachmentId);
        if (!Objects.equals(a.uploaderId, user) && !Objects.equals(t.creatorId, user) && !teams.isOwner(t.teamId, user))
            throw ApiException.forbidden();
        attachments.delete(a);
    }
    private TaskAttachment findAttachment(Long taskId, Long id) {
        return attachments.findByIdAndTaskId(id, taskId).orElseThrow(() -> ApiException.notFound("Attachment"));
    }
}
