package com.eacademics.server.repository;

import com.eacademics.server.entity.AdminAuditLog;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, Long> {

    @Query("""
            SELECT l FROM AdminAuditLog l
            JOIN FETCH l.actor
            ORDER BY l.createdAt DESC, l.id DESC
            """)
    List<AdminAuditLog> findRecentWithActor(Pageable pageable);
}
