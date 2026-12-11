package com.acadledger.repository;

import com.acadledger.domain.entity.Course;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {

    @EntityGraph(attributePaths = {"department"})
    Optional<Course> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    @EntityGraph(attributePaths = {"department"})
    @Query("""
            SELECT c FROM Course c
            WHERE (:deptCode IS NULL OR UPPER(c.department.code) = UPPER(CAST(:deptCode AS string)))
              AND (:semester IS NULL OR c.semester = :semester)
            ORDER BY c.semester ASC, c.code ASC
            """)
    List<Course> findFiltered(
            @Param("deptCode") String deptCode,
            @Param("semester") Integer semester
    );
}
