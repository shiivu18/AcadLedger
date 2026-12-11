package com.acadledger.service;

import com.acadledger.domain.entity.AcademicResult;
import com.acadledger.domain.entity.Course;
import com.acadledger.domain.entity.StudentProfile;
import com.acadledger.domain.entity.User;
import com.acadledger.domain.enums.ResultStatus;
import com.acadledger.dto.PageResponse;
import com.acadledger.dto.ResultDtos.*;
import com.acadledger.engine.GradingPolicyEngine;
import com.acadledger.engine.GradingPolicyEngine.GradeEvaluation;
import com.acadledger.exception.BusinessRuleException;
import com.acadledger.exception.ConflictException;
import com.acadledger.exception.ResourceNotFoundException;
import com.acadledger.repository.AcademicResultRepository;
import com.acadledger.repository.CourseRepository;
import com.acadledger.repository.StudentProfileRepository;
import com.acadledger.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ResultService {

    private final AcademicResultRepository resultRepository;
    private final StudentProfileRepository studentRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final GradingPolicyEngine gradingPolicyEngine;
    private final AuditService auditService;

    public ResultService(
            AcademicResultRepository resultRepository,
            StudentProfileRepository studentRepository,
            CourseRepository courseRepository,
            UserRepository userRepository,
            GradingPolicyEngine gradingPolicyEngine,
            AuditService auditService
    ) {
        this.resultRepository = resultRepository;
        this.studentRepository = studentRepository;
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
        this.gradingPolicyEngine = gradingPolicyEngine;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ResultResponse> search(
            Integer semester,
            ResultStatus status,
            String courseCode,
            String deptCode,
            Long studentId,
            Pageable pageable
    ) {
        String normalizedCourse = (courseCode == null || courseCode.isBlank()) ? null : courseCode.trim();
        String normalizedDept = (deptCode == null || deptCode.isBlank()) ? null : deptCode.trim();
        Page<ResultResponse> page = resultRepository
                .search(semester, status, normalizedCourse, normalizedDept, studentId, pageable)
                .map(this::toResponse);
        return PageResponse.from(page);
    }

    @Transactional
    public ResultResponse upsertResult(UpsertResultRequest req, Long actorUserId) {
        StudentProfile student = studentRepository.findWithDepartmentById(req.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + req.studentId()));
        Course course = courseRepository.findById(req.courseId())
                .orElseThrow(() -> new ResourceNotFoundException("Course not found: " + req.courseId()));

        if (req.marksObtained() > course.getMaxMarks()) {
            throw new BusinessRuleException("marksObtained cannot exceed course maxMarks (" + course.getMaxMarks() + ")");
        }

        User actor = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;
        AcademicResult result = resultRepository
                .findByStudentIdAndCourseIdAndSemester(student.getId(), course.getId(), req.semester())
                .orElse(null);

        String beforeState = null;
        if (result != null) {
            if (result.getStatus() == ResultStatus.PUBLISHED) {
                throw new BusinessRuleException(
                        "Cannot directly modify a PUBLISHED result. Submit a re-evaluation request instead.");
            }
            if (req.expectedVersion() != null && !req.expectedVersion().equals(result.getVersion())) {
                throw new ConflictException(
                        "Result was updated concurrently (expected version " + req.expectedVersion()
                                + ", current " + result.getVersion() + ").");
            }
            beforeState = "marks=" + result.getMarksObtained() + ",grade=" + result.getGradeLetter();
        } else {
            result = new AcademicResult();
            result.setStudent(student);
            result.setCourse(course);
            result.setSemester(req.semester());
        }

        GradeEvaluation eval = gradingPolicyEngine.evaluate(
                req.marksObtained(), course.getMaxMarks(), course.getPassMarks());

        result.setAcademicYear(req.academicYear().trim());
        result.setMarksObtained(req.marksObtained());
        result.setMaxMarks(course.getMaxMarks());
        result.setGradeLetter(eval.grade().getSymbol());
        result.setGradePoints(eval.gradePoints());
        result.setPassed(eval.passed());
        result.setStatus(ResultStatus.DRAFT);
        result.setSubmittedBy(actor);

        AcademicResult saved = resultRepository.save(result);
        String afterState = "marks=" + saved.getMarksObtained() + ",grade=" + saved.getGradeLetter() + ",status=DRAFT";
        auditService.record(
                beforeState == null ? "CREATE_RESULT" : "UPDATE_RESULT",
                "ACADEMIC_RESULT",
                String.valueOf(saved.getId()),
                beforeState,
                afterState
        );
        return toResponse(saved);
    }

    @Transactional
    public ResultResponse updateMarks(Long resultId, UpdateMarksRequest req, Long actorUserId) {
        AcademicResult result = resultRepository.findDetailedById(resultId)
                .orElseThrow(() -> new ResourceNotFoundException("Result not found: " + resultId));

        if (result.getStatus() == ResultStatus.PUBLISHED) {
            throw new BusinessRuleException(
                    "Cannot directly modify a PUBLISHED result. Use the re-evaluation workflow.");
        }
        if (!req.expectedVersion().equals(result.getVersion())) {
            throw new ConflictException(
                    "Stale version for result " + resultId + ". Expected " + req.expectedVersion()
                            + " but found " + result.getVersion() + ". Refresh and retry.");
        }

        Course course = result.getCourse();
        if (req.marksObtained() > course.getMaxMarks()) {
            throw new BusinessRuleException("marksObtained cannot exceed course maxMarks (" + course.getMaxMarks() + ")");
        }

        String beforeState = "marks=" + result.getMarksObtained() + ",grade=" + result.getGradeLetter();
        GradeEvaluation eval = gradingPolicyEngine.evaluate(
                req.marksObtained(), course.getMaxMarks(), course.getPassMarks());

        result.setMarksObtained(req.marksObtained());
        result.setGradeLetter(eval.grade().getSymbol());
        result.setGradePoints(eval.gradePoints());
        result.setPassed(eval.passed());
        if (actorUserId != null) {
            userRepository.findById(actorUserId).ifPresent(result::setSubmittedBy);
        }

        AcademicResult saved = resultRepository.save(result);
        String afterState = "marks=" + saved.getMarksObtained() + ",grade=" + saved.getGradeLetter();
        auditService.record("UPDATE_MARKS", "ACADEMIC_RESULT", String.valueOf(saved.getId()), beforeState, afterState);
        return toResponse(saved);
    }

    @Transactional
    public WorkflowTransitionResponse submitSemesterResults(SubmitResultsRequest req, Long actorUserId) {
        String normalizedDept = (req.departmentCode() == null || req.departmentCode().isBlank())
                ? null : req.departmentCode().trim();
        List<AcademicResult> drafts = resultRepository.findBySemesterAndDepartmentAndStatuses(
                req.semester(), normalizedDept, List.of(ResultStatus.DRAFT)
        );
        if (drafts.isEmpty()) {
            return new WorkflowTransitionResponse(0, 0, "No DRAFT results found for semester " + req.semester());
        }

        User actor = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;
        for (AcademicResult r : drafts) {
            r.setStatus(ResultStatus.SUBMITTED);
            if (actor != null) {
                r.setSubmittedBy(actor);
            }
        }
        resultRepository.saveAll(drafts);
        auditService.record(
                "SUBMIT_SEMESTER_RESULTS",
                "SEMESTER",
                "S" + req.semester() + (normalizedDept != null ? "-" + normalizedDept : ""),
                "DRAFT(" + drafts.size() + ")",
                "SUBMITTED(" + drafts.size() + ")"
        );
        return new WorkflowTransitionResponse(
                drafts.size(), 0, "Submitted " + drafts.size() + " result(s) for verification."
        );
    }

    public ResultResponse toResponse(AcademicResult r) {
        return new ResultResponse(
                r.getId(),
                r.getStudent().getId(),
                r.getStudent().getRollNumber(),
                r.getStudent().getFullName(),
                r.getStudent().getDepartment().getCode(),
                r.getCourse().getId(),
                r.getCourse().getCode(),
                r.getCourse().getTitle(),
                r.getCourse().getCredits(),
                r.getSemester(),
                r.getAcademicYear(),
                r.getMarksObtained(),
                r.getMaxMarks(),
                r.getGradeLetter(),
                r.getGradePoints(),
                r.isPassed(),
                r.getStatus(),
                r.getVersion(),
                r.getPublishedAt(),
                r.getUpdatedAt()
        );
    }
}
