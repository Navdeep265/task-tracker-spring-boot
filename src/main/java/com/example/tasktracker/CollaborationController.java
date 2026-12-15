package com.example.tasktracker;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import static com.example.tasktracker.Dtos.*;

@RestController
@RequestMapping("/api/tasks/{taskId}")
public class CollaborationController {
    private final CollaborationService collaboration;
    public CollaborationController(CollaborationService collaboration) { this.collaboration = collaboration; }

    @PostMapping("/comments") @ResponseStatus(HttpStatus.CREATED)
    public CommentView comment(@AuthenticationPrincipal Long user, @PathVariable Long taskId, @Valid @RequestBody CommentInput input) {
        return collaboration.comment(user, taskId, input);
    }
    @GetMapping("/comments")
    public PageView<CommentView> comments(@AuthenticationPrincipal Long user, @PathVariable Long taskId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return collaboration.comments(user, taskId, Pagination.of(page, size, "createdAt", "asc", Set.of("createdAt")));
    }
    @PostMapping(value = "/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE) @ResponseStatus(HttpStatus.CREATED)
    public AttachmentView upload(@AuthenticationPrincipal Long user, @PathVariable Long taskId, @RequestParam("file") MultipartFile file) {
        return collaboration.upload(user, taskId, file);
    }
    @GetMapping("/attachments")
    public PageView<AttachmentView> attachments(@AuthenticationPrincipal Long user, @PathVariable Long taskId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return collaboration.attachments(user, taskId, Pagination.of(page, size, "createdAt", "desc", Set.of("createdAt")));
    }
    @GetMapping("/attachments/{id}/download")
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal Long user, @PathVariable Long taskId, @PathVariable Long id) {
        TaskAttachment a = collaboration.download(user, taskId, id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).contentLength(a.fileSize)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(a.fileName, StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff").cacheControl(CacheControl.noStore()).body(a.content);
    }
    @DeleteMapping("/attachments/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long user, @PathVariable Long taskId, @PathVariable Long id) { collaboration.delete(user, taskId, id); }
}
