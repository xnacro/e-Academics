package com.eacademics.server.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically auto-closes attendance sessions that remained OPEN beyond the configured cap.
 */
@Component
@ConditionalOnProperty(
        name = "app.attendance.session.expiry-sweep-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AttendanceSessionExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(AttendanceSessionExpiryScheduler.class);

    private final AttendanceSessionService attendanceSessionService;

    public AttendanceSessionExpiryScheduler(AttendanceSessionService attendanceSessionService) {
        this.attendanceSessionService = attendanceSessionService;
    }

    @Scheduled(
            fixedDelayString = "${app.attendance.session.expiry-sweep-interval-ms:600000}",
            initialDelayString = "${app.attendance.session.expiry-sweep-initial-delay-ms:60000}")
    public void closeExpiredSessions() {
        try {
            int closed = attendanceSessionService.closeExpiredOpenSessions();
            if (closed > 0) {
                log.info("Auto-closed {} attendance session(s) exceeding max open cap", closed);
            }
        } catch (Exception ex) {
            log.warn("Failed to sweep expired attendance sessions: {}", ex.getMessage());
        }
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(
            name = "app.attendance.session.expiry-sweep-enabled",
            havingValue = "true",
            matchIfMissing = true)
    static class SchedulingConfig {
    }
}
