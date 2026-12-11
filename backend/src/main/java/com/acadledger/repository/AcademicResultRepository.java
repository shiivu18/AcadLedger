package com.acadledger.repository;

import com.acadledger.domain.entity.AcademicResult;
import com.acadledger.domain.enums.ResultStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AcademicResultRepository extends JpaRepository<AcademicResult, Long> {

    @EntityGraph(attributePaths = {"student", "student.department", "course"})
    Optional<AcademicResult> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"student", "course"})
    Optional<AcademicResult> findByStudentIdAndCourseIdAndSemester(Long studentId, Long courseId, int semester);

    @EntityGraph(attributePaths = {"student", "student.department", "course"})
    List<AcademicResult> findByStudentIdOrderBySemesterAscCourseCodeAsc(Long studentId);

    @EntityGraph(attributePaths = {"student", "student.department", "course"})
    List<AcademicResult> findByStudentIdAndSemesterOrderByCourseCodeAsc(Long studentId, int semester);

    @EntityGraph(attributePaths = {"student", "student.department", "course"})
    @Query("""
            SELECT r FROM AcademicResult r
            WHERE (:semester IS NULL OR r.semester = :semester)
              AND (:status IS NULL OR r.status = :status)
              AND (:courseCode IS NULL OR UPPER(r.course.code) = UPPER(CAST(:courseCode AS string)))
              AND (:deptCode IS NULL OR UPPER(r.student.department.code) = UPPER(CAST(:deptCode AS string)))
              AND (:studentId IS NULL OR r.student.id = :studentId)
            """)
    Page<AcademicResult> search(
            @Param("semester") Integer semester,
            @Param("status") ResultStatus status,
            @Param("courseCode") String courseCode,
            @Param("deptCode") String deptCode,
            @Param("studentId") Long studentId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"student", "student.department", "course"})
    @Query("""
            SELECT r FROM AcademicResult r
            WHERE r.semester = :semester
              AND (:deptCode IS NULL OR UPPER(r.student.department.code) = UPPER(CAST(:deptCode AS string)))
              AND r.status IN :statuses
            """)
    List<AcademicResult> findBySemesterAndDepartmentAndStatuses(
            @Param("semester") int semester,
            @Param("deptCode") String deptCode,
            @Param("statuses") List<ResultStatus> statuses
    );

    @EntityGraph(attributePaths = {"student", "student.department", "course"})
    @Query("""
            SELECT r FROM AcademicResult r
            WHERE (:deptCode IS NULL OR UPPER(r.student.department.code) = UPPER(CAST(:deptCode AS string)))
              AND (:semester IS NULL OR r.semester = :semester)
            """)
    List<AcademicResult> findAllForAnalytics(
            @Param("deptCode") String deptCode,
            @Param("semester") Integer semester
    );

    long countByStatus(ResultStatus status);
}
