# AcadLedger — Academic Result Lifecycle & Tamper-Evident Transcript Platform

[![AcadLedger CI](https://github.com/shiivu18/StudentResultSystem/actions/workflows/ci.yml/badge.svg)](https://github.com/shiivu18/StudentResultSystem/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 3.2](https://img.shields.io/badge/Spring%20Boot-3.2.4-brightgreen)
![React 19](https://img.shields.io/badge/React-19-blue)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-336791)

**AcadLedger** transforms a legacy single-file Java CLI student record tool into a production-oriented academic result management, credit-weighted GPA analytics, and cryptographic transcript verification platform.

---

## Problem Statement

Typical academic result systems suffer from four real-world operational failures:
1. **Uncontrolled Mutations:** Marks can be silently altered after publication without an approval trail.
2. **Error-Prone Manual Entry:** Faculty upload marks for hundreds of students per semester; single-row failures or network retries cause duplicate or partial corruption.
3. **Opaque GPA & Ranking Logic:** Naive raw-sum grading ignores credit weights, pass/fail thresholds per course, and tie-breaking semantics.
4. **Transcript Forgery:** Printed PDFs and static mark sheets cannot be independently verified by employers or universities.

AcadLedger solves each of these with a **state-machine publication workflow**, **idempotent CSV batch ingestion**, **deterministic `BigDecimal` GPA & competition-ranking engines**, **optimistic locking**, and **constant-time HMAC-SHA256 signed transcript snapshots** with an unauthenticated public verification portal.

---

## System Architecture

```mermaid
flowchart LR
    Client["React + Tailwind UI\n(Nginx / Vite)"] -->|HTTPS / REST + JWT| Filter["RequestCorrelationFilter (X-Request-ID)\n+ JwtAuthenticationFilter"]
    Filter --> Controller["Versioned REST Controllers\n(/api/v1/**)"]
    Controller --> Service["Transactional Service Layer\n(Student, Result, BulkImport, ReEval, Transcript, Analytics)"]
    Service --> Engines["Pure Domain Engines\n(GradingPolicyEngine, RankingEngine, TranscriptIntegrityEngine)"]
    Service --> Repo["Spring Data JPA\n(@EntityGraph + Optimistic @Version)"]
    Service --> Audit["Immutable AuditLog"]
    Repo --> DB[("PostgreSQL 16 (prod)\nH2 PG-Mode (dev/test)\nManaged by Flyway")]
```

---

## Database Schema (ER Diagram)

```mermaid
erDiagram
    departments ||--o{ users : employs
    departments ||--o{ students : enrolls
    departments ||--o{ courses : offers
    users ||--o| students : links_portal_account
    students ||--o{ academic_results : earns
    courses ||--o{ academic_results : graded_in
    students ||--o{ transcript_snapshots : issued_for
    academic_results ||--o{ re_evaluation_requests : challenged_by
    users ||--o{ import_batches : uploads

    academic_results {
        bigint id PK
        bigint student_id FK
        bigint course_id FK
        int semester
        int marks_obtained
        varchar grade_letter
        int grade_points
        boolean passed
        varchar status "DRAFT | SUBMITTED | PUBLISHED"
        bigint version "Optimistic locking"
    }

    transcript_snapshots {
        bigint id PK
        bigint student_id FK
        int semester
        varchar verification_code UK
        numeric sgpa
        numeric cgpa
        text payload_json "Canonical sorted JSON"
        varchar signature_hash "HMAC-SHA256 hex"
    }
```

---

## Key Engineering Highlights

1. **Result State Machine (`DRAFT → SUBMITTED → PUBLISHED`):**
   - Faculty author `DRAFT` marks and submit a semester batch (`SUBMITTED`).
   - Only `ADMIN` (Exam Controller) can publish (`PUBLISHED`), atomically locking records against direct mutation and generating frozen `TranscriptSnapshot` records.
2. **Cryptographic Transcript Integrity (`TranscriptIntegrityEngine`):**
   - Canonicalizes course records sorted by `courseCode` so JSON key/element order is deterministic.
   - Signs payloads using **HMAC-SHA256** and verifies them using constant-time `MessageDigest.isEqual` to mitigate timing side-channel attacks.
   - Exposes a public unauthenticated endpoint `GET /api/v1/verify/{verificationCode}`.
3. **Post-Publication Re-evaluation Workflow (`ReEvaluationService`):**
   - Published marks cannot be edited via `PUT /api/v1/results/{id}`.
   - Students submit formal challenges; Admin approval atomically updates marks, recalculates SGPA/CGPA, **re-signs the transcript snapshot**, and logs before/after diffs in `audit_logs`.
4. **Idempotent Bulk CSV Ingestion (`BulkImportService`):**
   - Supports an `Idempotency-Key` header persisted in `import_batches` to safely replay retries without duplicate writes.
   - Uses $O(1)$ pre-indexed `HashMap` lookups for students and courses and reports structured per-row diagnostics (`PARTIAL` / `COMPLETED` / `FAILED`) without aborting valid rows.
5. **Optimistic Concurrency Control (`@Version`):**
   - Concurrent edits to draft marks compare `expectedVersion` and throw `409 Conflict` on stale updates, preventing lost updates.
6. **Deterministic Competition Ranking (`RankingEngine`):**
   - $O(N \log N)$ multi-key comparator: `GPA desc → Backlog count asc → Earned credits desc → Total marks desc → Roll number asc`, computing standard competition ranks (`1, 1, 3`) and percentiles.
7. **Observability & Auditability:**
   - Every HTTP request gets an `X-Request-ID` correlation token propagated into SLF4J `MDC`, error responses, and `audit_logs`.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 21, Spring Boot 3.2.4, Spring Security (JWT + BCrypt + Method Security), Spring Data JPA, Bean Validation, Spring Actuator, SpringDoc OpenAPI (Swagger) |
| **Database & Migrations** | PostgreSQL 16 (production/Docker), H2 in PostgreSQL compatibility mode (dev/integration tests), Flyway (`V1__init_schema.sql`) |
| **Frontend** | React 19, Vite 6, Tailwind CSS v4, Lucide React |
| **DevOps & CI** | Docker, Docker Compose, Nginx reverse proxy, GitHub Actions CI |
| **Testing** | JUnit 5, Spring Boot Test (`MockMvc`), Spring Security Test |

---

## Quick Start (Local Development — Zero External DB Required)

The `dev` profile runs with an in-memory H2 database (in PostgreSQL compatibility mode), Flyway migrations, and a deterministic `DataSeeder`.

### 1. Start the Backend
```bash
cd backend
mvn spring-boot:run
```
- API Base URL: `http://localhost:8080/api/v1`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health Check: `http://localhost:8080/actuator/health`

### 2. Start the Frontend
```bash
cd frontend
npm install
npm run dev
```
- Web UI: `http://localhost:5173`

### Demo Credentials (Dev Profile)
| Role | Email | Password | Capabilities |
|---|---|---|---|
| **Exam Controller (`ADMIN`)** | `controller@acadledger.edu` | `Admin@123` | Publish & sign semesters, approve/reject re-evaluations, manage students/courses |
| **Faculty (`FACULTY`)** | `faculty@acadledger.edu` | `Faculty@123` | Enter/edit draft marks, bulk CSV import, submit semester grades |
| **Student (`STUDENT`)** | `ananya@acadledger.edu` | `Student@123` | View own signed transcripts, check rank, file re-evaluation requests |

---

## Docker Compose Deployment (PostgreSQL + Backend + Nginx Frontend)

```bash
cp .env.example .env
# Edit .env with strong JWT_SECRET, TRANSCRIPT_SIGNING_SECRET, and POSTGRES_PASSWORD
docker compose up --build
```
- Application UI: `http://localhost:3000`
- Backend API: `http://localhost:8080`

---

## Running Tests

```bash
cd backend
mvn test
```

---

## API Overview

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `POST` | `/api/v1/auth/login` | Public | Authenticate and obtain JWT bearer token |
| `GET` | `/api/v1/auth/me` | Authenticated | Return current user and linked student profile |
| `GET` | `/api/v1/verify/{verificationCode}` | Public | Verify HMAC-SHA256 signature of a published transcript |
| `GET/POST` | `/api/v1/students` | Admin/Faculty (`POST` Admin) | Search/paginate students with CGPA, or register new student |
| `GET` | `/api/v1/students/{id}/transcript` | Owner / Faculty / Admin | Semester-wise SGPA/CGPA transcript with verification codes |
| `GET/POST` | `/api/v1/courses` | Auth (`POST` Admin) | List or create courses with credit & pass-mark rules |
| `GET/POST` | `/api/v1/results` | Auth / Faculty+Admin | Filter results or upsert draft marks |
| `PUT` | `/api/v1/results/{id}` | Faculty / Admin | Update unpublished marks with `expectedVersion` lock |
| `POST` | `/api/v1/results/import` | Faculty / Admin | Bulk CSV import with row errors & `Idempotency-Key` |
| `POST` | `/api/v1/results/submit` | Faculty / Admin | Transition `DRAFT` results to `SUBMITTED` |
| `POST` | `/api/v1/results/publish` | Admin | Publish semester results & issue HMAC-signed transcripts |
| `GET/POST` | `/api/v1/reevaluations` | Authenticated | List or file grade challenge on a `PUBLISHED` result |
| `PATCH` | `/api/v1/reevaluations/{id}/review` | Admin | Approve/reject challenge & re-sign transcript |
| `GET` | `/api/v1/analytics/overview` | Faculty / Admin | Pass rates, grade distribution, toppers, at-risk list |
| `GET` | `/api/v1/analytics/leaderboard` | Authenticated | Deterministic competition ranking with percentiles |
| `GET` | `/api/v1/audit-logs` | Faculty / Admin | Search immutable audit trail by entity/actor/action |

---

## Evolution from v1 (Legacy CLI) to v2 (AcadLedger)

The original repository (`src/record/`) was a 4-file console prototype using in-memory `HashMap` storage and flat-file CSV persistence that dropped result records on save. AcadLedger preserves the core OOP domain (`Student`, `Result`, $O(1)$ lookup, sorting, topper identification) while resolving every structural limitation: persistent relational schema via Flyway, credit-weighted 10-point GPA computation, RBAC security, concurrency safety, and verifiable transcripts.

---

## Author

**Shiva Kumara N** · B.E. Computer Science & Engineering, VVCE Mysuru
