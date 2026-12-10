package com.eacademics.server.entity;

import com.eacademics.server.entity.admin.Admin;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "academics", name = "faculty")
@DynamicUpdate
public class Faculty {

    private static final Pattern EMPLOYEE_CODE_FORMAT = Pattern.compile("[A-Z0-9][A-Z0-9_-]{1,29}");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true, updatable = false)
    private Account user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @Column(name = "employee_code", nullable = false, unique = true, length = 30, updatable = false)
    private String employeeCode;

    @Column(nullable = false, length = 100)
    private String designation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by_user_id", updatable = false)
    private Account assignedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by_admin_id", updatable = false)
    private Admin assignedByAdmin;

    @Column(nullable = false)
    private boolean active = true;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected Faculty() {
        // Required by JPA.
    }

    public Faculty(
            Account user,
            Department department,
            String employeeCode,
            String designation,
            Account assignedBy) {
        this.user = Objects.requireNonNull(user, "User account is required");
        this.employeeCode = normalizeEmployeeCode(employeeCode);
        this.assignedBy = assignedBy;
        updateDetails(department, designation);
    }

    public Faculty(
            Account user,
            Department department,
            String employeeCode,
            String designation,
            Admin assignedByAdmin) {
        this.user = Objects.requireNonNull(user, "User account is required");
        this.employeeCode = normalizeEmployeeCode(employeeCode);
        this.assignedByAdmin = Objects.requireNonNull(assignedByAdmin, "Assigning admin is required");
        updateDetails(department, designation);
    }

    public void updateDetails(Department department, String designation) {
        this.department = Objects.requireNonNull(department, "Department is required");
        this.designation = normalizeDesignation(designation);
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public Account getUser() {
        return user;
    }

    public Department getDepartment() {
        return department;
    }

    public String getEmployeeCode() {
        return employeeCode;
    }

    public String getDesignation() {
        return designation;
    }

    public Account getAssignedBy() {
        return assignedBy;
    }

    public Admin getAssignedByAdmin() {
        return assignedByAdmin;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    private static String normalizeEmployeeCode(String employeeCode) {
        if (employeeCode == null) {
            throw new IllegalArgumentException("Employee code is required");
        }
        String normalized = employeeCode.strip().toUpperCase(Locale.ROOT);
        if (!EMPLOYEE_CODE_FORMAT.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Employee code must be 2-30 characters (A-Z, 0-9, _ or -) starting with a letter or digit");
        }
        return normalized;
    }

    private static String normalizeDesignation(String designation) {
        if (designation == null) {
            throw new IllegalArgumentException("Designation is required");
        }
        String trimmed = designation.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Designation cannot be blank");
        }
        if (trimmed.codePointCount(0, trimmed.length()) > 100) {
            throw new IllegalArgumentException("Designation exceeds 100 characters");
        }
        return trimmed;
    }
}
