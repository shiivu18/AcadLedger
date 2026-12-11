package com.acadledger.service;

import com.acadledger.domain.entity.AcademicResult;
import com.acadledger.domain.entity.Department;
import com.acadledger.domain.entity.StudentProfile;
import com.acadledger.dto.PageResponse;
import com.acadledger.dto.StudentDtos.CreateStudentRequest;
import com.acadledger.dto.StudentDtos.StudentSummaryResponse;
import com.acadledger.dto.StudentDtos.UpdateStudentRequest;
import com.acadledger.engine.GradingPolicyEngine;
import com.acadledger.engine.GradingPolicyEngine.CreditResultItem;
import com.acadledger.engine.GradingPolicyEngine.GpaSummary;
import com.acadledger.exception.ConflictException;
import com.acadledger.exception.ResourceNotFoundException;
import com.acadledger.repository.AcademicResultRepository;
import com.acadledger.repository.DepartmentRepository;
import com.acadledger.repository.StudentProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StudentService {

    private final StudentProfileRepository studentRepository;
    private final DepartmentRepository departmentRepository;
    private final AcademicResultRepository resultRepository;
    private final GradingPolicyEngine gradingPolicyEngine;
    private final AuditService auditService;

    public StudentService(
            StudentProfileRepository studentRepository,
            DepartmentRepository departmentRepository,
            AcademicResultRepository resultRepository,
            GradingPolicyEngine gradingPolicyEngine,
            AuditService auditService
    ) {
        this.studentRepository = studentRepository;
        this.departmentRepository = departmentRepository;
        this.resultRepository = resultRepository;
        this.gradingPolicyEngine = gradingPolicyEngine;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<StudentSummaryResponse> search(
            String deptCode,
            Integer semester,
            String query,
            Pageable pageable
    ) {
        String normalizedDept = (deptCode == null || deptCode.isBlank()) ? null : deptCode.trim();
        String normalizedQuery = (query == null || query.isBlank()) ? null : query.trim();

        Page<StudentProfile> page = studentRepository.search(normalizedDept, semester, normalizedQuery, pageable);
        List<Long> studentIds = page.getContent().stream().map(StudentProfile::getId).toList();

        Map<Long, List<AcademicResult>> resultsByStudent = studentIds.isEmpty()
                ? Map.of()
                : resultRepository.findAllForAnalytics(normalizedDept, null).stream()
                        .filter(r -> studentIds.contains(r.getStudent().getId()))
                        .collect(Collectors.groupingBy(r -> r.getStudent().getId()));

        Page<StudentSummaryResponse> mapped = page.map(student -> {
            List<AcademicResult> results = resultsByStudent.getOrDefault(student.getId(), List.of());
            return toSummary(student, results);
        });
        return PageResponse.from(mapped);
    }

    @Transactional(readOnly = true)
    public StudentSummaryResponse getById(Long id) {
        StudentProfile student = studentRepository.findWithDepartmentById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + id));
        List<AcademicResult> results = resultRepository.findByStudentIdOrderBySemesterAscCourseCodeAsc(id);
        return toSummary(student, results);
    }

    @Transactional
    public StudentSummaryResponse create(CreateStudentRequest req) {
        String roll = req.rollNumber().trim().toUpperCase();
        String email = req.email().trim().toLowerCase();

        if (studentRepository.existsByRollNumberIgnoreCase(roll)) {
            throw new ConflictException("Student already exists with rollNumber: " + roll);
        }
        if (studentRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Student already exists with email: " + email);
        }
        Department dept = departmentRepository.findByCodeIgnoreCase(req.departmentCode().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + req.departmentCode()));

        StudentProfile student = new StudentProfile(
                roll,
                req.fullName().trim(),
                email,
                dept,
                req.admissionYear(),
                req.currentSemester()
        );
        StudentProfile saved = studentRepository.save(student);
        auditService.record("CREATE_STUDENT", "STUDENT", String.valueOf(saved.getId()),
                null, saved.getRollNumber() + " (" + saved.getFullName() + ")");
        return toSummary(saved, List.of());
    }

    @Transactional
    public StudentSummaryResponse update(Long id, UpdateStudentRequest req) {
        StudentProfile student = studentRepository.findWithDepartmentById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + id));

        String newEmail = req.email().trim().toLowerCase();
        if (!student.getEmail().equalsIgnoreCase(newEmail) && studentRepository.existsByEmailIgnoreCase(newEmail)) {
            throw new ConflictException("Email already in use: " + newEmail);
        }
        Department dept = departmentRepository.findByCodeIgnoreCase(req.departmentCode().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + req.departmentCode()));

        String before = student.getFullName() + "|sem=" + student.getCurrentSemester() + "|active=" + student.isActive();

        student.setFullName(req.fullName().trim());
        student.setEmail(newEmail);
        student.setDepartment(dept);
        student.setCurrentSemester(req.currentSemester());
        student.setActive(req.active());

        StudentProfile saved = studentRepository.save(student);
        String after = saved.getFullName() + "|sem=" + saved.getCurrentSemester() + "|active=" + saved.isActive();
        auditService.record("UPDATE_STUDENT", "STUDENT", String.valueOf(saved.getId()), before, after);

        List<AcademicResult> results = resultRepository.findByStudentIdOrderBySemesterAscCourseCodeAsc(id);
        return toSummary(saved, results);
    }

    @Transactional
    public void delete(Long id) {
        StudentProfile student = studentRepository.findWithDepartmentById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + id));
        String snapshot = student.getRollNumber() + " (" + student.getFullName() + ")";
        studentRepository.delete(student);
        auditService.record("DELETE_STUDENT", "STUDENT", String.valueOf(id), snapshot, null);
    }

    public StudentSummaryResponse toSummary(StudentProfile student, List<AcademicResult> results) {
        List<CreditResultItem> items = results.stream()
                .map(r -> new CreditResultItem(r.getCourse().getCredits(), r.getGradePoints(), r.isPassed()))
                .toList();
        GpaSummary gpa = gradingPolicyEngine.computeGpa(items);
        return new StudentSummaryResponse(
                student.getId(),
                student.getRollNumber(),
                student.getFullName(),
                student.getEmail(),
                student.getDepartment().getCode(),
                student.getDepartment().getName(),
                student.getAdmissionYear(),
                student.getCurrentSemester(),
                student.isActive(),
                gpa.gpa(),
                gpa.earnedCredits(),
                gpa.backlogCount(),
                student.getUpdatedAt()
        );
    }
}
