package com.eacademics.server.repository;

import com.eacademics.server.entity.Identity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdentityRepository extends JpaRepository<Identity, UUID> {

    Optional<Identity> findByIssuerAndProviderSubject(String issuer, String providerSubject);
}