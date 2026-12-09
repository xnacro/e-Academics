package com.eacademics.server.repository;

import com.eacademics.server.entity.TimetableSlot;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimetableSlotRepository extends JpaRepository<TimetableSlot, Long> {

    @Query("""
            SELECT DISTINCT ts FROM TimetableSlot ts
            JOIN FETCH ts.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            WHERE ts.id = :id
            """)
    Optional<TimetableSlot> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT DISTINCT ts FROM TimetableSlot ts
            JOIN FETCH ts.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            WHERE (:activeOnly = false OR (ts.active = true AND fc.active = true))
            ORDER BY ts.startTime ASC, ts.id ASC
            """)
    List<TimetableSlot> findAllWithDetails(@Param("activeOnly") boolean activeOnly);

    @Query("""
            SELECT DISTINCT ts FROM TimetableSlot ts
            JOIN FETCH ts.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            WHERE fc.id = :facultyClassId
              AND (:activeOnly = false OR ts.active = true)
            ORDER BY ts.startTime ASC, ts.id ASC
            """)
    List<TimetableSlot> findByFacultyClassIdWithDetails(
            @Param("facultyClassId") Long facultyClassId,
            @Param("activeOnly") boolean activeOnly);

    @Query("""
            SELECT DISTINCT ts FROM TimetableSlot ts
            JOIN FETCH ts.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            WHERE f.id = :facultyId
              AND (:activeOnly = false OR (ts.active = true AND fc.active = true))
            ORDER BY ts.startTime ASC, ts.id ASC
            """)
    List<TimetableSlot> findByFacultyIdWithDetails(
            @Param("facultyId") Long facultyId,
            @Param("activeOnly") boolean activeOnly);

    @Query("""
            SELECT DISTINCT ts FROM TimetableSlot ts
            JOIN FETCH ts.facultyClass fc
            WHERE fc.faculty.id = :facultyId
              AND ts.active = true
              AND fc.active = true
              AND ts.dayOfWeek = :dayOfWeek
              AND ts.startTime < :endTime
              AND ts.endTime > :startTime
            ORDER BY ts.startTime ASC, ts.id ASC
            """)
    List<TimetableSlot> findActiveConflictsForFaculty(
            @Param("facultyId") Long facultyId,
            @Param("dayOfWeek") DayOfWeek dayOfWeek,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime);

    @Query("""
            SELECT DISTINCT ts FROM TimetableSlot ts
            JOIN FETCH ts.facultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            WHERE ts.active = true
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
            ORDER BY ts.startTime ASC, ts.id ASC
            """)
    List<TimetableSlot> findVisibleForStudent(
            @Param("studentId") Long studentId,
            @Param("departmentId") Long departmentId,
            @Param("semesterId") Long semesterId,
            @Param("batchLabel") String batchLabel);
}
