package com.acadledger.repository;

import com.acadledger.domain.entity.StudentProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {

    @EntityGraph(attributePaths = {"department", "user"})
    Optional<StudentProfile> findWithDepartmentById(Long id);

    @EntityGraph(attributePaths = {"department"})
    Optional<StudentProfile> findByRollNumberIgnoreCase(String rollNumber);

    @EntityGraph(attributePaths = {"department"})
    Optional<StudentProfile> findByUserId(Long userId);

    boolean existsByRollNumberIgnoreCase(String rollNumber);
    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"department"})
    @Query("""
            SELECT s FROM StudentProfile s
            WHERE (:deptCode IS NULL OR UPPER(s.department.code) = UPPER(CAST(:deptCode AS string)))
              AND (:semester IS NULL OR s.currentSemester = :semester)
              AND (:query IS NULL OR LOWER(s.fullName) LIKE LOWER(CONCAT('%', CAST(:query AS string), '%'))
                   OR LOWER(s.rollNumber) LIKE LOWER(CONCAT('%', CAST(:query AS string), '%'))
                   OR LOWER(s.email) LIKE LOWER(CONCAT('%', CAST(:query AS string), '%')))
            """)
    Page<StudentProfile> search(
            @Param("deptCode") String deptCode,
            @Param("semester") Integer semester,
            @Param("query") String query,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"department"})
    @Query("""
            SELECT s FROM StudentProfile s
            WHERE s.active = true
              AND (:deptCode IS NULL OR UPPER(s.department.code) = UPPER(CAST(:deptCode AS string)))
            """)
    List<StudentProfile> findActiveByDepartment(@Param("deptCode") String deptCode);
}
