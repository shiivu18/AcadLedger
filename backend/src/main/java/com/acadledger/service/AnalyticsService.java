package com.acadledger.service;

import com.acadledger.domain.entity.AcademicResult;
import com.acadledger.domain.entity.StudentProfile;
import com.acadledger.domain.enums.Grade;
import com.acadledger.domain.enums.ReEvalStatus;
import com.acadledger.domain.enums.ResultStatus;
import com.acadledger.dto.AnalyticsDtos.CoursePassRate;
import com.acadledger.dto.AnalyticsDtos.OverviewResponse;
import com.acadledger.engine.GradingPolicyEngine;
import com.acadledger.engine.GradingPolicyEngine.CreditResultItem;
import com.acadledger.engine.GradingPolicyEngine.GpaSummary;
import com.acadledger.engine.RankingEngine;
import com.acadledger.engine.RankingEngine.RankCandidate;
import com.acadledger.engine.RankingEngine.RankedStudent;
import com.acadledger.repository.AcademicResultRepository;
import com.acadledger.repository.CourseRepository;
import com.acadledger.repository.ReEvaluationRequestRepository;
import com.acadledger.repository.StudentProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private static final BigDecimal AT_RISK_GPA_THRESHOLD = BigDecimal.valueOf(6.00);

    private final StudentProfileRepository studentRepository;
    private final CourseRepository courseRepository;
    private final AcademicResultRepository resultRepository;
    private final ReEvaluationRequestRepository reEvalRepository;
    private final GradingPolicyEngine gradingPolicyEngine;
    private final RankingEngine rankingEngine;

    public AnalyticsService(
            StudentProfileRepository studentRepository,
            CourseRepository courseRepository,
            AcademicResultRepository resultRepository,
            ReEvaluationRequestRepository reEvalRepository,
            GradingPolicyEngine gradingPolicyEngine,
            RankingEngine rankingEngine
    ) {
        this.studentRepository = studentRepository;
        this.courseRepository = courseRepository;
        this.resultRepository = resultRepository;
        this.reEvalRepository = reEvalRepository;
        this.gradingPolicyEngine = gradingPolicyEngine;
        this.rankingEngine = rankingEngine;
    }

    @Transactional(readOnly = true)
    public List<RankedStudent> getLeaderboard(String departmentCode, Integer semester) {
        String normalizedDept = (departmentCode == null || departmentCode.isBlank())
                ? null : departmentCode.trim();

        List<StudentProfile> students = studentRepository.findActiveByDepartment(normalizedDept);
        List<AcademicResult> results = resultRepository.findAllForAnalytics(normalizedDept, semester);

        Map<Long, List<AcademicResult>> byStudent = results.stream()
                .collect(Collectors.groupingBy(r -> r.getStudent().getId()));

        List<RankCandidate> candidates = new ArrayList<>();
        for (StudentProfile s : students) {
            List<AcademicResult> studentResults = byStudent.getOrDefault(s.getId(), List.of());
            if (studentResults.isEmpty()) {
                continue;
            }
            GpaSummary gpa = gradingPolicyEngine.computeGpa(
                    studentResults.stream()
                            .map(r -> new CreditResultItem(r.getCourse().getCredits(), r.getGradePoints(), r.isPassed()))
                            .toList()
            );
            int totalMarks = studentResults.stream().mapToInt(AcademicResult::getMarksObtained).sum();
            int maxTotalMarks = studentResults.stream().mapToInt(AcademicResult::getMaxMarks).sum();

            candidates.add(new RankCandidate(
                    s.getId(),
                    s.getRollNumber(),
                    s.getFullName(),
                    s.getDepartment().getCode(),
                    s.getCurrentSemester(),
                    gpa.gpa(),
                    gpa.earnedCredits(),
                    totalMarks,
                    maxTotalMarks,
                    gpa.backlogCount()
            ));
        }

        return rankingEngine.rank(candidates);
    }

    @Transactional(readOnly = true)
    public OverviewResponse getOverview(String departmentCode, Integer semester) {
        String normalizedDept = (departmentCode == null || departmentCode.isBlank())
                ? null : departmentCode.trim();

        List<AcademicResult> results = resultRepository.findAllForAnalytics(normalizedDept, semester);
        List<RankedStudent> leaderboard = getLeaderboard(normalizedDept, semester);

        long totalStudents = studentRepository.count();
        long totalCourses = courseRepository.count();
        long publishedCount = resultRepository.countByStatus(ResultStatus.PUBLISHED);
        long pendingSubmissions = resultRepository.countByStatus(ResultStatus.DRAFT)
                + resultRepository.countByStatus(ResultStatus.SUBMITTED);
        long pendingReEvals = reEvalRepository.countByStatus(ReEvalStatus.PENDING);

        long totalPassed = results.stream().filter(AcademicResult::isPassed).count();
        BigDecimal overallPassRate = results.isEmpty()
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf((double) totalPassed / results.size() * 100.0)
                        .setScale(2, RoundingMode.HALF_UP);

        BigDecimal averageCgpa = leaderboard.isEmpty()
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : leaderboard.stream()
                        .map(RankedStudent::gpa)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(leaderboard.size()), 2, RoundingMode.HALF_UP);

        Map<String, Long> gradeDistribution = new LinkedHashMap<>();
        for (Grade g : Grade.values()) {
            gradeDistribution.put(g.getSymbol(), 0L);
        }
        for (AcademicResult r : results) {
            gradeDistribution.merge(r.getGradeLetter(), 1L, Long::sum);
        }

        Map<String, List<AcademicResult>> byCourse = results.stream()
                .collect(Collectors.groupingBy(r -> r.getCourse().getCode()));

        List<CoursePassRate> courseBreakdown = byCourse.entrySet().stream()
                .map(entry -> {
                    List<AcademicResult> list = entry.getValue();
                    String title = list.get(0).getCourse().getTitle();
                    long passed = list.stream().filter(AcademicResult::isPassed).count();
                    BigDecimal passPct = BigDecimal.valueOf((double) passed / list.size() * 100.0)
                            .setScale(1, RoundingMode.HALF_UP);
                    double avg = list.stream().mapToInt(AcademicResult::getMarksObtained).average().orElse(0.0);
                    return new CoursePassRate(
                            entry.getKey(),
                            title,
                            list.size(),
                            passed,
                            passPct,
                            BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP)
                    );
                })
                .sorted(Comparator.comparing(CoursePassRate::courseCode))
                .toList();

        List<RankedStudent> topPerformers = leaderboard.stream().limit(5).toList();
        List<RankedStudent> atRisk = leaderboard.stream()
                .filter(s -> s.backlogCount() > 0 || s.gpa().compareTo(AT_RISK_GPA_THRESHOLD) < 0)
                .toList();

        return new OverviewResponse(
                totalStudents,
                totalCourses,
                publishedCount,
                pendingSubmissions,
                pendingReEvals,
                overallPassRate,
                averageCgpa,
                gradeDistribution,
                courseBreakdown,
                topPerformers,
                atRisk
        );
    }
}
