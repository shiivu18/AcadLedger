package com.acadledger.dto;

import com.acadledger.domain.enums.ReEvalStatus;
import jakarta.validation.constraints.*;
import java.time.Instant;

public final class ReEvalDtos {
    private ReEvalDtos() {}

    public record CreateReEvalRequest(
            @NotNull Long resultId,
            @NotBlank @Size(min = 10, max = 1000) String reason,
            @Min(0) Integer proposedMarks
    ) {}

    public record ReviewReEvalRequest(
            @NotNull Boolean approved,
            @Min(0) Integer revisedMarks,
            @NotBlank @Size(max = 1000) String reviewerComment
    ) {}

    public record ReEvalResponse(
            Long id,
            Long resultId,
            Long studentId,
            String rollNumber,
            String studentName,
            String courseCode,
            String courseTitle,
            int semester,
            int originalMarks,
            Integer proposedMarks,
            Integer approvedMarks,
            String reason,
            ReEvalStatus status,
            String reviewerComment,
            String requestedByEmail,
            String reviewedByEmail,
            Instant createdAt,
            Instant reviewedAt
    ) {}
}
