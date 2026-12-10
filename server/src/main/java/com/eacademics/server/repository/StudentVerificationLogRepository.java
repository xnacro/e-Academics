package com.eacademics.server.repository;

import com.eacademics.server.entity.StudentVerificationLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentVerificationLogRepository extends JpaRepository<StudentVerificationLog, Long> {

    @Query("""
            SELECT l FROM StudentVerificationLog l
            LEFT JOIN FETCH l.actedBy
            LEFT JOIN FETCH l.actedByAdmin
            WHERE l.student.id = :studentId
            ORDER BY l.createdAt DESC, l.id DESC
            """)
    List<StudentVerificationLog> findByStudentIdOrderByCreatedAtDescIdDesc(@Param("studentId") Long studentId);
}
