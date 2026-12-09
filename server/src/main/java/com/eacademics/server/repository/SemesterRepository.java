package com.eacademics.server.repository;

import com.eacademics.server.entity.Semester;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SemesterRepository extends JpaRepository<Semester, Long> {

    boolean existsByAcademicYearIdAndSemesterNumber(Long academicYearId, short semesterNumber);

    boolean existsByAcademicYearIdAndSemesterNumberAndIdNot(
            Long academicYearId, short semesterNumber, Long id);

    @Query("SELECT s FROM Semester s JOIN FETCH s.academicYear WHERE s.id = :id")
    Optional<Semester> findByIdWithAcademicYear(@Param("id") Long id);

    @Query("""
            SELECT s FROM Semester s
            JOIN FETCH s.academicYear ay
            WHERE (:activeOnly = false OR s.active = true)
            ORDER BY ay.startDate DESC, s.semesterNumber ASC
            """)
    List<Semester> findAllWithAcademicYear(@Param("activeOnly") boolean activeOnly);

    @Query("""
            SELECT s FROM Semester s
            JOIN FETCH s.academicYear ay
            WHERE ay.id = :academicYearId
              AND (:activeOnly = false OR s.active = true)
            ORDER BY s.semesterNumber ASC
            """)
    List<Semester> findByAcademicYearIdWithAcademicYear(
            @Param("academicYearId") Long academicYearId,
            @Param("activeOnly") boolean activeOnly);
}
