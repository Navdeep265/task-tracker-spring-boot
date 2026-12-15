package com.example.tasktracker;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;

public interface InvitationRepository extends JpaRepository<Invitation, Long> {
    Optional<Invitation> findByTeamIdAndEmail(Long teamId, String email);
    List<Invitation> findByEmailAndStatus(String email, InvitationStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invitation i where i.id = :id")
    Optional<Invitation> lockById(@Param("id") Long id);
}
