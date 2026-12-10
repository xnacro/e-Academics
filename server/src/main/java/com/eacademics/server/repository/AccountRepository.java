package com.eacademics.server.repository;

import com.eacademics.server.entity.Account;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, UUID id);

    Optional<Account> findByPrimaryEmailIgnoreCase(String primaryEmail);

    Optional<Account> findFirstByPrimaryEmailIgnoreCaseOrderByCreatedAtAsc(String primaryEmail);

    List<Account> findAllByOrderByCreatedAtDesc();
}