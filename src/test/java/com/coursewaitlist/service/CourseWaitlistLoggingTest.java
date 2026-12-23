package com.coursewaitlist.service;

import static com.coursewaitlist.service.TestSupport.SERVICE_LOG;
import static com.coursewaitlist.service.TestSupport.registry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The log as a record of what happened. */
class CourseWaitlistLoggingTest {

    /** Captured messages. */
    private final List<String> messages = new ArrayList<>();

    /** Collects log records. */
    private final Handler capture = new Handler() {
        /** {@inheritDoc} */
        @Override
        public void publish(LogRecord record) {
            messages.add(record.getMessage());
        }

        /** Nothing is buffered. */
        @Override
        public void flush() {
        }

        /** Nothing to release. */
        @Override
        public void close() {
        }
    };

    /** Offering with one seat. */
    private final CourseWaitlistService service = new CourseWaitlistService(registry(3), 1);

    /** Starts capturing. */
    @BeforeEach
    void attach() {
        SERVICE_LOG.setLevel(Level.INFO);
        SERVICE_LOG.setUseParentHandlers(false);
        SERVICE_LOG.addHandler(capture);
    }

    /** Stops capturing. */
    @AfterEach
    void detach() {
        SERVICE_LOG.removeHandler(capture);
        SERVICE_LOG.setUseParentHandlers(true);
        SERVICE_LOG.setLevel(null);
    }

    /**
     * Event names.
     *
     * @return the first word of each message
     */
    private List<String> events() {
        return messages.stream().map(m -> m.split(" ")[0]).toList();
    }

    /** Seats, queue places, drops and promotions are logged in order. */
    @Test
    void stateChangesAreLoggedInOrder() {
        service.enroll("S1");
        service.enroll("S2");
        service.drop("S1");
        assertEquals(List.of("ENROLLED", "WAITLISTED", "DROPPED", "PROMOTED"), events());
    }

    /** Refused requests never look like successes. */
    @Test
    void refusalsLogNoSuccess() {
        service.enroll("LOW");
        service.enroll("GHOST");
        service.drop("S1");
        assertEquals(List.of("NOT_ELIGIBLE", "NOT_VERIFIED", "NOT_FOUND"), events());
    }

    /** Hostile input cannot forge a log line. */
    @Test
    void malformedInputIsNotEchoed() {
        service.enroll("x\nENROLLED FAKE");
        assertEquals(List.of("INVALID_REQUEST"), events());
        assertFalse(messages.get(0).contains("FAKE"));
    }
}
