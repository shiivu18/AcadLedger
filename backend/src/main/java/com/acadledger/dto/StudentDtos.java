package com.acadledger.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

public final class StudentDtos {
    private StudentDtos() {}

    public record CreateStudentRequest(
            @NotBlank @Size(max = 32) String rollNumber,
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank String departmentCode,
            @Min(2000) @Max(2100) int admissionYear,
            @Min(1) @Max(8) int currentSemester
    ) {}

    public record UpdateStudentRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank String departmentCode,
            @Min(1) @Max(8) int currentSemester,
            boolean active
    ) {}

    public record StudentSummaryResponse(
            Long id,
            String rollNumber,
            String fullName,
            String email,
            String departmentCode,
            String departmentName,
            int admissionYear,
            int currentSemester,
            boolean active,
            BigDecimal cgpa,
            BigDecimal earnedCredits,
            int backlogCount,
            Instant updatedAt
    ) {}
}
