package com.coursewaitlist.cli;

import static com.coursewaitlist.service.TestSupport.ids;
import static com.coursewaitlist.service.TestSupport.registry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.coursewaitlist.service.CourseWaitlistService;
import com.coursewaitlist.service.TestSupport;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Command parsing and replies. */
class CommandProcessorTest {

    /** Service behind the processor. */
    private final CourseWaitlistService service = new CourseWaitlistService(registry(40));

    /** Processor under test. */
    private final CommandProcessor processor = new CommandProcessor(service);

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
     * Blank input gets no reply.
     *
     * @param line blank text
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void blankInputIsIgnored(String line) {
        assertEquals("", processor.process(line));
    }

    /**
     * Wrong argument counts show usage, so a learner cannot type in marks.
     *
     * @param line command with wrong arguments
     */
    @ParameterizedTest
    @ValueSource(strings = {"enroll", "enroll LOW 99", "drop", "drop S1 S2", "status now"})
    void wrongArgumentsShowUsage(String line) {
        assertTrue(processor.process(line).startsWith("Usage:"));
        assertTrue(service.snapshot().enrolled().isEmpty());
    }

    /**
     * Unsupported and removed commands are refused.
     *
     * @param line unsupported command
     */
    @ParameterizedTest
    @ValueSource(strings = {"register S1", "correct-score S1 80", "enrol S1", "\u0000\u0001"})
    void unsupportedCommandsAreRefused(String line) {
        assertTrue(processor.process(line).startsWith("Unknown command"));
    }

    /** Commands ignore case. */
    @Test
    void commandsAreCaseInsensitive() {
        assertTrue(processor.process("ENROLL s1").startsWith("ENROLLED"));
        assertEquals(CommandProcessor.HELP, processor.process("Help"));
    }

    /** A promotion is announced only when somebody was waiting. */
    @Test
    void noPromotionIsAnnouncedWhenNobodyWaits() {
        processor.process("enroll S1");
        String reply = processor.process("drop S1");
        assertTrue(reply.startsWith("DROPPED"));
        assertFalse(reply.contains("PROMOTED"));
    }

    /** Status shows the counts and the queue. */
    @Test
    void statusShowsCountsAndQueue() {
        assertTrue(processor.process("status").contains("Waitlist: (none)"));
        ids(1, 32).forEach(service::enroll);
        String status = processor.process("status");
        assertTrue(status.contains("Seats: 30 | Enrolled: 30 | Open: 0 | Waiting: 2"));
        assertTrue(status.contains("Waitlist: 1. S31, 2. S32"));
        assertTrue(processor.process("drop S5").contains("PROMOTED: S31"));
    }

    /** A missing service fails immediately. */
    @Test
    void nullServiceIsRejected() {
        assertThrows(NullPointerException.class, () -> new CommandProcessor(null));
    }
}
