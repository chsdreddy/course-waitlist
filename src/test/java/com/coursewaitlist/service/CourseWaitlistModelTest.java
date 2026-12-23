package com.coursewaitlist.service;

import static com.coursewaitlist.service.TestSupport.registry;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Compares the service with a simple list and queue over reproducible random requests. */
class CourseWaitlistModelTest {

    /** Silences logging. */
    @BeforeAll
    static void quiet() {
        TestSupport.quietLogs();
    }

    /** Restores logging. */
    @AfterAll
    static void restore() {
        TestSupport.restoreLogs();
    }

    /**
     * State must match the model after every request.
     *
     * @param seed random seed
     */
    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 42, 2026})
    void matchesReferenceModel(long seed) {
        Random random = new Random(seed);
        CourseWaitlistService service = new CourseWaitlistService(registry(8), 3);
        List<String> seats = new ArrayList<>();
        Deque<String> queue = new ArrayDeque<>();
        String[] ids = {"S1", "S2", "S3", "S4", "S5", "S6", "S7", "S8", "LOW", "GHOST"};

        for (int step = 0; step < 5_000; step++) {
            String id = ids[random.nextInt(ids.length)];
            if (random.nextBoolean()) {
                service.enroll(id);
                if (id.startsWith("S") && !seats.contains(id) && !queue.contains(id)) {
                    (seats.size() < 3 ? seats : queue).add(id);
                }
            } else {
                service.drop(id);
                if (!seats.remove(id)) {
                    queue.remove(id);
                } else if (!queue.isEmpty()) {
                    seats.add(queue.poll());
                }
            }
            CourseSnapshot state = service.snapshot();
            String context = "seed " + seed + ", step " + step;
            assertEquals(seats, state.enrolled(), context);
            assertEquals(List.copyOf(queue), state.waitlist(), context);
        }
    }
}
