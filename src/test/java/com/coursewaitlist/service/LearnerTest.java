package com.coursewaitlist.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Record validation and the prerequisite boundary. */
class LearnerTest {

    /**
     * The boundary is inclusive at 70.
     *
     * @param marks    percentage
     * @param eligible expected result
     */
    @ParameterizedTest
    @CsvSource({"0,false", "69.99,false", "70,true", "70.00,true", "70.01,true", "100,true"})
    void prerequisiteBoundary(String marks, boolean eligible) {
        assertEquals(eligible, new Learner("S1", new BigDecimal(marks)).meetsPrerequisite());
    }

    /**
     * Out-of-range or over-precise marks cannot be represented.
     *
     * @param marks invalid percentage
     */
    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "100.01", "69.999", "1E+999999999", "1E-999999999"})
    void invalidMarksAreRejected(String marks) {
        assertThrows(IllegalArgumentException.class, () -> new Learner("S1", new BigDecimal(marks)));
    }

    /** Null and malformed components are rejected. */
    @Test
    void nullAndMalformedComponentsAreRejected() {
        assertThrows(NullPointerException.class, () -> new Learner(null, BigDecimal.TEN));
        assertThrows(NullPointerException.class, () -> new Learner("S1", null));
        assertThrows(IllegalArgumentException.class, () -> new Learner("bad id", BigDecimal.TEN));
    }

    /** Ids are trimmed, upper-cased and limited to 20 characters. */
    @Test
    void idNormalisationEdges() {
        assertEquals(Optional.of("AB-1_2"), Learner.normalizeId("  ab-1_2  "));
        assertEquals(Optional.of("A".repeat(20)), Learner.normalizeId("a".repeat(20)));
        assertEquals(Optional.empty(), Learner.normalizeId("a".repeat(21)));
        assertEquals(Optional.empty(), Learner.normalizeId(null));
    }
}
