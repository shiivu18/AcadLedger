package com.acadledger.engine;

import com.acadledger.domain.enums.Grade;
import com.acadledger.engine.GradingPolicyEngine.CreditResultItem;
import com.acadledger.engine.GradingPolicyEngine.GpaSummary;
import com.acadledger.engine.GradingPolicyEngine.GradeEvaluation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GradingPolicyEngineTest {

    private final GradingPolicyEngine engine = new GradingPolicyEngine();

    @Test
    void evaluate_handlesBoundaryGradesAndCustomMaxMarks() {
        GradeEvaluation top = engine.evaluate(90, 100, 40);
        assertEquals(Grade.O, top.grade());
        assertEquals(10, top.gradePoints());
        assertTrue(top.passed());

        GradeEvaluation pass = engine.evaluate(40, 100, 40);
        assertEquals(Grade.P, pass.grade());
        assertEquals(4, pass.gradePoints());
        assertTrue(pass.passed());

        GradeEvaluation fail = engine.evaluate(39, 100, 40);
        assertEquals(Grade.F, fail.grade());
        assertEquals(0, fail.gradePoints());
        assertFalse(fail.passed());

        // Scaled 50-mark lab subject
        GradeEvaluation labTop = engine.evaluate(45, 50, 20);
        assertEquals(Grade.O, labTop.grade());
        assertEquals(new BigDecimal("90.00"), labTop.percentage());
    }

    @Test
    void evaluate_rejectsInvalidBounds() {
        assertThrows(IllegalArgumentException.class, () -> engine.evaluate(-1, 100, 40));
        assertThrows(IllegalArgumentException.class, () -> engine.evaluate(101, 100, 40));
    }

    @Test
    void computeGpa_computesCreditWeightedAverageAndBacklogs() {
        GpaSummary summary = engine.computeGpa(List.of(
                new CreditResultItem(new BigDecimal("4.0"), 10, true),
                new CreditResultItem(new BigDecimal("3.0"), 8, true),
                new CreditResultItem(new BigDecimal("3.0"), 0, false)
        ));

        // (40 + 24 + 0) / 10 = 6.40
        assertEquals(new BigDecimal("6.40"), summary.gpa());
        assertEquals(new BigDecimal("10.0"), summary.attemptedCredits());
        assertEquals(new BigDecimal("7.0"), summary.earnedCredits());
        assertEquals(1, summary.backlogCount());
    }

    @Test
    void computeGpa_handlesEmptyListSafely() {
        GpaSummary summary = engine.computeGpa(List.of());
        assertEquals(new BigDecimal("0.00"), summary.gpa());
        assertEquals(0, summary.backlogCount());
    }
}
