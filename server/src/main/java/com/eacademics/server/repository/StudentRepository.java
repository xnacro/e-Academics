package com.eacademics.server.repository;

import com.eacademics.server.entity.Student;
import com.eacademics.server.enums.StudentVerificationStatus;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long> {

    boolean existsByUserId(UUID userId);

    boolean existsByRollNumberIgnoreCase(String rollNumber);

    boolean existsByRollNumberIgnoreCaseAndIdNot(String rollNumber, Long id);

    boolean existsByRegistrationNumberIgnoreCase(String registrationNumber);

    boolean existsByRegistrationNumberIgnoreCaseAndIdNot(String registrationNumber, Long id);

    @Query("""
            SELECT s FROM Student s
            JOIN FETCH s.user u
            JOIN FETCH s.department d
            JOIN FETCH s.semester sem
            JOIN FETCH sem.academicYear
            LEFT JOIN FETCH s.verifiedBy
            LEFT JOIN FETCH s.verifiedByAdmin
            WHERE s.id = :id
            """)
    Optional<Student> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT s FROM Student s
            JOIN FETCH s.user u
            JOIN FETCH s.department d
            JOIN FETCH s.semester sem
            JOIN FETCH sem.academicYear
            LEFT JOIN FETCH s.verifiedBy
            LEFT JOIN FETCH s.verifiedByAdmin
            WHERE u.id = :userId
            """)
    Optional<Student> findByUserIdWithDetails(@Param("userId") UUID userId);

    @Query("""
            SELECT s FROM Student s
            JOIN FETCH s.user u
            JOIN FETCH s.department d
            JOIN FETCH s.semester sem
            JOIN FETCH sem.academicYear
            LEFT JOIN FETCH s.verifiedBy
            LEFT JOIN FETCH s.verifiedByAdmin
            WHERE (:departmentId IS NULL OR d.id = :departmentId)
              AND (:semesterId IS NULL OR sem.id = :semesterId)
              AND (:status IS NULL OR s.verificationStatus = :status)
              AND (:activeOnly = false OR s.active = true)
            ORDER BY s.rollNumber ASC
            """)
    List<Student> findFilteredWithDetails(
            @Param("departmentId") Long departmentId,
            @Param("semesterId") Long semesterId,
            @Param("status") StudentVerificationStatus status,
            @Param("activeOnly") boolean activeOnly);

    @Query("""
            SELECT s FROM Student s
            JOIN FETCH s.user u
            JOIN FETCH s.department d
            JOIN FETCH s.semester sem
            JOIN FETCH sem.academicYear
            WHERE s.active = true
              AND s.verificationStatus <> com.eacademics.server.enums.StudentVerificationStatus.REJECTED
              AND sem.id = :semesterId
              AND d.id IN :departmentIds
            ORDER BY s.rollNumber ASC
            """)
    List<Student> findEligibleRosterForClass(
            @Param("semesterId") Long semesterId,
            @Param("departmentIds") Set<Long> departmentIds);
}
