package com.acadledger.controller;

import com.acadledger.domain.enums.ResultStatus;
import com.acadledger.domain.enums.Role;
import com.acadledger.dto.PageResponse;
import com.acadledger.dto.ResultDtos.*;
import com.acadledger.repository.StudentProfileRepository;
import com.acadledger.security.UserPrincipal;
import com.acadledger.service.BulkImportService;
import com.acadledger.service.ResultService;
import com.acadledger.service.TranscriptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/results")
@Tag(name = "Results", description = "Marks entry, optimistic locking updates, CSV bulk import, and publication lifecycle")
public class ResultController {

    private final ResultService resultService;
    private final TranscriptService transcriptService;
    private final BulkImportService bulkImportService;
    private final StudentProfileRepository studentRepository;

    public ResultController(
            ResultService resultService,
            TranscriptService transcriptService,
            BulkImportService bulkImportService,
            StudentProfileRepository studentRepository
    ) {
        this.resultService = resultService;
        this.transcriptService = transcriptService;
        this.bulkImportService = bulkImportService;
        this.studentRepository = studentRepository;
    }

    @GetMapping
    @Operation(summary = "Query academic results with filtering and pagination")
    public PageResponse<ResultResponse> search(
            @RequestParam(required = false) Integer semester,
            @RequestParam(required = false) ResultStatus status,
            @RequestParam(required = false) String courseCode,
            @RequestParam(required = false) String departmentCode,
            @RequestParam(required = false) Long studentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Long effectiveStudentId = studentId;
        ResultStatus effectiveStatus = status;
        if (principal.getRole() == Role.STUDENT) {
            effectiveStudentId = studentRepository.findByUserId(principal.getId())
                    .map(s -> s.getId())
                    .orElse(-1L);
            effectiveStatus = ResultStatus.PUBLISHED;
        }
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("semester").ascending().and(Sort.by("id").descending()));
        return resultService.search(semester, effectiveStatus, courseCode, departmentCode, effectiveStudentId, pageable);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    @Operation(summary = "Create or update a DRAFT result for a student and course")
    public ResultResponse upsert(
            @Valid @RequestBody UpsertResultRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return resultService.upsertResult(request, principal.getId());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    @Operation(summary = "Update marks for an unpublished result with optimistic version check")
    public ResultResponse updateMarks(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMarksRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return resultService.updateMarks(id, request, principal.getId());
    }

    @PostMapping("/submit")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    @Operation(summary = "Transition DRAFT semester results to SUBMITTED for Exam Controller verification")
    public WorkflowTransitionResponse submitSemester(
            @Valid @RequestBody SubmitResultsRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return resultService.submitSemesterResults(request, principal.getId());
    }

    @PostMapping("/publish")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Publish semester results, freeze records, and issue HMAC-SHA256 signed transcripts (Admin only)")
    public WorkflowTransitionResponse publishSemester(
            @Valid @RequestBody PublishSemesterRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return transcriptService.publishSemesterAndSign(request, principal.getId());
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    @Operation(summary = "Bulk import marks from CSV with row-level diagnostics and Idempotency-Key deduplication")
    public BulkImportResponse importCsv(
            @RequestPart("file") MultipartFile file,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return bulkImportService.importCsv(file, idempotencyKey, principal.getId());
    }
}
