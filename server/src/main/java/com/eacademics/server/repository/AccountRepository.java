package com.eacademics.server.repository;

import com.eacademics.server.entity.Account;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    interface AccountAuthView {
        Account.Status getAccountStatus();

        boolean isVerifiedFaculty();

        boolean isActiveStudent();

        boolean isVerifiedCr();
    }

    @Query("""
            SELECT a.accountStatus AS accountStatus,
                   CASE WHEN f.id IS NOT NULL THEN true ELSE false END AS verifiedFaculty,
                   CASE WHEN s.id IS NOT NULL THEN true ELSE false END AS activeStudent,
                   CASE WHEN s.id IS NOT NULL AND s.verificationStatus = com.eacademics.server.enums.StudentVerificationStatus.VERIFIED AND s.cr = true THEN true ELSE false END AS verifiedCr
            FROM Account a
            LEFT JOIN Faculty f ON f.user = a AND f.active = true AND f.verificationStatus = com.eacademics.server.enums.FacultyVerificationStatus.VERIFIED
            LEFT JOIN Student s ON s.user = a AND s.active = true
            WHERE a.id = :userId
            """)
    Optional<AccountAuthView> findAuthViewById(@Param("userId") UUID userId);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, UUID id);

    Optional<Account> findByPrimaryEmailIgnoreCase(String primaryEmail);

    Optional<Account> findFirstByPrimaryEmailIgnoreCaseOrderByCreatedAtAsc(String primaryEmail);

    List<Account> findAllByOrderByCreatedAtDesc();
}