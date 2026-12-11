package com.acadledger.service;

import com.acadledger.domain.entity.Course;
import com.acadledger.domain.entity.Department;
import com.acadledger.dto.CourseDtos.CourseResponse;
import com.acadledger.dto.CourseDtos.CreateCourseRequest;
import com.acadledger.dto.CourseDtos.DepartmentResponse;
import com.acadledger.exception.BusinessRuleException;
import com.acadledger.exception.ConflictException;
import com.acadledger.exception.ResourceNotFoundException;
import com.acadledger.repository.CourseRepository;
import com.acadledger.repository.DepartmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CourseService {

    private final CourseRepository courseRepository;
    private final DepartmentRepository departmentRepository;
    private final AuditService auditService;

    public CourseService(
            CourseRepository courseRepository,
            DepartmentRepository departmentRepository,
            AuditService auditService
    ) {
        this.courseRepository = courseRepository;
        this.departmentRepository = departmentRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> listDepartments() {
        return departmentRepository.findAll().stream()
                .map(d -> new DepartmentResponse(d.getId(), d.getCode(), d.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> listCourses(String departmentCode, Integer semester) {
        String normalizedDept = (departmentCode == null || departmentCode.isBlank()) ? null : departmentCode.trim();
        return courseRepository.findFiltered(normalizedDept, semester).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CourseResponse createCourse(CreateCourseRequest req) {
        if (courseRepository.existsByCodeIgnoreCase(req.code().trim())) {
            throw new ConflictException("Course code already exists: " + req.code());
        }
        if (req.passMarks() > req.maxMarks()) {
            throw new BusinessRuleException("passMarks cannot exceed maxMarks");
        }
        Department dept = departmentRepository.findByCodeIgnoreCase(req.departmentCode().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + req.departmentCode()));

        Course course = new Course(
                req.code().trim().toUpperCase(),
                req.title().trim(),
                dept,
                req.semester(),
                req.credits(),
                req.maxMarks(),
                req.passMarks()
        );
        Course saved = courseRepository.save(course);
        auditService.record("CREATE_COURSE", "COURSE", String.valueOf(saved.getId()),
                null, saved.getCode() + " (" + saved.getCredits() + " cr)");
        return toResponse(saved);
    }

    private CourseResponse toResponse(Course c) {
        return new CourseResponse(
                c.getId(),
                c.getCode(),
                c.getTitle(),
                c.getDepartment().getCode(),
                c.getSemester(),
                c.getCredits(),
                c.getMaxMarks(),
                c.getPassMarks()
        );
    }
}
