# AcadLedger — Engineering Design, Trade-offs & Interview Reference

This document captures the architectural decisions, time/space complexity, security controls, and scalability boundaries of AcadLedger for technical deep dives.

---

## 1. Architectural Decisions & Trade-offs

### Modular Monolith vs. Microservices
- **Decision:** Single Spring Boot modular monolith separated by clear package boundaries (`controller → service → engine → repository → domain`).
- **Why:** Publishing results, updating marks, re-signing transcripts, and writing audit logs must happen inside **ACID database transactions**. Splitting into microservices would introduce distributed transaction complexity (2PC/Saga) without an operational need at university scale (tens of thousands of students, not millions of QPS).
- **Trade-off:** Independent scaling of heavy batch imports is deferred; if bulk ingestion ever grew 100x, `BulkImportService` can be extracted behind a message queue (e.g., RabbitMQ/Kafka) without rewriting `GradingPolicyEngine`.

### Pure Domain Engines (`engine/`)
- **Decision:** Keep `GradingPolicyEngine`, `RankingEngine`, and `TranscriptIntegrityEngine` free of JPA/HTTP dependencies.
- **Why:** Deterministic unit testing in milliseconds without booting Spring context or a database, plus clean separation of business rules from persistence.

### Snapshot + HMAC-SHA256 vs. Asymmetric PKI / Blockchain
- **Decision:** Freeze canonical JSON payloads in `transcript_snapshots` and sign with server-managed **HMAC-SHA256** (`MessageDigest.isEqual` constant-time verification).
- **Why:** Zero key-ceremony overhead while preventing undetected DB tampering and enabling public verification via short `VER-S{sem}-{roll}-{hashPrefix}` codes.
- **Trade-off & Future Upgrade:** HMAC relies on a shared secret at the verifying university server. If third parties needed offline verification without calling `/api/v1/verify/{code}`, upgrading `TranscriptIntegrityEngine` to **Ed25519 / RSA asymmetric signatures** with a published public key (JWKS) is a drop-in change.

### Optimistic Locking (`@Version`) vs. Pessimistic Row Locks (`SELECT ... FOR UPDATE`)
- **Decision:** JPA `@Version` on `AcademicResult`, `TranscriptSnapshot`, and `ReEvaluationRequest`.
- **Why:** Read-heavy workload with low write contention; pessimistic locks hold DB connections across user think-time and risk deadlocks. Optimistic locking rejects stale edits cleanly with `409 Conflict`.

---

## 2. Complexity & Database Optimization

- **Bulk CSV Import (`BulkImportService`):**
  - Preloads `studentByRoll` and `courseByCode` into `HashMap`s in $O(S + C)$ time, giving $O(1)$ per-row resolution instead of $O(R)$ database round-trips ($N+1$ elimination).
  - Overall time complexity for $R$ CSV rows: $O(S + C + R)$ memory lookups + batched JPA persistence.
- **Leaderboard Ranking (`RankingEngine`):**
  - Uses TimSort (`List.sort`) with a 5-level deterministic comparator: $O(N \log N)$ time, $O(N)$ space.
  - Avoids $N+1$ queries in `AnalyticsService` and `StudentService` by using `@EntityGraph(attributePaths = {"student", "student.department", "course"})` and grouping results in memory by `studentId`.
- **Database Indexes (`V1__init_schema.sql`):**
  - Composite unique index `uq_student_course_sem(student_id, course_id, semester)` enforces data integrity at the DB layer and speeds up upsert lookups.
  - Targeted indexes on `(department_id, current_semester)`, `(status, semester)`, `verification_code`, and `audit_logs(created_at)`.

---

## 3. Security Considerations

- **Authentication:** Stateless JWT (`jjwt` 0.12.5, HMAC-SHA256) with BCrypt password hashing (`BCryptPasswordEncoder`).
- **Authorization (RBAC + Ownership):**
  - Endpoint-level `@PreAuthorize` (`ADMIN`, `FACULTY`, `STUDENT`).
  - Object-level ownership enforcement in `StudentController`, `ResultController`, and `ReEvaluationService`: a `STUDENT` user can only view their own profile/transcript/published results and cannot enumerate or view peers (`403 Forbidden`).
- **Immutability Guard:** `PUBLISHED` results reject direct `PUT/POST` mutations; post-publication changes must pass through `ReEvaluationService` which writes an immutable before/after audit record and re-signs the transcript.
- **Constant-Time Signature Check:** `MessageDigest.isEqual` prevents timing attacks when comparing hex digests.

---

## 4. Scalability Limits & Future Improvements

- **Current Bottleneck:** `AnalyticsService` currently aggregates `AcademicResult` rows in application memory. Up to ~50,000 result rows this takes milliseconds; beyond ~500,000 rows, moving grade distribution and course pass-rate aggregations into SQL `GROUP BY` projections or materialized views is recommended.
- **Async Import Queue:** Very large CSV files (>10,000 rows) should be processed asynchronously (`202 Accepted` + job polling) rather than synchronously inside an HTTP request thread.
- **Key Rotation:** Adding a `key_version` column on `transcript_snapshots` would allow rotating `TRANSCRIPT_SIGNING_SECRET` without invalidating historical transcripts.
