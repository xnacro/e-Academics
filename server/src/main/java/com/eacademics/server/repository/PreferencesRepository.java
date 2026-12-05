package com.eacademics.server.repository;

import com.eacademics.server.entity.Preferences;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PreferencesRepository extends JpaRepository<Preferences, UUID> {
}
