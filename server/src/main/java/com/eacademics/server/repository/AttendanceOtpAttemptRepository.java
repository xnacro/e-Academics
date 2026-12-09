package com.eacademics.server.repository;

import com.eacademics.server.entity.AttendanceOtpAttempt;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceOtpAttemptRepository extends JpaRepository<AttendanceOtpAttempt, Long> {

    Optional<AttendanceOtpAttempt> findBySessionIdAndStudentId(Long sessionId, Long studentId);
}
