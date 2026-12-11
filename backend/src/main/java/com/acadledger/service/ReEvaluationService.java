package com.acadledger.service;

import com.acadledger.domain.entity.AcademicResult;
import com.acadledger.domain.entity.Course;
import com.acadledger.domain.entity.ReEvaluationRequest;
import com.acadledger.domain.entity.User;
import com.acadledger.domain.enums.ReEvalStatus;
import com.acadledger.domain.enums.ResultStatus;
import com.acadledger.domain.enums.Role;
import com.acadledger.dto.PageResponse;
import com.acadledger.dto.ReEvalDtos.CreateReEvalRequest;
import com.acadledger.dto.ReEvalDtos.ReEvalResponse;
import com.acadledger.dto.ReEvalDtos.ReviewReEvalRequest;
import com.acadledger.engine.GradingPolicyEngine;
import com.acadledger.engine.GradingPolicyEngine.GradeEvaluation;
import com.acadledger.exception.BusinessRuleException;
import com.acadledger.exception.ConflictException;
import com.acadledger.exception.ResourceNotFoundException;
import com.acadledger.repository.AcademicResultRepository;
import com.acadledger.repository.ReEvaluationRequestRepository;
import com.acadledger.repository.StudentProfileRepository;
import com.acadledger.repository.UserRepository;
import com.acadledger.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class ReEvaluationService {

    private final ReEvaluationRequestRepository reEvalRepository;
    private final AcademicResultRepository resultRepository;
    private final StudentProfileRepository studentRepository;
    private final UserRepository userRepository;
    private final GradingPolicyEngine gradingPolicyEngine;
    private final TranscriptService transcriptService;
    private final AuditService auditService;

    public ReEvaluationService(
            ReEvaluationRequestRepository reEvalRepository,
            AcademicResultRepository resultRepository,
            StudentProfileRepository studentRepository,
            UserRepository userRepository,
            GradingPolicyEngine gradingPolicyEngine,
            TranscriptService transcriptService,
            AuditService auditService
    ) {
        this.reEvalRepository = reEvalRepository;
        this.resultRepository = resultRepository;
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.gradingPolicyEngine = gradingPolicyEngine;
        this.transcriptService = transcriptService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ReEvalResponse> list(ReEvalStatus status, UserPrincipal principal, Pageable pageable) {
        Long studentFilter = null;
        if (principal.getRole() == Role.STUDENT) {
            studentFilter = studentRepository.findByUserId(principal.getId())
                    .map(s -> s.getId())
                    .orElse(-1L);
        }
        Page<ReEvalResponse> page = reEvalRepository.search(status, studentFilter, pageable).map(this::toResponse);
        return PageResponse.from(page);
    }

    @Transactional
    public ReEvalResponse create(CreateReEvalRequest req, UserPrincipal principal) {
        AcademicResult result = resultRepository.findDetailedById(req.resultId())
                .orElseThrow(() -> new ResourceNotFoundException("Result not found: " + req.resultId()));

        if (result.getStatus() != ResultStatus.PUBLISHED) {
            throw new BusinessRuleException("Re-evaluation requests can only be filed for PUBLISHED results");
        }

        if (principal.getRole() == Role.STUDENT) {
            Long ownStudentId = studentRepository.findByUserId(principal.getId())
                    .map(s -> s.getId())
                    .orElse(null);
            if (!result.getStudent().getId().equals(ownStudentId)) {
                throw new AccessDeniedException("Students may only request re-evaluation for their own results");
            }
        }

        if (reEvalRepository.existsByResultIdAndStatus(result.getId(), ReEvalStatus.PENDING)) {
            throw new ConflictException("A PENDING re-evaluation request already exists for this result");
        }

        if (req.proposedMarks() != null && req.proposedMarks() > result.getMaxMarks()) {
            throw new BusinessRuleException("proposedMarks cannot exceed maxMarks (" + result.getMaxMarks() + ")");
        }

        User requester = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        ReEvaluationRequest entity = new ReEvaluationRequest();
        entity.setResult(result);
        entity.setStudent(result.getStudent());
        entity.setRequestedBy(requester);
        entity.setReason(req.reason().trim());
        entity.setOriginalMarks(result.getMarksObtained());
        entity.setProposedMarks(req.proposedMarks());
        entity.setStatus(ReEvalStatus.PENDING);

        ReEvaluationRequest saved = reEvalRepository.save(entity);
        auditService.record(
                "REQUEST_REEVALUATION",
                "RE_EVALUATION",
                String.valueOf(saved.getId()),
                "marks=" + result.getMarksObtained(),
                "PENDING(proposed=" + req.proposedMarks() + ")"
        );
        return toResponse(saved);
    }

    @Transactional
    public ReEvalResponse review(Long requestId, ReviewReEvalRequest req, UserPrincipal reviewerPrincipal) {
        ReEvaluationRequest reEval = reEvalRepository.findDetailedById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Re-evaluation request not found: " + requestId));

        if (reEval.getStatus() != ReEvalStatus.PENDING) {
            throw new BusinessRuleException("Re-evaluation request has already been reviewed");
        }

        User reviewer = userRepository.findById(reviewerPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer user not found"));

        AcademicResult result = reEval.getResult();
        Course course = result.getCourse();
        String beforeState = "marks=" + result.getMarksObtained() + ",grade=" + result.getGradeLetter();

        if (Boolean.TRUE.equals(req.approved())) {
            if (req.revisedMarks() == null) {
                throw new BusinessRuleException("revisedMarks is required when approving a re-evaluation");
            }
            if (req.revisedMarks() > course.getMaxMarks()) {
                throw new BusinessRuleException("revisedMarks cannot exceed maxMarks (" + course.getMaxMarks() + ")");
            }

            GradeEvaluation eval = gradingPolicyEngine.evaluate(
                    req.revisedMarks(), course.getMaxMarks(), course.getPassMarks());

            result.setMarksObtained(req.revisedMarks());
            result.setGradeLetter(eval.grade().getSymbol());
            result.setGradePoints(eval.gradePoints());
            result.setPassed(eval.passed());
            resultRepository.save(result);

            // Automatically re-sign the published transcript snapshot so cryptographic integrity stays valid
            transcriptService.issueOrUpdateSnapshot(
                    result.getStudent().getId(),
                    result.getSemester(),
                    result.getAcademicYear(),
                    reviewer
            );

            reEval.setStatus(ReEvalStatus.APPROVED);
            reEval.setApprovedMarks(req.revisedMarks());
        } else {
            reEval.setStatus(ReEvalStatus.REJECTED);
        }

        reEval.setReviewerComment(req.reviewerComment().trim());
        reEval.setReviewedBy(reviewer);
        reEval.setReviewedAt(Instant.now());

        ReEvaluationRequest saved = reEvalRepository.save(reEval);
        String afterState = "status=" + saved.getStatus() + ",marks=" + result.getMarksObtained()
                + ",grade=" + result.getGradeLetter();
        auditService.record(
                Boolean.TRUE.equals(req.approved()) ? "APPROVE_REEVALUATION" : "REJECT_REEVALUATION",
                "RE_EVALUATION",
                String.valueOf(saved.getId()),
                beforeState,
                afterState
        );

        return toResponse(saved);
    }

    private ReEvalResponse toResponse(ReEvaluationRequest rr) {
        return new ReEvalResponse(
                rr.getId(),
                rr.getResult().getId(),
                rr.getStudent().getId(),
                rr.getStudent().getRollNumber(),
                rr.getStudent().getFullName(),
                rr.getResult().getCourse().getCode(),
                rr.getResult().getCourse().getTitle(),
                rr.getResult().getSemester(),
                rr.getOriginalMarks(),
                rr.getProposedMarks(),
                rr.getApprovedMarks(),
                rr.getReason(),
                rr.getStatus(),
                rr.getReviewerComment(),
                rr.getRequestedBy().getEmail(),
                rr.getReviewedBy() != null ? rr.getReviewedBy().getEmail() : null,
                rr.getCreatedAt(),
                rr.getReviewedAt()
        );
    }
}
