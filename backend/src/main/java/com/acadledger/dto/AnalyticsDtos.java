package com.acadledger.dto;

import com.acadledger.engine.RankingEngine.RankedStudent;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class AnalyticsDtos {
    private AnalyticsDtos() {}

    public record CoursePassRate(
            String courseCode,
            String courseTitle,
            long totalAppeared,
            long passedCount,
            BigDecimal passRatePercent,
            BigDecimal averageMarks
    ) {}

    public record OverviewResponse(
            long totalStudents,
            long totalCourses,
            long publishedResults,
            long pendingSubmissions,
            long pendingReEvaluations,
            BigDecimal overallPassRate,
            BigDecimal averageCgpa,
            Map<String, Long> gradeDistribution,
            List<CoursePassRate> courseBreakdown,
            List<RankedStudent> topPerformers,
            List<RankedStudent> atRiskStudents
    ) {}
}
