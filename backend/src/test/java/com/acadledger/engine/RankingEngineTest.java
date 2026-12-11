package com.acadledger.engine;

import com.acadledger.engine.RankingEngine.RankCandidate;
import com.acadledger.engine.RankingEngine.RankedStudent;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RankingEngineTest {

    private final RankingEngine engine = new RankingEngine();

    @Test
    void rank_handlesTiesAndTieBreakersDeterministically() {
        List<RankCandidate> candidates = List.of(
                new RankCandidate(1L, "4VV22CS002", "Rohan", "CSE", 5,
                        new BigDecimal("9.10"), new BigDecimal("14.0"), 350, 400, 0),
                new RankCandidate(2L, "4VV22CS001", "Ananya", "CSE", 5,
                        new BigDecimal("9.10"), new BigDecimal("14.0"), 350, 400, 0),
                new RankCandidate(3L, "4VV22CS003", "Meera", "CSE", 5,
                        new BigDecimal("8.50"), new BigDecimal("14.0"), 320, 400, 0)
        );

        List<RankedStudent> ranked = engine.rank(candidates);
        assertEquals(3, ranked.size());

        // Both rank 1 (tied), alphabetical rollNumber tie-break puts 4VV22CS001 first
        assertEquals(1, ranked.get(0).rank());
        assertTrue(ranked.get(0).tied());
        assertEquals("4VV22CS001", ranked.get(0).rollNumber());

        assertEquals(1, ranked.get(1).rank());
        assertTrue(ranked.get(1).tied());
        assertEquals("4VV22CS002", ranked.get(1).rollNumber());

        // Standard competition ranking skips rank 2 -> rank 3
        assertEquals(3, ranked.get(2).rank());
        assertFalse(ranked.get(2).tied());
        assertEquals(new BigDecimal("0.00"), ranked.get(2).percentile());
    }

    @Test
    void rank_singleCandidateGetsHundredPercentile() {
        List<RankedStudent> ranked = engine.rank(List.of(
                new RankCandidate(1L, "4VV22CS001", "Ananya", "CSE", 5,
                        new BigDecimal("9.50"), new BigDecimal("14.0"), 380, 400, 0)
        ));
        assertEquals(1, ranked.size());
        assertEquals(1, ranked.get(0).rank());
        assertEquals(new BigDecimal("100.00"), ranked.get(0).percentile());
    }
}
