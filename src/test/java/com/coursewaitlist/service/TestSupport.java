package com.coursewaitlist.service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.IntStream;

/** Fixtures shared by the tests. */
public final class TestSupport {

    /** The service logger, held strongly so its settings are not lost. */
    public static final Logger SERVICE_LOG = Logger.getLogger(CourseWaitlistService.class.getName());

    /** Not instantiable. */
    private TestSupport() {
    }

    /** Turns service logging off to keep test output readable. */
    public static void quietLogs() {
        SERVICE_LOG.setLevel(Level.OFF);
    }

    /** Restores the default logging level. */
    public static void restoreLogs() {
        SERVICE_LOG.setLevel(null);
    }

    /**
     * Registry with S1..Sn at 85, plus EDGE (70), TOP (100), LOW (69.99) and ZERO (0).
     *
     * @param eligible number of numbered learners
     * @return the registry
     */
    public static MarksRegistry registry(int eligible) {
        Map<String, Learner> records = new HashMap<>();
        IntStream.rangeClosed(1, eligible).forEach(i -> add(records, "S" + i, "85"));
        add(records, "EDGE", "70");
        add(records, "TOP", "100");
        add(records, "LOW", "69.99");
        add(records, "ZERO", "0");
        return id -> Optional.ofNullable(records.get(id));
    }

    /**
     * Ids S{from} to S{to}, inclusive.
     *
     * @param from first number
     * @param to   last number
     * @return the ids in order
     */
    public static List<String> ids(int from, int to) {
        return IntStream.rangeClosed(from, to).mapToObj(i -> "S" + i).toList();
    }

    /**
     * Adds one record.
     *
     * @param records    target map
     * @param id         learner id
     * @param percentage marks
     */
    private static void add(Map<String, Learner> records, String id, String percentage) {
        records.put(id, new Learner(id, new BigDecimal(percentage)));
    }
}
