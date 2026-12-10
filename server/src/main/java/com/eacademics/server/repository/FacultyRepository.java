package com.eacademics.server.repository;

import com.eacademics.server.entity.Faculty;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FacultyRepository extends JpaRepository<Faculty, Long> {

    boolean existsByUserId(UUID userId);

    boolean existsByUserIdAndActiveTrue(UUID userId);

    boolean existsByEmployeeCodeIgnoreCase(String employeeCode);

    @Query("""
            SELECT f FROM Faculty f
            JOIN FETCH f.user u
            JOIN FETCH f.department d
            LEFT JOIN FETCH f.assignedBy
            LEFT JOIN FETCH f.assignedByAdmin
            WHERE f.id = :id
            """)
    Optional<Faculty> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT f FROM Faculty f
            JOIN FETCH f.user u
            JOIN FETCH f.department d
            LEFT JOIN FETCH f.assignedBy
            LEFT JOIN FETCH f.assignedByAdmin
            WHERE u.id = :userId
            """)
    Optional<Faculty> findByUserIdWithDetails(@Param("userId") UUID userId);

    @Query("""
            SELECT f FROM Faculty f
            JOIN FETCH f.user u
            JOIN FETCH f.department d
            LEFT JOIN FETCH f.assignedBy
            LEFT JOIN FETCH f.assignedByAdmin
            WHERE (:activeOnly = false OR f.active = true)
            ORDER BY u.displayName ASC, f.id ASC
            """)
    List<Faculty> findAllWithDetails(@Param("activeOnly") boolean activeOnly);

    @Query("""
            SELECT f FROM Faculty f
            JOIN FETCH f.user u
            JOIN FETCH f.department d
            LEFT JOIN FETCH f.assignedBy
            LEFT JOIN FETCH f.assignedByAdmin
            WHERE d.id = :departmentId
              AND (:activeOnly = false OR f.active = true)
            ORDER BY u.displayName ASC, f.id ASC
            """)
    List<Faculty> findByDepartmentIdWithDetails(
            @Param("departmentId") Long departmentId,
            @Param("activeOnly") boolean activeOnly);
}
