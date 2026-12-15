package com.example.tasktracker;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;

public interface TaskAttachmentRepository extends JpaRepository<TaskAttachment, Long> {
    interface Metadata {
        Long getId(); Long getTaskId(); Long getUploaderId(); String getFileName();
        long getFileSize(); Instant getCreatedAt();
    }
    Page<Metadata> findByTaskId(Long taskId, Pageable pageable);
    Optional<TaskAttachment> findByIdAndTaskId(Long id, Long taskId);
}
