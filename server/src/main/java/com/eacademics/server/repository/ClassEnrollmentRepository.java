package com.eacademics.server.repository;

import com.eacademics.server.entity.ClassEnrollment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClassEnrollmentRepository extends JpaRepository<ClassEnrollment, Long> {

    boolean existsByFacultyClassIdAndStudentIdAndActiveTrue(Long facultyClassId, Long studentId);

    Optional<ClassEnrollment> findByFacultyClassIdAndStudentId(Long facultyClassId, Long studentId);

    @Query("""
            SELECT ce FROM ClassEnrollment ce
            JOIN FETCH ce.facultyClass fc
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH ce.student s
            JOIN FETCH s.user
            JOIN FETCH s.department
            JOIN FETCH s.semester sSem
            JOIN FETCH sSem.academicYear
            WHERE ce.id = :id
            """)
    Optional<ClassEnrollment> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT ce FROM ClassEnrollment ce
            JOIN FETCH ce.facultyClass fc
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH ce.student s
            JOIN FETCH s.user
            JOIN FETCH s.department
            JOIN FETCH s.semester sSem
            JOIN FETCH sSem.academicYear
            WHERE fc.id = :facultyClassId
              AND ce.active = true
            ORDER BY s.rollNumber ASC, ce.joinedAt ASC
            """)
    List<ClassEnrollment> findByFacultyClassIdWithDetails(@Param("facultyClassId") Long facultyClassId);

    @Query("""
            SELECT ce FROM ClassEnrollment ce
            JOIN FETCH ce.facultyClass fc
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH ce.student s
            JOIN FETCH s.user
            JOIN FETCH s.department
            JOIN FETCH s.semester sSem
            JOIN FETCH sSem.academicYear
            WHERE s.id = :studentId
              AND ce.active = true
              AND fc.active = true
            ORDER BY fc.subjectName ASC
            """)
    List<ClassEnrollment> findByStudentIdWithDetails(@Param("studentId") Long studentId);
}
