package com.acadledger.engine;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * O(N log N) deterministic leaderboard and percentile computation engine.
 * Applies standard competition ranking (1, 1, 3) with multi-key tie-breaking.
 */
@Component
public class RankingEngine {

    public record RankCandidate(
            Long studentId,
            String rollNumber,
            String fullName,
            String departmentCode,
            int currentSemester,
            BigDecimal gpa,
            BigDecimal earnedCredits,
            int totalMarks,
            int maxTotalMarks,
            int backlogCount
    ) {}

    public record RankedStudent(
            int rank,
            boolean tied,
            BigDecimal percentile,
            Long studentId,
            String rollNumber,
            String fullName,
            String departmentCode,
            int currentSemester,
            BigDecimal gpa,
            BigDecimal earnedCredits,
            int totalMarks,
            int maxTotalMarks,
            int backlogCount
    ) {}

    private static final Comparator<RankCandidate> SAFE_COMPARATOR = (a, b) -> {
        int gpaCmp = b.gpa().compareTo(a.gpa());
        if (gpaCmp != 0) return gpaCmp;

        int backlogCmp = Integer.compare(a.backlogCount(), b.backlogCount());
        if (backlogCmp != 0) return backlogCmp;

        int creditCmp = b.earnedCredits().compareTo(a.earnedCredits());
        if (creditCmp != 0) return creditCmp;

        int marksCmp = Integer.compare(b.totalMarks(), a.totalMarks());
        if (marksCmp != 0) return marksCmp;

        return a.rollNumber().compareToIgnoreCase(b.rollNumber());
    };

    public List<RankedStudent> rank(List<RankCandidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }

        List<RankCandidate> sorted = new ArrayList<>(candidates);
        sorted.sort(SAFE_COMPARATOR);

        int n = sorted.size();
        int[] ranks = new int[n];
        boolean[] tiedFlags = new boolean[n];

        ranks[0] = 1;
        for (int i = 1; i < n; i++) {
            RankCandidate prev = sorted.get(i - 1);
            RankCandidate curr = sorted.get(i);
            if (isPerformanceTied(prev, curr)) {
                ranks[i] = ranks[i - 1];
                tiedFlags[i - 1] = true;
                tiedFlags[i] = true;
            } else {
                ranks[i] = i + 1;
            }
        }

        List<RankedStudent> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            RankCandidate c = sorted.get(i);
            int rank = ranks[i];
            BigDecimal percentile = n == 1
                    ? BigDecimal.valueOf(100.00).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.valueOf((double) (n - rank) / (n - 1) * 100.0)
                            .setScale(2, RoundingMode.HALF_UP);

            result.add(new RankedStudent(
                    rank,
                    tiedFlags[i],
                    percentile,
                    c.studentId(),
                    c.rollNumber(),
                    c.fullName(),
                    c.departmentCode(),
                    c.currentSemester(),
                    c.gpa(),
                    c.earnedCredits(),
                    c.totalMarks(),
                    c.maxTotalMarks(),
                    c.backlogCount()
            ));
        }
        return result;
    }

    private boolean isPerformanceTied(RankCandidate a, RankCandidate b) {
        return a.gpa().compareTo(b.gpa()) == 0
                && a.backlogCount() == b.backlogCount()
                && a.earnedCredits().compareTo(b.earnedCredits()) == 0
                && a.totalMarks() == b.totalMarks();
    }
}
