package com.acadledger.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class TranscriptDtos {
    private TranscriptDtos() {}

    public record CourseGradeLine(
            Long resultId,
            String courseCode,
            String courseTitle,
            BigDecimal credits,
            int marksObtained,
            int maxMarks,
            String gradeLetter,
            int gradePoints,
            boolean passed,
            String status
    ) {}

    public record SemesterBreakdown(
            int semester,
            String academicYear,
            BigDecimal sgpa,
            BigDecimal attemptedCredits,
            BigDecimal earnedCredits,
            int backlogCount,
            boolean published,
            String verificationCode,
            String signatureHash,
            Instant issuedAt,
            List<CourseGradeLine> courses
    ) {}

    public record StudentTranscriptResponse(
            Long studentId,
            String rollNumber,
            String fullName,
            String email,
            String departmentCode,
            String departmentName,
            int admissionYear,
            int currentSemester,
            BigDecimal cgpa,
            BigDecimal totalEarnedCredits,
            int totalBacklogs,
            List<SemesterBreakdown> semesters
    ) {}

    public record PublicVerificationResponse(
            boolean authentic,
            String verificationStatus,
            String verificationCode,
            String rollNumber,
            String studentName,
            String departmentCode,
            int semester,
            String academicYear,
            BigDecimal sgpa,
            BigDecimal cgpa,
            BigDecimal totalCreditsEarned,
            String signatureHash,
            Instant issuedAt,
            List<CourseGradeLine> courses
    ) {}
}
