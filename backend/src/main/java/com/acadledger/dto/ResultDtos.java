package com.acadledger.dto;

import com.acadledger.domain.enums.ImportBatchStatus;
import com.acadledger.domain.enums.ResultStatus;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ResultDtos {
    private ResultDtos() {}

    public record UpsertResultRequest(
            @NotNull Long studentId,
            @NotNull Long courseId,
            @Min(1) @Max(8) int semester,
            @NotBlank @Size(max = 16) String academicYear,
            @Min(0) int marksObtained,
            Long expectedVersion
    ) {}

    public record UpdateMarksRequest(
            @Min(0) int marksObtained,
            @NotNull Long expectedVersion
    ) {}

    public record SubmitResultsRequest(
            @Min(1) @Max(8) int semester,
            String departmentCode
    ) {}

    public record PublishSemesterRequest(
            @Min(1) @Max(8) int semester,
            String departmentCode,
            @NotBlank @Size(max = 16) String academicYear
    ) {}

    public record ResultResponse(
            Long id,
            Long studentId,
            String rollNumber,
            String studentName,
            String departmentCode,
            Long courseId,
            String courseCode,
            String courseTitle,
            BigDecimal credits,
            int semester,
            String academicYear,
            int marksObtained,
            int maxMarks,
            String gradeLetter,
            int gradePoints,
            boolean passed,
            ResultStatus status,
            long version,
            Instant publishedAt,
            Instant updatedAt
    ) {}

    public record RowImportError(
            int rowNumber,
            String rollNumber,
            String courseCode,
            String reason
    ) {}

    public record BulkImportResponse(
            Long batchId,
            String idempotencyKey,
            boolean deduplicated,
            ImportBatchStatus status,
            int totalRows,
            int successRows,
            int failedRows,
            List<RowImportError> errors
    ) {}

    public record WorkflowTransitionResponse(
            int affectedCount,
            int transcriptsIssued,
            String message
    ) {}
}
