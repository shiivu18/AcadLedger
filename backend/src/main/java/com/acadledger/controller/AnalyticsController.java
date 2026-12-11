package com.acadledger.controller;

import com.acadledger.dto.AnalyticsDtos.OverviewResponse;
import com.acadledger.engine.RankingEngine.RankedStudent;
import com.acadledger.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics", description = "Institutional KPIs, course pass rates, and dense-rank leaderboards")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    @Operation(summary = "Compute KPIs, grade distribution, course pass rates, toppers, and at-risk students")
    public OverviewResponse overview(
            @RequestParam(required = false) String departmentCode,
            @RequestParam(required = false) Integer semester
    ) {
        return analyticsService.getOverview(departmentCode, semester);
    }

    @GetMapping("/leaderboard")
    @Operation(summary = "Return deterministic competition-ranked student leaderboard with percentiles")
    public List<RankedStudent> leaderboard(
            @RequestParam(required = false) String departmentCode,
            @RequestParam(required = false) Integer semester
    ) {
        return analyticsService.getLeaderboard(departmentCode, semester);
    }
}
