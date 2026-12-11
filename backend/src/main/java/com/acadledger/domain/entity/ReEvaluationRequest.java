package com.acadledger.domain.entity;

import com.acadledger.domain.enums.ReEvalStatus;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "re_evaluation_requests")
public class ReEvaluationRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "result_id", nullable = false)
    private AcademicResult result;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentProfile student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by", nullable = false)
    private User requestedBy;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "original_marks", nullable = false)
    private int originalMarks;

    @Column(name = "proposed_marks")
    private Integer proposedMarks;

    @Column(name = "approved_marks")
    private Integer approvedMarks;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ReEvalStatus status = ReEvalStatus.PENDING;

    @Column(name = "reviewer_comment", columnDefinition = "TEXT")
    private String reviewerComment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Version
    @Column(nullable = false)
    private long version = 0L;

    public ReEvaluationRequest() {}

    public Long getId() { return id; }
    public AcademicResult getResult() { return result; }
    public void setResult(AcademicResult result) { this.result = result; }
    public StudentProfile getStudent() { return student; }
    public void setStudent(StudentProfile student) { this.student = student; }
    public User getRequestedBy() { return requestedBy; }
    public void setRequestedBy(User requestedBy) { this.requestedBy = requestedBy; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public int getOriginalMarks() { return originalMarks; }
    public void setOriginalMarks(int originalMarks) { this.originalMarks = originalMarks; }
    public Integer getProposedMarks() { return proposedMarks; }
    public void setProposedMarks(Integer proposedMarks) { this.proposedMarks = proposedMarks; }
    public Integer getApprovedMarks() { return approvedMarks; }
    public void setApprovedMarks(Integer approvedMarks) { this.approvedMarks = approvedMarks; }
    public ReEvalStatus getStatus() { return status; }
    public void setStatus(ReEvalStatus status) { this.status = status; }
    public String getReviewerComment() { return reviewerComment; }
    public void setReviewerComment(String reviewerComment) { this.reviewerComment = reviewerComment; }
    public User getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(User reviewedBy) { this.reviewedBy = reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }
}
