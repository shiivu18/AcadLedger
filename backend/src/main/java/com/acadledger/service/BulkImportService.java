package com.acadledger.service;

import com.acadledger.domain.entity.*;
import com.acadledger.domain.enums.ImportBatchStatus;
import com.acadledger.domain.enums.ResultStatus;
import com.acadledger.dto.ResultDtos.BulkImportResponse;
import com.acadledger.dto.ResultDtos.RowImportError;
import com.acadledger.engine.GradingPolicyEngine;
import com.acadledger.engine.GradingPolicyEngine.GradeEvaluation;
import com.acadledger.exception.BusinessRuleException;
import com.acadledger.repository.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class BulkImportService {

    private final StudentProfileRepository studentRepository;
    private final CourseRepository courseRepository;
    private final AcademicResultRepository resultRepository;
    private final ImportBatchRepository importBatchRepository;
    private final UserRepository userRepository;
    private final GradingPolicyEngine gradingPolicyEngine;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public BulkImportService(
            StudentProfileRepository studentRepository,
            CourseRepository courseRepository,
            AcademicResultRepository resultRepository,
            ImportBatchRepository importBatchRepository,
            UserRepository userRepository,
            GradingPolicyEngine gradingPolicyEngine,
            AuditService auditService,
            ObjectMapper objectMapper
    ) {
        this.studentRepository = studentRepository;
        this.courseRepository = courseRepository;
        this.resultRepository = resultRepository;
        this.importBatchRepository = importBatchRepository;
        this.userRepository = userRepository;
        this.gradingPolicyEngine = gradingPolicyEngine;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public BulkImportResponse importCsv(MultipartFile file, String idempotencyKey, Long actorUserId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("CSV file must not be empty");
        }

        String normalizedKey = (idempotencyKey == null || idempotencyKey.isBlank())
                ? null : idempotencyKey.trim();

        if (normalizedKey != null) {
            Optional<ImportBatch> existing = importBatchRepository.findByIdempotencyKey(normalizedKey);
            if (existing.isPresent()) {
                ImportBatch batch = existing.get();
                List<RowImportError> cachedErrors = deserializeErrors(batch.getSummaryJson());
                return new BulkImportResponse(
                        batch.getId(),
                        batch.getIdempotencyKey(),
                        true,
                        batch.getStatus(),
                        batch.getTotalRows(),
                        batch.getSuccessRows(),
                        batch.getFailedRows(),
                        cachedErrors
                );
            }
        }

        Map<String, StudentProfile> studentByRoll = new HashMap<>();
        for (StudentProfile s : studentRepository.findAll()) {
            studentByRoll.put(s.getRollNumber().toUpperCase(), s);
        }

        Map<String, Course> courseByCode = new HashMap<>();
        for (Course c : courseRepository.findAll()) {
            courseByCode.put(c.getCode().toUpperCase(), c);
        }

        User actor = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;
        List<RowImportError> errors = new ArrayList<>();
        List<AcademicResult> toSave = new ArrayList<>();
        int totalRows = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if (lineNumber == 1 && trimmed.toLowerCase().startsWith("roll")) {
                    continue; // Skip header row
                }
                totalRows++;

                String[] cols = trimmed.split(",", -1);
                if (cols.length < 5) {
                    errors.add(new RowImportError(lineNumber, "", "",
                            "Expected 5 CSV columns: rollNumber,courseCode,semester,academicYear,marksObtained"));
                    continue;
                }

                String roll = cols[0].trim().toUpperCase();
                String courseCode = cols[1].trim().toUpperCase();
                String semStr = cols[2].trim();
                String academicYear = cols[3].trim();
                String marksStr = cols[4].trim();

                StudentProfile student = studentByRoll.get(roll);
                if (student == null) {
                    errors.add(new RowImportError(lineNumber, roll, courseCode, "Unknown student rollNumber"));
                    continue;
                }

                Course course = courseByCode.get(courseCode);
                if (course == null) {
                    errors.add(new RowImportError(lineNumber, roll, courseCode, "Unknown courseCode"));
                    continue;
                }

                int semester;
                int marks;
                try {
                    semester = Integer.parseInt(semStr);
                    marks = Integer.parseInt(marksStr);
                } catch (NumberFormatException ex) {
                    errors.add(new RowImportError(lineNumber, roll, courseCode, "Semester and marks must be integers"));
                    continue;
                }

                if (semester < 1 || semester > 8) {
                    errors.add(new RowImportError(lineNumber, roll, courseCode, "Semester must be between 1 and 8"));
                    continue;
                }
                if (academicYear.isEmpty()) {
                    errors.add(new RowImportError(lineNumber, roll, courseCode, "academicYear is required"));
                    continue;
                }
                if (marks < 0 || marks > course.getMaxMarks()) {
                    errors.add(new RowImportError(lineNumber, roll, courseCode,
                            "Marks must be between 0 and " + course.getMaxMarks()));
                    continue;
                }

                AcademicResult entity = resultRepository
                        .findByStudentIdAndCourseIdAndSemester(student.getId(), course.getId(), semester)
                        .orElse(null);

                if (entity != null && entity.getStatus() == ResultStatus.PUBLISHED) {
                    errors.add(new RowImportError(lineNumber, roll, courseCode,
                            "Result already PUBLISHED; use re-evaluation workflow"));
                    continue;
                }

                if (entity == null) {
                    entity = new AcademicResult();
                    entity.setStudent(student);
                    entity.setCourse(course);
                    entity.setSemester(semester);
                }

                GradeEvaluation eval = gradingPolicyEngine.evaluate(marks, course.getMaxMarks(), course.getPassMarks());
                entity.setAcademicYear(academicYear);
                entity.setMarksObtained(marks);
                entity.setMaxMarks(course.getMaxMarks());
                entity.setGradeLetter(eval.grade().getSymbol());
                entity.setGradePoints(eval.gradePoints());
                entity.setPassed(eval.passed());
                entity.setStatus(ResultStatus.DRAFT);
                entity.setSubmittedBy(actor);
                toSave.add(entity);
            }
        } catch (IOException e) {
            throw new BusinessRuleException("Failed to read CSV stream: " + e.getMessage());
        }

        if (!toSave.isEmpty()) {
            resultRepository.saveAll(toSave);
        }

        int successRows = toSave.size();
        int failedRows = errors.size();
        ImportBatchStatus status;
        if (totalRows == 0 || (successRows == 0 && failedRows > 0)) {
            status = ImportBatchStatus.FAILED;
        } else if (failedRows > 0) {
            status = ImportBatchStatus.PARTIAL;
        } else {
            status = ImportBatchStatus.COMPLETED;
        }

        ImportBatch batch = new ImportBatch();
        batch.setIdempotencyKey(normalizedKey);
        batch.setFileName(file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload.csv");
        batch.setUploadedBy(actor);
        batch.setTotalRows(totalRows);
        batch.setSuccessRows(successRows);
        batch.setFailedRows(failedRows);
        batch.setStatus(status);
        batch.setSummaryJson(serializeErrors(errors));

        ImportBatch savedBatch = importBatchRepository.save(batch);
        auditService.record(
                "BULK_IMPORT_RESULTS",
                "IMPORT_BATCH",
                String.valueOf(savedBatch.getId()),
                null,
                "file=" + savedBatch.getFileName() + ",ok=" + successRows + ",failed=" + failedRows
        );

        return new BulkImportResponse(
                savedBatch.getId(),
                savedBatch.getIdempotencyKey(),
                false,
                status,
                totalRows,
                successRows,
                failedRows,
                errors
        );
    }

    private String serializeErrors(List<RowImportError> errors) {
        try {
            return objectMapper.writeValueAsString(errors);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<RowImportError> deserializeErrors(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
