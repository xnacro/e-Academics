package com.eacademics.server.repository;

import com.eacademics.server.entity.StudentVerificationLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentVerificationLogRepository extends JpaRepository<StudentVerificationLog, Long> {

    List<StudentVerificationLog> findByStudentIdOrderByCreatedAtDescIdDesc(Long studentId);
}
