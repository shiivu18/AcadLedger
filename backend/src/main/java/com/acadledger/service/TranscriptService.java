package com.acadledger.service;

import com.acadledger.domain.entity.AcademicResult;
import com.acadledger.domain.entity.StudentProfile;
import com.acadledger.domain.entity.TranscriptSnapshot;
import com.acadledger.domain.entity.User;
import com.acadledger.domain.enums.ResultStatus;
import com.acadledger.dto.ResultDtos.PublishSemesterRequest;
import com.acadledger.dto.ResultDtos.WorkflowTransitionResponse;
import com.acadledger.dto.TranscriptDtos.CourseGradeLine;
import com.acadledger.dto.TranscriptDtos.PublicVerificationResponse;
import com.acadledger.dto.TranscriptDtos.SemesterBreakdown;
import com.acadledger.dto.TranscriptDtos.StudentTranscriptResponse;
import com.acadledger.engine.GradingPolicyEngine;
import com.acadledger.engine.GradingPolicyEngine.CreditResultItem;
import com.acadledger.engine.GradingPolicyEngine.GpaSummary;
import com.acadledger.engine.TranscriptIntegrityEngine;
import com.acadledger.engine.TranscriptIntegrityEngine.CanonicalTranscriptPayload;
import com.acadledger.engine.TranscriptIntegrityEngine.TranscriptCourseLine;
import com.acadledger.exception.BusinessRuleException;
import com.acadledger.exception.ResourceNotFoundException;
import com.acadledger.repository.AcademicResultRepository;
import com.acadledger.repository.StudentProfileRepository;
import com.acadledger.repository.TranscriptSnapshotRepository;
import com.acadledger.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TranscriptService {

    private final AcademicResultRepository resultRepository;
    private final StudentProfileRepository studentRepository;
    private final TranscriptSnapshotRepository snapshotRepository;
    private final UserRepository userRepository;
    private final GradingPolicyEngine gradingPolicyEngine;
    private final TranscriptIntegrityEngine integrityEngine;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public TranscriptService(
            AcademicResultRepository resultRepository,
            StudentProfileRepository studentRepository,
            TranscriptSnapshotRepository snapshotRepository,
            UserRepository userRepository,
            GradingPolicyEngine gradingPolicyEngine,
            TranscriptIntegrityEngine integrityEngine,
            AuditService auditService,
            ObjectMapper objectMapper
    ) {
        this.resultRepository = resultRepository;
        this.studentRepository = studentRepository;
        this.snapshotRepository = snapshotRepository;
        this.userRepository = userRepository;
        this.gradingPolicyEngine = gradingPolicyEngine;
        this.integrityEngine = integrityEngine;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public WorkflowTransitionResponse publishSemesterAndSign(PublishSemesterRequest req, Long actorUserId) {
        String normalizedDept = (req.departmentCode() == null || req.departmentCode().isBlank())
                ? null : req.departmentCode().trim();

        List<AcademicResult> candidates = resultRepository.findBySemesterAndDepartmentAndStatuses(
                req.semester(),
                normalizedDept,
                List.of(ResultStatus.DRAFT, ResultStatus.SUBMITTED)
        );
        if (candidates.isEmpty()) {
            throw new BusinessRuleException("No unpublished results found for semester " + req.semester());
        }

        User publisher = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;
        Instant now = Instant.now();
        for (AcademicResult r : candidates) {
            r.setStatus(ResultStatus.PUBLISHED);
            r.setPublishedBy(publisher);
            r.setPublishedAt(now);
        }
        resultRepository.saveAll(candidates);

        Set<Long> affectedStudentIds = candidates.stream()
                .map(r -> r.getStudent().getId())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        int transcriptsIssued = 0;
        for (Long studentId : affectedStudentIds) {
            issueOrUpdateSnapshot(studentId, req.semester(), req.academicYear().trim(), publisher);
            transcriptsIssued++;
        }

        auditService.record(
                "PUBLISH_SEMESTER",
                "SEMESTER",
                "S" + req.semester() + (normalizedDept != null ? "-" + normalizedDept : ""),
                "UNPUBLISHED(" + candidates.size() + ")",
                "PUBLISHED(" + candidates.size() + "),TRANSCRIPTS(" + transcriptsIssued + ")"
        );

        return new WorkflowTransitionResponse(
                candidates.size(),
                transcriptsIssued,
                "Published " + candidates.size() + " result(s) and signed " + transcriptsIssued + " transcript(s)."
        );
    }

    @Transactional
    public TranscriptSnapshot issueOrUpdateSnapshot(Long studentId, int semester, String academicYear, User issuer) {
        StudentProfile student = studentRepository.findWithDepartmentById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        List<AcademicResult> allPublished = resultRepository.findByStudentIdOrderBySemesterAscCourseCodeAsc(studentId)
                .stream()
                .filter(r -> r.getStatus() == ResultStatus.PUBLISHED)
                .toList();

        List<AcademicResult> semResults = allPublished.stream()
                .filter(r -> r.getSemester() == semester)
                .toList();

        if (semResults.isEmpty()) {
            throw new BusinessRuleException("No published results for student " + student.getRollNumber() + " in semester " + semester);
        }

        GpaSummary sgpaSummary = computeSummary(semResults);
        GpaSummary cgpaSummary = computeSummary(allPublished);

        List<TranscriptCourseLine> courseLines = semResults.stream()
                .map(r -> new TranscriptCourseLine(
                        r.getCourse().getCode(),
                        r.getCourse().getTitle(),
                        r.getCourse().getCredits(),
                        r.getMarksObtained(),
                        r.getMaxMarks(),
                        r.getGradeLetter(),
                        r.getGradePoints(),
                        r.isPassed()
                ))
                .toList();

        CanonicalTranscriptPayload payload = new CanonicalTranscriptPayload(
                student.getRollNumber(),
                student.getFullName(),
                student.getDepartment().getCode(),
                semester,
                academicYear,
                sgpaSummary.gpa(),
                cgpaSummary.gpa(),
                cgpaSummary.earnedCredits(),
                courseLines
        );

        String canonicalJson = integrityEngine.serializeCanonicalPayload(payload);
        String signatureHash = integrityEngine.signPayload(canonicalJson);
        String verificationCode = integrityEngine.buildVerificationCode(student.getRollNumber(), semester, signatureHash);

        TranscriptSnapshot snapshot = snapshotRepository.findByStudentIdAndSemester(studentId, semester)
                .orElseGet(TranscriptSnapshot::new);
        snapshot.setStudent(student);
        snapshot.setSemester(semester);
        snapshot.setAcademicYear(academicYear);
        snapshot.setVerificationCode(verificationCode);
        snapshot.setSgpa(sgpaSummary.gpa());
        snapshot.setCgpa(cgpaSummary.gpa());
        snapshot.setTotalCreditsEarned(cgpaSummary.earnedCredits());
        snapshot.setPayloadJson(canonicalJson);
        snapshot.setSignatureHash(signatureHash);
        snapshot.setIssuedBy(issuer);
        snapshot.setIssuedAt(Instant.now());

        return snapshotRepository.save(snapshot);
    }

    @Transactional(readOnly = true)
    public StudentTranscriptResponse getStudentTranscript(Long studentId, boolean onlyPublished) {
        StudentProfile student = studentRepository.findWithDepartmentById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        List<AcademicResult> allResults = resultRepository.findByStudentIdOrderBySemesterAscCourseCodeAsc(studentId)
                .stream()
                .filter(r -> !onlyPublished || r.getStatus() == ResultStatus.PUBLISHED)
                .toList();

        Map<Integer, TranscriptSnapshot> snapshotsBySem = snapshotRepository
                .findByStudentIdOrderBySemesterAsc(studentId)
                .stream()
                .collect(Collectors.toMap(TranscriptSnapshot::getSemester, s -> s, (a, b) -> b));

        Map<Integer, List<AcademicResult>> bySemester = allResults.stream()
                .collect(Collectors.groupingBy(AcademicResult::getSemester, TreeMap::new, Collectors.toList()));

        List<SemesterBreakdown> semesters = new ArrayList<>();
        for (Map.Entry<Integer, List<AcademicResult>> entry : bySemester.entrySet()) {
            int sem = entry.getKey();
            List<AcademicResult> semList = entry.getValue();
            GpaSummary sgpa = computeSummary(semList);
            TranscriptSnapshot snap = snapshotsBySem.get(sem);
            boolean allPublished = semList.stream().allMatch(r -> r.getStatus() == ResultStatus.PUBLISHED);

            List<CourseGradeLine> lines = semList.stream()
                    .map(r -> new CourseGradeLine(
                            r.getId(),
                            r.getCourse().getCode(),
                            r.getCourse().getTitle(),
                            r.getCourse().getCredits(),
                            r.getMarksObtained(),
                            r.getMaxMarks(),
                            r.getGradeLetter(),
                            r.getGradePoints(),
                            r.isPassed(),
                            r.getStatus().name()
                    ))
                    .toList();

            semesters.add(new SemesterBreakdown(
                    sem,
                    semList.get(0).getAcademicYear(),
                    sgpa.gpa(),
                    sgpa.attemptedCredits(),
                    sgpa.earnedCredits(),
                    sgpa.backlogCount(),
                    allPublished && snap != null,
                    snap != null ? snap.getVerificationCode() : null,
                    snap != null ? snap.getSignatureHash() : null,
                    snap != null ? snap.getIssuedAt() : null,
                    lines
            ));
        }

        GpaSummary overall = computeSummary(allResults);
        return new StudentTranscriptResponse(
                student.getId(),
                student.getRollNumber(),
                student.getFullName(),
                student.getEmail(),
                student.getDepartment().getCode(),
                student.getDepartment().getName(),
                student.getAdmissionYear(),
                student.getCurrentSemester(),
                overall.gpa(),
                overall.earnedCredits(),
                overall.backlogCount(),
                semesters
        );
    }

    @Transactional(readOnly = true)
    public PublicVerificationResponse verifyByCode(String verificationCode) {
        TranscriptSnapshot snap = snapshotRepository.findByVerificationCodeIgnoreCase(verificationCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No transcript record matches verification code: " + verificationCode));

        boolean authentic = integrityEngine.verifySignature(snap.getPayloadJson(), snap.getSignatureHash());

        List<CourseGradeLine> courses = List.of();
        try {
            CanonicalTranscriptPayload payload = objectMapper.readValue(
                    snap.getPayloadJson(), CanonicalTranscriptPayload.class);
            courses = payload.courses().stream()
                    .map(c -> new CourseGradeLine(
                            null,
                            c.courseCode(),
                            c.courseTitle(),
                            c.credits(),
                            c.marksObtained(),
                            c.maxMarks(),
                            c.gradeLetter(),
                            c.gradePoints(),
                            c.passed(),
                            "PUBLISHED"
                    ))
                    .toList();
        } catch (Exception ignored) {
            authentic = false;
        }

        return new PublicVerificationResponse(
                authentic,
                authentic ? "VERIFIED_AUTHENTIC" : "INTEGRITY_MISMATCH",
                snap.getVerificationCode(),
                snap.getStudent().getRollNumber(),
                snap.getStudent().getFullName(),
                snap.getStudent().getDepartment().getCode(),
                snap.getSemester(),
                snap.getAcademicYear(),
                snap.getSgpa(),
                snap.getCgpa(),
                snap.getTotalCreditsEarned(),
                snap.getSignatureHash(),
                snap.getIssuedAt(),
                courses
        );
    }

    private GpaSummary computeSummary(List<AcademicResult> results) {
        List<CreditResultItem> items = results.stream()
                .map(r -> new CreditResultItem(r.getCourse().getCredits(), r.getGradePoints(), r.isPassed()))
                .toList();
        return gradingPolicyEngine.computeGpa(items);
    }
}
