package com.eacademics.server.repository;

import com.eacademics.server.entity.Department;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    Optional<Department> findByCodeIgnoreCase(String code);

    List<Department> findAllByActiveTrueOrderByNameAsc();

    List<Department> findAllByOrderByNameAsc();
}