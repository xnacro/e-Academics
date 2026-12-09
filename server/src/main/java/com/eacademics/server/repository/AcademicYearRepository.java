package com.eacademics.server.repository;

import com.eacademics.server.entity.AcademicYear;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, Long> {

    boolean existsByLabel(String label);

    boolean existsByLabelAndIdNot(String label, Long id);

    Optional<AcademicYear> findByCurrentTrue();

    List<AcademicYear> findAllByActiveTrueOrderByStartDateDesc();

    List<AcademicYear> findAllByOrderByStartDateDesc();
}
