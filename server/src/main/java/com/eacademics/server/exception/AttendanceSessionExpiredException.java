package com.eacademics.server.exception;

/**
 * Thrown when an operation targets an attendance session that exceeded its maximum open cap
 * and was automatically closed. Extends {@link IllegalArgumentException} so API callers
 * receive a 400 validation response while transactional boundaries can opt out of rollback.
 */
public class AttendanceSessionExpiredException extends IllegalArgumentException {

    public AttendanceSessionExpiredException(String message) {
        super(message);
    }
}
