package com.eacademics.server.repository.admin;

import com.eacademics.server.entity.admin.Admin;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence gateway for standalone Admin Console operator accounts.
 */
public interface AdminRepository extends JpaRepository<Admin, UUID> {

    Optional<Admin> findByLoginIdIgnoreCase(String loginId);

    boolean existsByLoginIdIgnoreCase(String loginId);

    boolean existsBySuperAdminTrue();

    boolean existsBySuperAdminTrueAndActiveTrue();

    long countBySuperAdminTrueAndActiveTrue();

    Optional<Admin> findFirstBySuperAdminTrueOrderByCreatedAtAsc();

    @Query("""
            SELECT a FROM Admin a
            LEFT JOIN FETCH a.assignedBy
            WHERE a.id = :id
            """)
    Optional<Admin> findByIdWithDetails(@Param("id") UUID id);

    @Query("""
            SELECT a FROM Admin a
            LEFT JOIN FETCH a.assignedBy
            WHERE (:activeOnly = false OR a.active = true)
            ORDER BY a.superAdmin DESC, a.createdAt ASC, a.id ASC
            """)
    List<Admin> findAllWithDetails(@Param("activeOnly") boolean activeOnly);
}
