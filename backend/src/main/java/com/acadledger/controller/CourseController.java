package com.acadledger.controller;

import com.acadledger.dto.CourseDtos.CourseResponse;
import com.acadledger.dto.CourseDtos.CreateCourseRequest;
import com.acadledger.dto.CourseDtos.DepartmentResponse;
import com.acadledger.service.CourseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Catalog", description = "Departments and academic course catalog")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/departments")
    @Operation(summary = "List all academic departments")
    public List<DepartmentResponse> listDepartments() {
        return courseService.listDepartments();
    }

    @GetMapping("/courses")
    @Operation(summary = "List courses filtered by department and/or semester")
    public List<CourseResponse> listCourses(
            @RequestParam(required = false) String departmentCode,
            @RequestParam(required = false) Integer semester
    ) {
        return courseService.listCourses(departmentCode, semester);
    }

    @PostMapping("/courses")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a new course (Admin only)")
    public CourseResponse createCourse(@Valid @RequestBody CreateCourseRequest request) {
        return courseService.createCourse(request);
    }
}
