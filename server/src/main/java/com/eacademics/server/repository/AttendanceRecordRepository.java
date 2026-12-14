package com.eacademics.server.repository;

import com.eacademics.server.entity.AttendanceRecord;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {

    boolean existsBySessionIdAndStudentId(Long sessionId, Long studentId);

    @Query("""
            SELECT ar FROM AttendanceRecord ar
            JOIN FETCH ar.session s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH ar.student st
            JOIN FETCH st.user
            JOIN FETCH st.department
            LEFT JOIN FETCH ar.overriddenBy
            LEFT JOIN FETCH ar.overriddenByAdmin
            WHERE ar.id = :id
            """)
    Optional<AttendanceRecord> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT ar FROM AttendanceRecord ar
            JOIN FETCH ar.session s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH ar.student st
            JOIN FETCH st.user
            JOIN FETCH st.department
            LEFT JOIN FETCH ar.overriddenBy
            LEFT JOIN FETCH ar.overriddenByAdmin
            WHERE s.id = :sessionId
              AND st.id = :studentId
            """)
    Optional<AttendanceRecord> findBySessionIdAndStudentIdWithDetails(
            @Param("sessionId") Long sessionId,
            @Param("studentId") Long studentId);

    @Query("""
            SELECT ar FROM AttendanceRecord ar
            JOIN FETCH ar.session s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH ar.student st
            JOIN FETCH st.user
            JOIN FETCH st.department
            LEFT JOIN FETCH ar.overriddenBy
            LEFT JOIN FETCH ar.overriddenByAdmin
            WHERE s.id = :sessionId
            ORDER BY st.rollNumber ASC, ar.markedAt ASC, ar.id ASC
            """)
    List<AttendanceRecord> findBySessionIdWithDetails(@Param("sessionId") Long sessionId);

    @Query("""
            SELECT ar FROM AttendanceRecord ar
            JOIN FETCH ar.session s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH ar.student st
            JOIN FETCH st.user
            JOIN FETCH st.department
            LEFT JOIN FETCH ar.overriddenBy
            LEFT JOIN FETCH ar.overriddenByAdmin
            WHERE st.id = :studentId
            ORDER BY s.sessionDate DESC, s.scheduledStart DESC, ar.id DESC
            """)
    List<AttendanceRecord> findByStudentIdWithDetails(@Param("studentId") Long studentId);

    @Query("""
            SELECT ar FROM AttendanceRecord ar
            JOIN FETCH ar.session s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH ar.student st
            JOIN FETCH st.user
            JOIN FETCH st.department
            LEFT JOIN FETCH ar.overriddenBy
            LEFT JOIN FETCH ar.overriddenByAdmin
            WHERE fc.id = :facultyClassId
            ORDER BY s.sessionDate DESC, s.scheduledStart DESC, st.rollNumber ASC, ar.id ASC
            """)
    List<AttendanceRecord> findForReportByFacultyClassId(@Param("facultyClassId") Long facultyClassId);

    @Query("""
            SELECT ar FROM AttendanceRecord ar
            JOIN FETCH ar.session s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH ar.student st
            JOIN FETCH st.user
            JOIN FETCH st.department
            LEFT JOIN FETCH ar.overriddenBy
            LEFT JOIN FETCH ar.overriddenByAdmin
            WHERE f.id = :facultyId
            ORDER BY s.sessionDate DESC, s.scheduledStart DESC, st.rollNumber ASC, ar.id ASC
            """)
    List<AttendanceRecord> findForReportByFacultyId(@Param("facultyId") Long facultyId);

    @Query("""
            SELECT ar FROM AttendanceRecord ar
            JOIN FETCH ar.session s
            JOIN FETCH s.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH ar.student st
            JOIN FETCH st.user
            JOIN FETCH st.department
            LEFT JOIN FETCH ar.overriddenBy
            LEFT JOIN FETCH ar.overriddenByAdmin
            ORDER BY s.sessionDate DESC, s.scheduledStart DESC, st.rollNumber ASC, ar.id ASC
            """)
    List<AttendanceRecord> findAllForReport();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE AttendanceRecord ar
            SET ar.status = com.eacademics.server.enums.AttendanceStatus.PRESENT
            WHERE ar.student.id = :studentId
              AND ar.status = com.eacademics.server.enums.AttendanceStatus.PENDING_VERIFICATION
              AND ar.gpsVerified = true
            """)
    int promotePendingRecordsToPresent(@Param("studentId") Long studentId);
}
