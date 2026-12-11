package com.acadledger.engine;

import com.acadledger.domain.enums.Grade;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Deterministic 10-point credit-weighted grading and GPA computation engine.
 * Pure domain logic with zero persistence dependencies.
 */
@Component
public class GradingPolicyEngine {

    public record GradeEvaluation(
            Grade grade,
            int gradePoints,
            BigDecimal percentage,
            boolean passed
    ) {}

    public record CreditResultItem(
            BigDecimal credits,
            int gradePoints,
            boolean passed
    ) {}

    public record GpaSummary(
            BigDecimal gpa,
            BigDecimal attemptedCredits,
            BigDecimal earnedCredits,
            int backlogCount
    ) {}

    public GradeEvaluation evaluate(int marksObtained, int maxMarks, int passMarks) {
        if (maxMarks <= 0) {
            throw new IllegalArgumentException("maxMarks must be positive");
        }
        if (marksObtained < 0 || marksObtained > maxMarks) {
            throw new IllegalArgumentException(
                    "marksObtained (" + marksObtained + ") must be between 0 and " + maxMarks);
        }
        if (passMarks < 0 || passMarks > maxMarks) {
            throw new IllegalArgumentException("passMarks must be between 0 and " + maxMarks);
        }

        BigDecimal percentage = BigDecimal.valueOf(marksObtained)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(maxMarks), 2, RoundingMode.HALF_UP);

        if (marksObtained < passMarks) {
            return new GradeEvaluation(Grade.F, Grade.F.getPoints(), percentage, false);
        }

        double pct = percentage.doubleValue();
        Grade grade;
        if (pct >= 90.0) {
            grade = Grade.O;
        } else if (pct >= 80.0) {
            grade = Grade.A_PLUS;
        } else if (pct >= 70.0) {
            grade = Grade.A;
        } else if (pct >= 60.0) {
            grade = Grade.B_PLUS;
        } else if (pct >= 55.0) {
            grade = Grade.B;
        } else if (pct >= 50.0) {
            grade = Grade.C;
        } else {
            grade = Grade.P;
        }

        return new GradeEvaluation(grade, grade.getPoints(), percentage, true);
    }

    /**
     * Computes credit-weighted GPA = sum(credits * gradePoints) / sum(credits).
     * Uses BigDecimal HALF_UP rounding to 2 decimal places.
     */
    public GpaSummary computeGpa(List<CreditResultItem> items) {
        if (items == null || items.isEmpty()) {
            return new GpaSummary(
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP),
                    0
            );
        }

        BigDecimal totalWeightedPoints = BigDecimal.ZERO;
        BigDecimal attemptedCredits = BigDecimal.ZERO;
        BigDecimal earnedCredits = BigDecimal.ZERO;
        int backlogCount = 0;

        for (CreditResultItem item : items) {
            BigDecimal credits = item.credits();
            attemptedCredits = attemptedCredits.add(credits);
            totalWeightedPoints = totalWeightedPoints.add(
                    credits.multiply(BigDecimal.valueOf(item.gradePoints()))
            );
            if (item.passed()) {
                earnedCredits = earnedCredits.add(credits);
            } else {
                backlogCount++;
            }
        }

        BigDecimal gpa = attemptedCredits.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : totalWeightedPoints.divide(attemptedCredits, 2, RoundingMode.HALF_UP);

        return new GpaSummary(
                gpa,
                attemptedCredits.setScale(1, RoundingMode.HALF_UP),
                earnedCredits.setScale(1, RoundingMode.HALF_UP),
                backlogCount
        );
    }
}
