package com.acadledger.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public final class CourseDtos {
    private CourseDtos() {}

    public record CreateCourseRequest(
            @NotBlank @Size(max = 24) String code,
            @NotBlank @Size(max = 160) String title,
            @NotBlank String departmentCode,
            @Min(1) @Max(8) int semester,
            @NotNull @DecimalMin("0.5") @DecimalMax("10.0") BigDecimal credits,
            @Min(10) @Max(1000) int maxMarks,
            @Min(0) @Max(1000) int passMarks
    ) {}

    public record CourseResponse(
            Long id,
            String code,
            String title,
            String departmentCode,
            int semester,
            BigDecimal credits,
            int maxMarks,
            int passMarks
    ) {}

    public record DepartmentResponse(
            Long id,
            String code,
            String name
    ) {}
}
