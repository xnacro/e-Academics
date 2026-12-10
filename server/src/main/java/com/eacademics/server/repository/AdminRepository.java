package com.eacademics.server.repository;

import com.eacademics.server.entity.Admin;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminRepository extends JpaRepository<Admin, Long> {

    boolean existsByUserId(UUID userId);

    boolean existsByUserIdAndActiveTrue(UUID userId);

    boolean existsBySuperAdminTrueAndActiveTrue();

    long countBySuperAdminTrueAndActiveTrue();

    Optional<Admin> findByUserId(UUID userId);

    @Query("""
            SELECT a FROM Admin a
            JOIN FETCH a.user u
            LEFT JOIN FETCH a.assignedBy
            WHERE a.id = :id
            """)
    Optional<Admin> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT a FROM Admin a
            JOIN FETCH a.user u
            LEFT JOIN FETCH a.assignedBy
            WHERE u.id = :userId
            """)
    Optional<Admin> findByUserIdWithDetails(@Param("userId") UUID userId);

    @Query("""
            SELECT a FROM Admin a
            JOIN FETCH a.user u
            LEFT JOIN FETCH a.assignedBy
            WHERE (:activeOnly = false OR a.active = true)
            ORDER BY a.superAdmin DESC, a.createdAt ASC, a.id ASC
            """)
    List<Admin> findAllWithDetails(@Param("activeOnly") boolean activeOnly);
}
