package com.acadledger.engine;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;

/**
 * Cryptographic integrity engine for tamper-evident academic transcripts.
 * Serializes canonical transcript payloads and computes constant-time verifiable HMAC-SHA256 digests.
 */
@Component
public class TranscriptIntegrityEngine {

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final byte[] signingKeyBytes;
    private final ObjectMapper canonicalMapper;

    public TranscriptIntegrityEngine(
            @Value("${app.transcript.signing-secret}") String signingSecret,
            ObjectMapper objectMapper
    ) {
        this.signingKeyBytes = signingSecret.getBytes(StandardCharsets.UTF_8);
        this.canonicalMapper = objectMapper.copy()
                .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
    }

    public record TranscriptCourseLine(
            String courseCode,
            String courseTitle,
            BigDecimal credits,
            int marksObtained,
            int maxMarks,
            String gradeLetter,
            int gradePoints,
            boolean passed
    ) {}

    public record CanonicalTranscriptPayload(
            String rollNumber,
            String studentName,
            String departmentCode,
            int semester,
            String academicYear,
            BigDecimal sgpa,
            BigDecimal cgpa,
            BigDecimal totalCreditsEarned,
            List<TranscriptCourseLine> courses
    ) {}

    public String serializeCanonicalPayload(CanonicalTranscriptPayload payload) {
        List<TranscriptCourseLine> sortedCourses = payload.courses().stream()
                .sorted(Comparator.comparing(TranscriptCourseLine::courseCode))
                .toList();
        CanonicalTranscriptPayload normalized = new CanonicalTranscriptPayload(
                payload.rollNumber(),
                payload.studentName(),
                payload.departmentCode(),
                payload.semester(),
                payload.academicYear(),
                payload.sgpa(),
                payload.cgpa(),
                payload.totalCreditsEarned(),
                sortedCourses
        );
        try {
            return canonicalMapper.writeValueAsString(normalized);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize canonical transcript payload", e);
        }
    }

    public String signPayload(String canonicalPayloadJson) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(signingKeyBytes, HMAC_ALGORITHM));
            byte[] rawHmac = mac.doFinal(canonicalPayloadJson.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(rawHmac);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 signature", e);
        }
    }

    public boolean verifySignature(String canonicalPayloadJson, String expectedHexSignature) {
        if (canonicalPayloadJson == null || expectedHexSignature == null) {
            return false;
        }
        String computed = signPayload(canonicalPayloadJson);
        return MessageDigest.isEqual(
                computed.getBytes(StandardCharsets.UTF_8),
                expectedHexSignature.getBytes(StandardCharsets.UTF_8)
        );
    }

    public String buildVerificationCode(String rollNumber, int semester, String signatureHex) {
        String prefix = signatureHex.substring(0, 8).toUpperCase();
        return "VER-S" + semester + "-" + rollNumber.toUpperCase() + "-" + prefix;
    }
}
