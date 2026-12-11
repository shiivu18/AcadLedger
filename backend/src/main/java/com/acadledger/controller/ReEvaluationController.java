package com.acadledger.controller;

import com.acadledger.domain.enums.ReEvalStatus;
import com.acadledger.dto.PageResponse;
import com.acadledger.dto.ReEvalDtos.CreateReEvalRequest;
import com.acadledger.dto.ReEvalDtos.ReEvalResponse;
import com.acadledger.dto.ReEvalDtos.ReviewReEvalRequest;
import com.acadledger.security.UserPrincipal;
import com.acadledger.service.ReEvaluationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reevaluations")
@Tag(name = "Re-evaluations", description = "Post-publication grade challenge and audited amendment workflow")
public class ReEvaluationController {

    private final ReEvaluationService reEvaluationService;

    public ReEvaluationController(ReEvaluationService reEvaluationService) {
        this.reEvaluationService = reEvaluationService;
    }

    @GetMapping
    @Operation(summary = "List re-evaluation requests (students see their own; faculty/admin see all)")
    public PageResponse<ReEvalResponse> list(
            @RequestParam(required = false) ReEvalStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending());
        return reEvaluationService.list(status, principal, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit a re-evaluation request on a PUBLISHED result")
    public ReEvalResponse create(
            @Valid @RequestBody CreateReEvalRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return reEvaluationService.create(request, principal);
    }

    @PatchMapping("/{id}/review")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Approve or reject a re-evaluation request; approval updates marks and re-signs transcript (Admin only)")
    public ReEvalResponse review(
            @PathVariable Long id,
            @Valid @RequestBody ReviewReEvalRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return reEvaluationService.review(id, request, principal);
    }
}
