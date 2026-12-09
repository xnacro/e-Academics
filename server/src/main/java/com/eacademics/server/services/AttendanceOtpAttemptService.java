package com.eacademics.server.services;

import com.eacademics.server.entity.AttendanceOtpAttempt;
import com.eacademics.server.entity.AttendanceSession;
import com.eacademics.server.entity.Student;
import com.eacademics.server.repository.AttendanceOtpAttemptRepository;
import com.eacademics.server.repository.AttendanceSessionRepository;
import com.eacademics.server.repository.StudentRepository;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttendanceOtpAttemptService {

    private final AttendanceOtpAttemptRepository attemptRepository;
    private final AttendanceSessionRepository sessionRepository;
    private final StudentRepository studentRepository;
    private final int maxAttempts;

    public AttendanceOtpAttemptService(
            AttendanceOtpAttemptRepository attemptRepository,
            AttendanceSessionRepository sessionRepository,
            StudentRepository studentRepository,
            @Value("${app.attendance.otp.max-attempts:5}") int maxAttempts) {
        this.attemptRepository = attemptRepository;
        this.sessionRepository = sessionRepository;
        this.studentRepository = studentRepository;
        this.maxAttempts = maxAttempts;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    @Transactional(readOnly = true)
    public short getFailedAttemptCount(Long sessionId, Long studentId) {
        return attemptRepository.findBySessionIdAndStudentId(sessionId, studentId)
                .map(AttendanceOtpAttempt::getAttemptCount)
                .orElse((short) 0);
    }

    /**
     * Runs in a separate transaction so failed OTP attempts persist even when
     * the calling attendance submission rolls back with a 400 validation error.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public short recordFailedAttempt(Long sessionId, Long studentId, Instant now) {
        AttendanceOtpAttempt attempt = attemptRepository.findBySessionIdAndStudentId(sessionId, studentId)
                .orElseGet(() -> {
                    AttendanceSession sessionRef = sessionRepository.getReferenceById(sessionId);
                    Student studentRef = studentRepository.getReferenceById(studentId);
                    return new AttendanceOtpAttempt(sessionRef, studentRef, now);
                });
        short updated = attempt.incrementAttempt(now);
        attemptRepository.saveAndFlush(attempt);
        return updated;
    }
}
