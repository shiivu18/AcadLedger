package com.acadledger.repository;

import com.acadledger.domain.entity.ImportBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ImportBatchRepository extends JpaRepository<ImportBatch, Long> {
    Optional<ImportBatch> findByIdempotencyKey(String idempotencyKey);
    List<ImportBatch> findTop10ByOrderByCreatedAtDesc();
}
