package com.eacademics.server.entity;

import com.eacademics.server.enums.SubjectType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "academics", name = "faculty_classes")
public class FacultyClass {

    private static final Pattern BATCH_LABEL_PATTERN = Pattern.compile("^[0-9]{4}-[0-9]{4}$");
    private static final Pattern JOIN_CODE_PATTERN = Pattern.compile("^[A-Z0-9][A-Z0-9_-]{3,19}$");

    private static final Set<String> MINOR_WORDS = Set.of(
            "a", "an", "and", "at", "by", "for", "in", "of", "on", "or", "the", "to", "via", "with");

    private static final Map<String, String> SPECIAL_TERMS = Map.ofEntries(
            Map.entry("AI", "AI"),
            Map.entry("ML", "ML"),
            Map.entry("DL", "DL"),
            Map.entry("DS", "DS"),
            Map.entry("IOT", "IoT"),
            Map.entry("DBMS", "DBMS"),
            Map.entry("RDBMS", "RDBMS"),
            Map.entry("OS", "OS"),
            Map.entry("CN", "CN"),
            Map.entry("DSA", "DSA"),
            Map.entry("OOP", "OOP"),
            Map.entry("OOPS", "OOPs"),
            Map.entry("SQL", "SQL"),
            Map.entry("NOSQL", "NoSQL"),
            Map.entry("API", "API"),
            Map.entry("REST", "REST"),
            Map.entry("HTML", "HTML"),
            Map.entry("CSS", "CSS"),
            Map.entry("JS", "JS"),
            Map.entry("TS", "TS"),
            Map.entry("UI", "UI"),
            Map.entry("UX", "UX"),
            Map.entry("VLSI", "VLSI"),
            Map.entry("CAD", "CAD"),
            Map.entry("CAM", "CAM"),
            Map.entry("AWS", "AWS"),
            Map.entry("GCP", "GCP"),
            Map.entry("NLP", "NLP"),
            Map.entry("CV", "CV"),
            Map.entry("IT", "IT"),
            Map.entry("CS", "CS"),
            Map.entry("CSE", "CSE"),
            Map.entry("ECE", "ECE"),
            Map.entry("EEE", "EEE"),
            Map.entry("ME", "ME"),
            Map.entry("CE", "CE"),
            Map.entry("SE", "SE"),
            Map.entry("TCP", "TCP"),
            Map.entry("IP", "IP"),
            Map.entry("HTTP", "HTTP"),
            Map.entry("HTTPS", "HTTPS"),
            Map.entry("CPU", "CPU"),
            Map.entry("GPU", "GPU"),
            Map.entry("DAA", "DAA"),
            Map.entry("TOC", "TOC"),
            Map.entry("COA", "COA"),
            Map.entry("C++", "C++"),
            Map.entry("C#", "C#"),
            Map.entry("PHP", "PHP"),
            Map.entry("XML", "XML"),
            Map.entry("JSON", "JSON"),
            Map.entry("I", "I"),
            Map.entry("II", "II"),
            Map.entry("III", "III"),
            Map.entry("IV", "IV"),
            Map.entry("V", "V"),
            Map.entry("VI", "VI"));

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "faculty_id", nullable = false)
    private Faculty faculty;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    private Semester semester;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            schema = "academics",
            name = "faculty_class_departments",
            joinColumns = @JoinColumn(name = "faculty_class_id"),
            inverseJoinColumns = @JoinColumn(name = "department_id"))
    private Set<Department> allowedDepartments = new LinkedHashSet<>();

    @Column(name = "batch_label", length = 20)
    private String batchLabel;

    @Column(name = "subject_name", nullable = false, length = 150)
    private String subjectName;

    @Column(name = "subject_code", length = 30)
    private String subjectCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 20)
    private SubjectType subjectType = SubjectType.THEORY;

    @Column(name = "join_code", nullable = false, unique = true, length = 20)
    private String joinCode;

    @Column(name = "open_to_departments", nullable = false)
    private boolean openToDepartments = true;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = { EventType.INSERT, EventType.UPDATE })
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected FacultyClass() {
    }

    public FacultyClass(
            Faculty faculty,
            Semester semester,
            Collection<Department> allowedDepartments,
            String batchLabel,
            String subjectName,
            String subjectCode,
            SubjectType subjectType,
            String joinCode,
            boolean openToDepartments) {
        setFaculty(faculty);
        setSemester(semester);
        replaceAllowedDepartments(allowedDepartments);
        setBatchLabel(batchLabel);
        setSubjectName(subjectName);
        setSubjectCode(subjectCode);
        setSubjectType(subjectType);
        setJoinCode(joinCode);
        this.openToDepartments = openToDepartments;
        this.active = true;
    }

    public Long getId() {
        return id;
    }

    public Faculty getFaculty() {
        return faculty;
    }

    public void setFaculty(Faculty faculty) {
        if (faculty == null) {
            throw new IllegalArgumentException("Faculty is required");
        }
        this.faculty = faculty;
    }

    public Semester getSemester() {
        return semester;
    }

    public void setSemester(Semester semester) {
        if (semester == null) {
            throw new IllegalArgumentException("Semester is required");
        }
        this.semester = semester;
    }

    public Set<Department> getAllowedDepartments() {
        return Collections.unmodifiableSet(allowedDepartments);
    }

    public void replaceAllowedDepartments(Collection<Department> departments) {
        if (departments == null || departments.isEmpty()) {
            throw new IllegalArgumentException("At least one department is required");
        }
        for (Department department : departments) {
            if (department == null) {
                throw new IllegalArgumentException("Allowed departments cannot contain null entries");
            }
        }
        this.allowedDepartments.clear();
        this.allowedDepartments.addAll(departments);
    }

    public String getBatchLabel() {
        return batchLabel;
    }

    public void setBatchLabel(String batchLabel) {
        this.batchLabel = normalizeBatchLabel(batchLabel);
    }

    public String getSubjectName() {
        return subjectName;
    }

    public void setSubjectName(String subjectName) {
        this.subjectName = formatSubjectName(subjectName);
    }

    public String getSubjectCode() {
        return subjectCode;
    }

    public void setSubjectCode(String subjectCode) {
        this.subjectCode = normalizeSubjectCode(subjectCode);
    }

    public SubjectType getSubjectType() {
        return subjectType;
    }

    public void setSubjectType(SubjectType subjectType) {
        this.subjectType = subjectType != null ? subjectType : SubjectType.THEORY;
    }

    public String getJoinCode() {
        return joinCode;
    }

    public void setJoinCode(String joinCode) {
        this.joinCode = normalizeJoinCode(joinCode);
    }

    public boolean isOpenToDepartments() {
        return openToDepartments;
    }

    public void setOpenToDepartments(boolean openToDepartments) {
        this.openToDepartments = openToDepartments;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public static String normalizeBatchLabel(String rawBatchLabel) {
        if (rawBatchLabel == null) {
            return null;
        }
        String normalized = rawBatchLabel.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        if (!BATCH_LABEL_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Batch label must follow YYYY-YYYY format (for example, 2025-2029)");
        }
        int startYear = Integer.parseInt(normalized.substring(0, 4));
        int endYear = Integer.parseInt(normalized.substring(5, 9));
        if (endYear <= startYear) {
            throw new IllegalArgumentException("Batch label end year must be after start year");
        }
        return normalized;
    }

    public static String formatSubjectName(String rawSubjectName) {
        if (rawSubjectName == null) {
            throw new IllegalArgumentException("Subject name is required");
        }
        String collapsed = rawSubjectName.trim().replaceAll("\\s+", " ");
        if (collapsed.isEmpty()) {
            throw new IllegalArgumentException("Subject name is required");
        }
        if (collapsed.length() > 150) {
            throw new IllegalArgumentException("Subject name cannot exceed 150 characters");
        }

        String[] tokens = collapsed.split(" ");
        StringBuilder formatted = new StringBuilder(collapsed.length());
        for (int i = 0; i < tokens.length; i++) {
            if (i > 0) {
                formatted.append(' ');
            }
            boolean isEdgeToken = (i == 0 || i == tokens.length - 1);
            formatted.append(formatCompositeToken(tokens[i], isEdgeToken));
        }

        String result = formatted.toString();
        if (result.length() > 150) {
            throw new IllegalArgumentException("Subject name cannot exceed 150 characters");
        }
        return result;
    }

    private static String formatCompositeToken(String token, boolean isEdgeToken) {
        int ampIdx = token.indexOf('&');
        if (ampIdx >= 0) {
            return formatSplitParts(token, "&", isEdgeToken);
        }
        int slashIdx = token.indexOf('/');
        if (slashIdx >= 0) {
            return formatSplitParts(token, "/", isEdgeToken);
        }
        int hyphenIdx = token.indexOf('-');
        if (hyphenIdx >= 0) {
            return formatSplitParts(token, "-", isEdgeToken);
        }
        return formatWord(token, isEdgeToken);
    }

    private static String formatSplitParts(String token, String delimiter, boolean isEdgeToken) {
        String[] parts = token.split(Pattern.quote(delimiter), -1);
        StringBuilder sb = new StringBuilder(token.length());
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(delimiter);
            }
            if (!parts[i].isEmpty()) {
                sb.append(formatCompositeToken(parts[i], isEdgeToken && (i == 0 || i == parts.length - 1)));
            }
        }
        return sb.toString();
    }

    private static String formatWord(String word, boolean capitalizeMinor) {
        String upper = word.toUpperCase(Locale.ROOT);
        String special = SPECIAL_TERMS.get(upper);
        if (special != null) {
            return special;
        }

        String lower = word.toLowerCase(Locale.ROOT);
        if (!capitalizeMinor && MINOR_WORDS.contains(lower)) {
            return lower;
        }

        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    public static String normalizeSubjectCode(String rawCode) {
        if (rawCode == null) {
            return null;
        }
        String normalized = rawCode.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.length() > 30) {
            throw new IllegalArgumentException("Subject code cannot exceed 30 characters");
        }
        return normalized;
    }

    public static String normalizeJoinCode(String rawJoinCode) {
        if (rawJoinCode == null) {
            throw new IllegalArgumentException("Join code is required");
        }
        String normalized = rawJoinCode.trim().toUpperCase(Locale.ROOT);
        if (!JOIN_CODE_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Join code must be 4-20 uppercase alphanumeric characters (hyphens or underscores allowed)");
        }
        return normalized;
    }
}
