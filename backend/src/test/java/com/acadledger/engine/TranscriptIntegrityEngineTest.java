package com.acadledger.engine;

import com.acadledger.engine.TranscriptIntegrityEngine.CanonicalTranscriptPayload;
import com.acadledger.engine.TranscriptIntegrityEngine.TranscriptCourseLine;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TranscriptIntegrityEngineTest {

    private final TranscriptIntegrityEngine engine = new TranscriptIntegrityEngine(
            "unit-test-hmac-secret-key-minimum-32-chars",
            new ObjectMapper()
    );

    @Test
    void canonicalSerializationIsOrderIndependentAndDetectsTampering() {
        TranscriptCourseLine c1 = new TranscriptCourseLine(
                "CS401", "Algorithms", new BigDecimal("4.0"), 94, 100, "O", 10, true);
        TranscriptCourseLine c2 = new TranscriptCourseLine(
                "CS402", "Operating Systems", new BigDecimal("4.0"), 88, 100, "A+", 9, true);

        CanonicalTranscriptPayload payloadOrderA = new CanonicalTranscriptPayload(
                "4VV22CS001", "Ananya", "CSE", 4, "2025-26",
                new BigDecimal("9.50"), new BigDecimal("9.50"), new BigDecimal("8.0"),
                List.of(c1, c2)
        );
        CanonicalTranscriptPayload payloadOrderB = new CanonicalTranscriptPayload(
                "4VV22CS001", "Ananya", "CSE", 4, "2025-26",
                new BigDecimal("9.50"), new BigDecimal("9.50"), new BigDecimal("8.0"),
                List.of(c2, c1)
        );

        String jsonA = engine.serializeCanonicalPayload(payloadOrderA);
        String jsonB = engine.serializeCanonicalPayload(payloadOrderB);
        assertEquals(jsonA, jsonB);

        String sig = engine.signPayload(jsonA);
        assertTrue(engine.verifySignature(jsonA, sig));

        // Tamper one mark value
        String tamperedJson = jsonA.replace("\"marksObtained\":94", "\"marksObtained\":99");
        assertFalse(engine.verifySignature(tamperedJson, sig));

        String code = engine.buildVerificationCode("4VV22CS001", 4, sig);
        assertTrue(code.startsWith("VER-S4-4VV22CS001-"));
    }
}
