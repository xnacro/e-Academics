package com.eacademics.server.repository;

import com.eacademics.server.entity.FacultyClass;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FacultyClassRepository extends JpaRepository<FacultyClass, Long> {

    boolean existsByJoinCodeIgnoreCase(String joinCode);

    @Query("""
            SELECT DISTINCT fc FROM FacultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            WHERE fc.id = :id
            """)
    Optional<FacultyClass> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT DISTINCT fc FROM FacultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            WHERE UPPER(fc.joinCode) = UPPER(:joinCode)
            """)
    Optional<FacultyClass> findByJoinCodeWithDetails(@Param("joinCode") String joinCode);

    @Query("""
            SELECT DISTINCT fc FROM FacultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            ORDER BY fc.createdAt DESC, fc.id DESC
            """)
    List<FacultyClass> findAllWithDetails();

    @Query("""
            SELECT DISTINCT fc FROM FacultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            WHERE fc.active = true
            ORDER BY fc.createdAt DESC, fc.id DESC
            """)
    List<FacultyClass> findActiveWithDetails();

    @Query("""
            SELECT DISTINCT fc FROM FacultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            WHERE f.id = :facultyId
            ORDER BY fc.createdAt DESC, fc.id DESC
            """)
    List<FacultyClass> findByFacultyIdWithDetails(@Param("facultyId") Long facultyId);

    @Query("""
            SELECT DISTINCT fc FROM FacultyClass fc
            JOIN FETCH fc.faculty f
            JOIN FETCH f.user
            JOIN FETCH f.department
            JOIN FETCH fc.semester sem
            JOIN FETCH sem.academicYear
            JOIN FETCH fc.allowedDepartments
            WHERE fc.active = true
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
            ORDER BY fc.subjectName ASC, fc.id ASC
            """)
    List<FacultyClass> findVisibleForStudent(
            @Param("studentId") Long studentId,
            @Param("departmentId") Long departmentId,
            @Param("semesterId") Long semesterId,
            @Param("batchLabel") String batchLabel);
}
