package com.eacademics.server.repository;

import com.eacademics.server.entity.AttendanceSession;
import com.eacademics.server.enums.AttendanceSessionStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceSessionRepository extends JpaRepository<AttendanceSession, Long> {

    boolean existsByFacultyClassIdAndStatus(Long facultyClassId, AttendanceSessionStatus status);

    List<AttendanceSession> findByFacultyClassIdAndStatus(Long facultyClassId, AttendanceSessionStatus status);

    List<AttendanceSession> findByStatusAndCreatedAtLessThanEqual(AttendanceSessionStatus status, Instant cutoff);

    @Query("""
            SELECT DISTINCT s FROM AttendanceSession s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            LEFT JOIN FETCH s.timetableSlot
            WHERE s.id = :id
            """)
    Optional<AttendanceSession> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT DISTINCT s FROM AttendanceSession s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            LEFT JOIN FETCH s.timetableSlot
            WHERE fc.id = :facultyClassId
            ORDER BY s.sessionDate DESC, s.scheduledStart DESC, s.id DESC
            """)
    List<AttendanceSession> findByFacultyClassIdWithDetails(@Param("facultyClassId") Long facultyClassId);

    @Query("""
            SELECT DISTINCT s FROM AttendanceSession s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            LEFT JOIN FETCH s.timetableSlot
            WHERE f.id = :facultyId
            ORDER BY s.sessionDate DESC, s.scheduledStart DESC, s.id DESC
            """)
    List<AttendanceSession> findByFacultyIdWithDetails(@Param("facultyId") Long facultyId);

    @Query("""
            SELECT DISTINCT s FROM AttendanceSession s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            LEFT JOIN FETCH s.timetableSlot
            ORDER BY s.sessionDate DESC, s.scheduledStart DESC, s.id DESC
            """)
    List<AttendanceSession> findAllWithDetails();

    @Query("""
            SELECT DISTINCT s FROM AttendanceSession s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            LEFT JOIN FETCH s.timetableSlot
            WHERE s.status = com.eacademics.server.enums.AttendanceSessionStatus.OPEN
              AND fc.active = true
              AND sem.id = :semesterId
              AND EXISTS (
                  SELECT 1 FROM fc.allowedDepartments ad
                  WHERE ad.id = :departmentId
              )
              AND (fc.batchLabel IS NULL OR fc.batchLabel = :batchLabel)
              AND (
                  fc.openToDepartments = true
                  OR EXISTS (
                      SELECT 1 FROM ClassEnrollment ce
                      WHERE ce.facultyClass = fc
                        AND ce.student.id = :studentId
                        AND ce.active = true
                  )
              )
            ORDER BY s.sessionDate DESC, s.scheduledStart DESC, s.id DESC
            """)
    List<AttendanceSession> findOpenSessionsForStudent(
            @Param("studentId") Long studentId,
            @Param("departmentId") Long departmentId,
            @Param("semesterId") Long semesterId,
            @Param("batchLabel") String batchLabel);

    @Query("""
            SELECT DISTINCT s FROM AttendanceSession s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            LEFT JOIN FETCH s.timetableSlot
            WHERE s.status <> com.eacademics.server.enums.AttendanceSessionStatus.CANCELLED
              AND fc.active = true
              AND sem.id = :semesterId
              AND EXISTS (
                  SELECT 1 FROM fc.allowedDepartments ad
                  WHERE ad.id = :departmentId
              )
              AND (fc.batchLabel IS NULL OR fc.batchLabel = :batchLabel)
              AND (
                  fc.openToDepartments = true
                  OR EXISTS (
                      SELECT 1 FROM ClassEnrollment ce
                      WHERE ce.facultyClass = fc
                        AND ce.student.id = :studentId
                        AND ce.active = true
                  )
              )
            ORDER BY s.sessionDate DESC, s.scheduledStart DESC, s.id DESC
            """)
    List<AttendanceSession> findEligibleSessionsForStudent(
            @Param("studentId") Long studentId,
            @Param("departmentId") Long departmentId,
            @Param("semesterId") Long semesterId,
            @Param("batchLabel") String batchLabel);
}
