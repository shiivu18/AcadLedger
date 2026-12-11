package com.acadledger.repository;

import com.acadledger.domain.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:entityType IS NULL OR UPPER(a.entityType) = UPPER(CAST(:entityType AS string)))
              AND (:action IS NULL OR UPPER(a.action) = UPPER(CAST(:action AS string)))
              AND (:actorEmail IS NULL OR LOWER(a.actorEmail) LIKE LOWER(CONCAT('%', CAST(:actorEmail AS string), '%')))
            """)
    Page<AuditLog> search(
            @Param("entityType") String entityType,
            @Param("action") String action,
            @Param("actorEmail") String actorEmail,
            Pageable pageable
    );
}
