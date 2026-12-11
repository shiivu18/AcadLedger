package com.acadledger.config;

import com.acadledger.domain.entity.*;
import com.acadledger.domain.enums.ReEvalStatus;
import com.acadledger.domain.enums.ResultStatus;
import com.acadledger.domain.enums.Role;
import com.acadledger.engine.GradingPolicyEngine;
import com.acadledger.engine.GradingPolicyEngine.GradeEvaluation;
import com.acadledger.repository.*;
import com.acadledger.service.AuditService;
import com.acadledger.service.TranscriptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final StudentProfileRepository studentRepository;
    private final CourseRepository courseRepository;
    private final AcademicResultRepository resultRepository;
    private final ReEvaluationRequestRepository reEvalRepository;
    private final GradingPolicyEngine gradingPolicyEngine;
    private final TranscriptService transcriptService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            DepartmentRepository departmentRepository,
            UserRepository userRepository,
            StudentProfileRepository studentRepository,
            CourseRepository courseRepository,
            AcademicResultRepository resultRepository,
            ReEvaluationRequestRepository reEvalRepository,
            GradingPolicyEngine gradingPolicyEngine,
            TranscriptService transcriptService,
            AuditService auditService,
            PasswordEncoder passwordEncoder
    ) {
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.courseRepository = courseRepository;
        this.resultRepository = resultRepository;
        this.reEvalRepository = reEvalRepository;
        this.gradingPolicyEngine = gradingPolicyEngine;
        this.transcriptService = transcriptService;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (departmentRepository.count() > 0) {
            return;
        }

        Department cse = departmentRepository.save(new Department("CSE", "Computer Science & Engineering"));
        Department ise = departmentRepository.save(new Department("ISE", "Information Science & Engineering"));
        Department ece = departmentRepository.save(new Department("ECE", "Electronics & Communication Engineering"));

        User admin = userRepository.save(new User(
                "controller@acadledger.edu",
                passwordEncoder.encode("Admin@123"),
                "Dr. Kavitha Rao (Exam Controller)",
                Role.ADMIN,
                null
        ));
        User faculty = userRepository.save(new User(
                "faculty@acadledger.edu",
                passwordEncoder.encode("Faculty@123"),
                "Prof. Raghavendra Nair",
                Role.FACULTY,
                cse
        ));
        User studentUser = userRepository.save(new User(
                "ananya@acadledger.edu",
                passwordEncoder.encode("Student@123"),
                "Ananya Deshmukh",
                Role.STUDENT,
                cse
        ));

        StudentProfile s1 = createStudent("4VV22CS001", "Ananya Deshmukh", "ananya@acadledger.edu", cse, 2022, 5, studentUser);
        StudentProfile s2 = createStudent("4VV22CS002", "Rohan Kulkarni", "rohan.k@acadledger.edu", cse, 2022, 5, null);
        StudentProfile s3 = createStudent("4VV22CS003", "Meera Iyer", "meera.iyer@acadledger.edu", cse, 2022, 5, null);
        StudentProfile s4 = createStudent("4VV22CS004", "Karthik Gowda", "karthik.g@acadledger.edu", cse, 2022, 5, null);
        StudentProfile s5 = createStudent("4VV22CS005", "Siddharth Menon", "siddharth.m@acadledger.edu", cse, 2022, 5, null);
        StudentProfile s6 = createStudent("4VV22IS001", "Divya Shetty", "divya.s@acadledger.edu", ise, 2022, 5, null);
        StudentProfile s7 = createStudent("4VV22IS002", "Aditya Sharma", "aditya.s@acadledger.edu", ise, 2022, 5, null);
        StudentProfile s8 = createStudent("4VV22IS003", "Neha Verma", "neha.v@acadledger.edu", ise, 2022, 5, null);
        StudentProfile s9 = createStudent("4VV22EC001", "Pranav Joshi", "pranav.j@acadledger.edu", ece, 2022, 5, null);
        StudentProfile s10 = createStudent("4VV22EC002", "Shreya Hegde", "shreya.h@acadledger.edu", ece, 2022, 5, null);

        // Semester 4 Courses (Published)
        Course cs401 = createCourse("CS401", "Design & Analysis of Algorithms", cse, 4, "4.0", 100, 40);
        Course cs402 = createCourse("CS402", "Operating Systems", cse, 4, "4.0", 100, 40);
        Course cs403 = createCourse("CS403", "Database Management Systems", cse, 4, "3.0", 100, 40);
        Course cs404 = createCourse("CS404", "Computer Networks", cse, 4, "3.0", 100, 40);

        // Semester 5 Courses (In Progress - Draft / Submitted)
        Course cs501 = createCourse("CS501", "Distributed Systems", cse, 5, "4.0", 100, 40);
        Course cs502 = createCourse("CS502", "Compiler Design", cse, 5, "4.0", 100, 40);
        Course is501 = createCourse("IS501", "Cloud Architecture", ise, 5, "3.0", 100, 40);
        Course ec501 = createCourse("EC501", "Embedded Systems", ece, 5, "4.0", 100, 40);

        // Seed Semester 4 Published Results
        AcademicResult ananyaOsResult = saveResult(s1, cs402, 4, "2025-26", 78, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s1, cs401, 4, "2025-26", 94, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s1, cs403, 4, "2025-26", 91, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s1, cs404, 4, "2025-26", 88, ResultStatus.PUBLISHED, faculty, admin);

        saveResult(s2, cs401, 4, "2025-26", 92, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s2, cs402, 4, "2025-26", 87, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s2, cs403, 4, "2025-26", 85, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s2, cs404, 4, "2025-26", 82, ResultStatus.PUBLISHED, faculty, admin);

        saveResult(s3, cs401, 4, "2025-26", 95, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s3, cs402, 4, "2025-26", 91, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s3, cs403, 4, "2025-26", 89, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s3, cs404, 4, "2025-26", 90, ResultStatus.PUBLISHED, faculty, admin);

        // Tied performer & at-risk student for realistic ranking & analytics
        saveResult(s4, cs401, 4, "2025-26", 34, ResultStatus.PUBLISHED, faculty, admin); // Backlog
        saveResult(s4, cs402, 4, "2025-26", 52, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s4, cs403, 4, "2025-26", 48, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s4, cs404, 4, "2025-26", 55, ResultStatus.PUBLISHED, faculty, admin);

        saveResult(s5, cs401, 4, "2025-26", 76, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s5, cs402, 4, "2025-26", 71, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s5, cs403, 4, "2025-26", 68, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s5, cs404, 4, "2025-26", 74, ResultStatus.PUBLISHED, faculty, admin);

        saveResult(s6, cs401, 4, "2025-26", 89, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s6, cs403, 4, "2025-26", 93, ResultStatus.PUBLISHED, faculty, admin);

        saveResult(s7, cs401, 4, "2025-26", 62, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s7, cs403, 4, "2025-26", 36, ResultStatus.PUBLISHED, faculty, admin); // Backlog

        saveResult(s8, cs401, 4, "2025-26", 84, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s8, cs403, 4, "2025-26", 81, ResultStatus.PUBLISHED, faculty, admin);

        saveResult(s9, cs402, 4, "2025-26", 79, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s9, cs404, 4, "2025-26", 83, ResultStatus.PUBLISHED, faculty, admin);

        saveResult(s10, cs402, 4, "2025-26", 91, ResultStatus.PUBLISHED, faculty, admin);
        saveResult(s10, cs404, 4, "2025-26", 88, ResultStatus.PUBLISHED, faculty, admin);

        // Issue cryptographically signed Semester 4 transcript snapshots
        for (StudentProfile sp : List.of(s1, s2, s3, s4, s5, s6, s7, s8, s9, s10)) {
            transcriptService.issueOrUpdateSnapshot(sp.getId(), 4, "2025-26", admin);
        }

        // Seed Semester 5 Draft / Submitted Results ready for workflow demonstration
        saveResult(s1, cs501, 5, "2026-27", 92, ResultStatus.SUBMITTED, faculty, null);
        saveResult(s2, cs501, 5, "2026-27", 84, ResultStatus.SUBMITTED, faculty, null);
        saveResult(s3, cs501, 5, "2026-27", 96, ResultStatus.SUBMITTED, faculty, null);
        saveResult(s1, cs502, 5, "2026-27", 89, ResultStatus.DRAFT, faculty, null);
        saveResult(s6, is501, 5, "2026-27", 91, ResultStatus.DRAFT, faculty, null);
        saveResult(s9, ec501, 5, "2026-27", 86, ResultStatus.DRAFT, faculty, null);

        // Seed 1 pending re-evaluation request
        ReEvaluationRequest req = new ReEvaluationRequest();
        req.setResult(ananyaOsResult);
        req.setStudent(s1);
        req.setRequestedBy(studentUser);
        req.setReason("Requesting totaling verification for Part-B Question 4 (Concurrency & Deadlocks).");
        req.setOriginalMarks(78);
        req.setProposedMarks(84);
        req.setStatus(ReEvalStatus.PENDING);
        reEvalRepository.save(req);

        auditService.record(
                "SEED_DEMO_DATA",
                "SYSTEM",
                "INIT",
                null,
                "Seeded 3 departments, 10 students, 8 courses, Semester 4 signed transcripts"
        );
        log.info("AcadLedger demo dataset initialized successfully.");
    }

    private StudentProfile createStudent(
            String roll, String name, String email, Department dept, int year, int sem, User user
    ) {
        StudentProfile s = new StudentProfile(roll, name, email, dept, year, sem);
        s.setUser(user);
        return studentRepository.save(s);
    }

    private Course createCourse(
            String code, String title, Department dept, int sem, String credits, int maxMarks, int passMarks
    ) {
        return courseRepository.save(new Course(
                code, title, dept, sem, new BigDecimal(credits), maxMarks, passMarks
        ));
    }

    private AcademicResult saveResult(
            StudentProfile student,
            Course course,
            int sem,
            String academicYear,
            int marks,
            ResultStatus status,
            User submittedBy,
            User publishedBy
    ) {
        GradeEvaluation eval = gradingPolicyEngine.evaluate(marks, course.getMaxMarks(), course.getPassMarks());
        AcademicResult r = new AcademicResult();
        r.setStudent(student);
        r.setCourse(course);
        r.setSemester(sem);
        r.setAcademicYear(academicYear);
        r.setMarksObtained(marks);
        r.setMaxMarks(course.getMaxMarks());
        r.setGradeLetter(eval.grade().getSymbol());
        r.setGradePoints(eval.gradePoints());
        r.setPassed(eval.passed());
        r.setStatus(status);
        r.setSubmittedBy(submittedBy);
        if (status == ResultStatus.PUBLISHED) {
            r.setPublishedBy(publishedBy);
            r.setPublishedAt(Instant.now());
        }
        return resultRepository.save(r);
    }
}
