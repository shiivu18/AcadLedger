package com.acadledger.repository;

import com.acadledger.domain.entity.TranscriptSnapshot;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TranscriptSnapshotRepository extends JpaRepository<TranscriptSnapshot, Long> {

    @EntityGraph(attributePaths = {"student", "student.department", "issuedBy"})
    Optional<TranscriptSnapshot> findByVerificationCodeIgnoreCase(String verificationCode);

    Optional<TranscriptSnapshot> findByStudentIdAndSemester(Long studentId, int semester);

    @EntityGraph(attributePaths = {"student", "student.department"})
    List<TranscriptSnapshot> findByStudentIdOrderBySemesterAsc(Long studentId);
}
