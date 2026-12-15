package com.example.tasktracker;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;

public interface AuthSessionRepository extends JpaRepository<AuthSession, String> {
    long deleteByExpiresAtBefore(Instant cutoff);
}
