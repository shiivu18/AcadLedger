package com.acadledger.repository;

import com.acadledger.domain.entity.ReEvaluationRequest;
import com.acadledger.domain.enums.ReEvalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ReEvaluationRequestRepository extends JpaRepository<ReEvaluationRequest, Long> {

    @EntityGraph(attributePaths = {"result", "result.course", "student", "student.department", "requestedBy", "reviewedBy"})
    Optional<ReEvaluationRequest> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"result", "result.course", "student", "student.department", "requestedBy", "reviewedBy"})
    @Query("""
            SELECT rr FROM ReEvaluationRequest rr
            WHERE (:status IS NULL OR rr.status = :status)
              AND (:studentId IS NULL OR rr.student.id = :studentId)
            """)
    Page<ReEvaluationRequest> search(
            @Param("status") ReEvalStatus status,
            @Param("studentId") Long studentId,
            Pageable pageable
    );

    boolean existsByResultIdAndStatus(Long resultId, ReEvalStatus status);

    long countByStatus(ReEvalStatus status);
}
