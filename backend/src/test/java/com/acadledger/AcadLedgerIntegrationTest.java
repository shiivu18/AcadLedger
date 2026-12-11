package com.acadledger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AcadLedgerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    @Test
    void rbacEnforcesAuthenticationAndRoleBoundaries() throws Exception {
        mockMvc.perform(get("/api/v1/students"))
                .andExpect(status().isUnauthorized());

        String studentToken = loginAndGetToken("ananya@acadledger.edu", "Student@123");

        // Student cannot list all students
        mockMvc.perform(get("/api/v1/students")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // Student can view own transcript (studentId = 1 in seeded dev dataset)
        mockMvc.perform(get("/api/v1/students/1/transcript")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rollNumber").value("4VV22CS001"));

        // Student cannot view another student's transcript
        mockMvc.perform(get("/api/v1/students/2/transcript")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void optimisticLockingAndPublishedImmutabilityAreEnforced() throws Exception {
        String facultyToken = loginAndGetToken("faculty@acadledger.edu", "Faculty@123");

        // Find a DRAFT result
        MvcResult draftRes = mockMvc.perform(get("/api/v1/results?status=DRAFT")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode draftNode = objectMapper.readTree(draftRes.getResponse().getContentAsString())
                .get("content").get(0);
        long draftId = draftNode.get("id").asLong();
        long version = draftNode.get("version").asLong();

        // Wrong version triggers 409 Conflict
        mockMvc.perform(put("/api/v1/results/" + draftId)
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marksObtained\":88,\"expectedVersion\":" + (version + 99) + "}"))
                .andExpect(status().isConflict());

        // Valid version succeeds
        mockMvc.perform(put("/api/v1/results/" + draftId)
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marksObtained\":88,\"expectedVersion\":" + version + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marksObtained").value(88));

        // Published result cannot be directly edited
        MvcResult pubRes = mockMvc.perform(get("/api/v1/results?status=PUBLISHED")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andReturn();
        long pubId = objectMapper.readTree(pubRes.getResponse().getContentAsString())
                .get("content").get(0).get("id").asLong();

        mockMvc.perform(put("/api/v1/results/" + pubId)
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marksObtained\":95,\"expectedVersion\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("PUBLISHED")));
    }

    @Test
    void bulkCsvImportSupportsRowErrorsAndIdempotencyReplay() throws Exception {
        String facultyToken = loginAndGetToken("faculty@acadledger.edu", "Faculty@123");

        String csv = """
                rollNumber,courseCode,semester,academicYear,marksObtained
                4VV22CS002,CS502,5,2026-27,86
                UNKNOWN_ROLL,CS502,5,2026-27,75
                4VV22CS003,CS502,5,2026-27,150
                """;
        MockMultipartFile file = new MockMultipartFile(
                "file", "sem5_marks.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        String idemKey = "batch-test-key-001";

        mockMvc.perform(multipart("/api/v1/results/import")
                        .file(file)
                        .header("Authorization", "Bearer " + facultyToken)
                        .header("Idempotency-Key", idemKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deduplicated").value(false))
                .andExpect(jsonPath("$.status").value("PARTIAL"))
                .andExpect(jsonPath("$.successRows").value(1))
                .andExpect(jsonPath("$.failedRows").value(2));

        // Second request with identical Idempotency-Key replays cached batch
        mockMvc.perform(multipart("/api/v1/results/import")
                        .file(file)
                        .header("Authorization", "Bearer " + facultyToken)
                        .header("Idempotency-Key", idemKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deduplicated").value(true))
                .andExpect(jsonPath("$.successRows").value(1));
    }

    @Test
    void reEvaluationApprovalUpdatesMarksAndResignsPublicTranscript() throws Exception {
        String adminToken = loginAndGetToken("controller@acadledger.edu", "Admin@123");

        // Fetch seeded PENDING re-evaluation request
        MvcResult listRes = mockMvc.perform(get("/api/v1/reevaluations?status=PENDING")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode pending = objectMapper.readTree(listRes.getResponse().getContentAsString())
                .get("content").get(0);
        long reqId = pending.get("id").asLong();
        long studentId = pending.get("studentId").asLong();

        // Approve and revise marks from 78 -> 91
        mockMvc.perform(patch("/api/v1/reevaluations/" + reqId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approved":true,"revisedMarks":91,"reviewerComment":"Recount verified."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approvedMarks").value(91));

        // Retrieve updated verificationCode from student's transcript
        MvcResult txRes = mockMvc.perform(get("/api/v1/students/" + studentId + "/transcript")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode txNode = objectMapper.readTree(txRes.getResponse().getContentAsString());
        String verCode = txNode.get("semesters").get(0).get("verificationCode").asText();
        assertNotNull(verCode);

        // Public unauthenticated verification endpoint confirms updated authentic signature
        mockMvc.perform(get("/api/v1/verify/" + verCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authentic").value(true))
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED_AUTHENTIC"))
                .andExpect(jsonPath("$.courses[?(@.courseCode=='CS402')].marksObtained", hasItem(91)));
    }

    @Test
    void semesterWorkflowSubmitPublishAndAnalyticsWorkEndToEnd() throws Exception {
        String facultyToken = loginAndGetToken("faculty@acadledger.edu", "Faculty@123");
        String adminToken = loginAndGetToken("controller@acadledger.edu", "Admin@123");

        // Faculty submits Semester 5 drafts
        mockMvc.perform(post("/api/v1/results/submit")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semester\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affectedCount", greaterThanOrEqualTo(1)));

        // Admin publishes & cryptographically signs Semester 5
        mockMvc.perform(post("/api/v1/results/publish")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semester\":5,\"academicYear\":\"2026-27\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transcriptsIssued", greaterThanOrEqualTo(1)));

        // Analytics overview & leaderboard return valid aggregations
        mockMvc.perform(get("/api/v1/analytics/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents", greaterThanOrEqualTo(10)))
                .andExpect(jsonPath("$.publishedResults", greaterThanOrEqualTo(30)));

        mockMvc.perform(get("/api/v1/analytics/leaderboard")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rank").value(1));

        // Audit logs capture operations with correlation IDs
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", not(empty())));
    }
}
