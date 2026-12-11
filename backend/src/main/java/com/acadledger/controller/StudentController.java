package com.acadledger.controller;

import com.acadledger.domain.enums.Role;
import com.acadledger.dto.PageResponse;
import com.acadledger.dto.StudentDtos.CreateStudentRequest;
import com.acadledger.dto.StudentDtos.StudentSummaryResponse;
import com.acadledger.dto.StudentDtos.UpdateStudentRequest;
import com.acadledger.dto.TranscriptDtos.StudentTranscriptResponse;
import com.acadledger.repository.StudentProfileRepository;
import com.acadledger.security.UserPrincipal;
import com.acadledger.service.StudentService;
import com.acadledger.service.TranscriptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/students")
@Tag(name = "Students", description = "Student registry and official transcript retrieval")
public class StudentController {

    private final StudentService studentService;
    private final TranscriptService transcriptService;
    private final StudentProfileRepository studentRepository;

    public StudentController(
            StudentService studentService,
            TranscriptService transcriptService,
            StudentProfileRepository studentRepository
    ) {
        this.studentService = studentService;
        this.transcriptService = transcriptService;
        this.studentRepository = studentRepository;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    @Operation(summary = "Search and paginate students with GPA summaries")
    public PageResponse<StudentSummaryResponse> list(
            @RequestParam(required = false) String departmentCode,
            @RequestParam(required = false) Integer semester,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("rollNumber").ascending());
        return studentService.search(departmentCode, semester, query, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a student profile by ID (students may only read their own)")
    public StudentSummaryResponse getById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        enforceStudentOwnershipIfStudentRole(id, principal);
        return studentService.getById(id);
    }

    @GetMapping("/{id}/transcript")
    @Operation(summary = "Get full semester-wise transcript with cryptographic verification codes")
    public StudentTranscriptResponse getTranscript(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        enforceStudentOwnershipIfStudentRole(id, principal);
        boolean onlyPublished = principal.getRole() == Role.STUDENT;
        return transcriptService.getStudentTranscript(id, onlyPublished);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a new student record (Admin only)")
    public StudentSummaryResponse create(@Valid @RequestBody CreateStudentRequest request) {
        return studentService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a student record (Admin only)")
    public StudentSummaryResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStudentRequest request
    ) {
        return studentService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete a student record (Admin only)")
    public void delete(@PathVariable Long id) {
        studentService.delete(id);
    }

    private void enforceStudentOwnershipIfStudentRole(Long targetStudentId, UserPrincipal principal) {
        if (principal.getRole() == Role.STUDENT) {
            Long ownId = studentRepository.findByUserId(principal.getId())
                    .map(s -> s.getId())
                    .orElse(-1L);
            if (!targetStudentId.equals(ownId)) {
                throw new AccessDeniedException("Students can only view their own profile and transcript");
            }
        }
    }
}
