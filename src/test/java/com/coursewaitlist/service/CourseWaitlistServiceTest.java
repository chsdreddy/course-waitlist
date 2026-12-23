package com.coursewaitlist.service;

import static com.coursewaitlist.service.TestSupport.ids;
import static com.coursewaitlist.service.TestSupport.registry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Business rules of the service: positive, negative, edge and false-positive cases. */
class CourseWaitlistServiceTest {

    /** Small offering used by most tests. */
    private final CourseWaitlistService service = new CourseWaitlistService(registry(40), 2);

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
     * Enrolls and returns the status.
     *
     * @param id learner id
     * @return outcome
     */
    private Status enroll(String id) {
        return service.enroll(id).status();
    }

    /**
     * Seated learners.
     *
     * @return ids holding a seat
     */
    private List<String> enrolled() {
        return service.snapshot().enrolled();
    }

    /**
     * Queue contents.
     *
     * @return ids waiting
     */
    private List<String> waitlist() {
        return service.snapshot().waitlist();
    }

    /** The real 30-seat limit. */
    @Nested
    class ThirtySeats {

        /** Offering with the production capacity. */
        private final CourseWaitlistService full = new CourseWaitlistService(registry(40));

        /** Fills every seat. */
        private void fill() {
            ids(1, 30).forEach(id -> assertEquals(Status.ENROLLED, full.enroll(id).status()));
        }

        /** Seat 30 is given out and learner 31 waits. */
        @Test
        void thirtyFirstLearnerWaits() {
            assertEquals(30, CourseWaitlistService.MAX_SEATS);
            fill();
            assertEquals(Status.WAITLISTED, full.enroll("S31").status());
            assertEquals(ids(1, 30), full.snapshot().enrolled());
            assertEquals(0, full.snapshot().openSeats());
        }

        /** A completed or departed student is replaced by the longest waiting one. */
        @Test
        void droppedStudentIsReplacedByTheLongestWaiting() {
            fill();
            full.enroll("S31");
            full.enroll("S32");
            assertEquals(Optional.of("S31"), full.drop("S7").promoted());
            assertEquals(30, full.snapshot().enrolled().size());
            assertTrue(!full.snapshot().enrolled().contains("S7"));
            assertEquals(List.of("S32"), full.snapshot().waitlist());
        }

        /** Successive completions promote strictly in arrival order. */
        @Test
        void successiveDropsFollowArrivalOrder() {
            fill();
            ids(31, 40).forEach(full::enroll);
            List<String> promoted = ids(1, 10).stream()
                    .map(id -> full.drop(id).promoted().orElseThrow()).toList();
            assertEquals(ids(31, 40), promoted);
        }
    }

    /** Prerequisite and verification. */
    @Nested
    class Eligibility {

        /**
         * 70 and above is accepted.
         *
         * @param id learner with qualifying marks
         */
        @ParameterizedTest
        @ValueSource(strings = {"EDGE", "TOP", "S1"})
        void qualifyingMarksAreAccepted(String id) {
            assertEquals(Status.ENROLLED, enroll(id));
        }

        /**
         * Below 70 is rejected and nothing is stored.
         *
         * @param id learner with low marks
         */
        @ParameterizedTest
        @ValueSource(strings = {"LOW", "ZERO"})
        void lowMarksAreRejected(String id) {
            assertEquals(Status.NOT_ELIGIBLE, enroll(id));
            assertTrue(enrolled().isEmpty());
            assertTrue(waitlist().isEmpty());
        }

        /** An id without verified marks is refused. */
        @Test
        void unknownIdIsNotVerified() {
            assertEquals(Status.NOT_VERIFIED, enroll("S999"));
            assertTrue(enrolled().isEmpty());
        }

        /** Refused learners are never queued, so a later free seat cannot go to them. */
        @Test
        void refusedLearnersAreNeverQueuedOrPromoted() {
            enroll("S1");
            enroll("S2");
            enroll("LOW");
            enroll("S999");
            assertTrue(waitlist().isEmpty());
            assertEquals(Optional.empty(), service.drop("S1").promoted());
            assertEquals(List.of("S2"), enrolled());
        }
    }

    /** Repeated requests. */
    @Nested
    class Duplicates {

        /** A seated learner gets no second record. */
        @Test
        void seatedLearnerIsStoredOnce() {
            enroll("S1");
            assertEquals(Status.ALREADY_ENROLLED, enroll("S1"));
            assertEquals(List.of("S1"), enrolled());
        }

        /** A waiting learner keeps one record and the same position. */
        @Test
        void waitingLearnerKeepsPosition() {
            ids(1, 4).forEach(service::enroll);
            Result again = service.enroll("S3");
            assertEquals(Status.ALREADY_WAITLISTED, again.status());
            assertTrue(again.message().contains("position 1."));
            assertEquals(List.of("S3", "S4"), waitlist());
        }

        /**
         * Case and outer spaces do not create a new identity.
         *
         * @param variant another spelling of S1
         */
        @ParameterizedTest
        @ValueSource(strings = {"s1", " S1 ", "S1\t"})
        void spellingVariantsAreTheSameLearner(String variant) {
            enroll("S1");
            assertEquals(Status.ALREADY_ENROLLED, enroll(variant));
        }

        /** After dropping, a learner may apply again but joins the back. */
        @Test
        void reEnrollingJoinsTheBack() {
            ids(1, 3).forEach(service::enroll);
            service.drop("S1");
            enroll("S4");
            assertEquals(Status.WAITLISTED, enroll("S1"));
            assertEquals(List.of("S4", "S1"), waitlist());
        }
    }

    /** Dropping. */
    @Nested
    class Dropping {

        /** Leaving from the middle of the queue promotes nobody and keeps the order. */
        @Test
        void leavingTheQueueKeepsOrder() {
            ids(1, 5).forEach(service::enroll);
            Result result = service.drop("S4");
            assertEquals(Status.REMOVED_FROM_WAITLIST, result.status());
            assertEquals(Optional.empty(), result.promoted());
            assertEquals(List.of("S3", "S5"), waitlist());
        }

        /** With nobody waiting, the seat stays free. */
        @Test
        void emptyQueueLeavesSeatFree() {
            enroll("S1");
            assertEquals(Optional.empty(), service.drop("S1").promoted());
            assertEquals(2, service.snapshot().openSeats());
        }

        /** A second drop is reported clearly and promotes nobody else. */
        @Test
        void repeatedDropPromotesOnce() {
            ids(1, 4).forEach(service::enroll);
            service.drop("S1");
            CourseSnapshot after = service.snapshot();
            Result again = service.drop("S1");
            assertEquals(Status.NOT_FOUND, again.status());
            assertEquals(Optional.empty(), again.promoted());
            assertEquals(after, service.snapshot());
        }

        /** Dropping from an empty course is harmless. */
        @Test
        void emptyCourseDropIsNotFound() {
            assertEquals(Status.NOT_FOUND, service.drop("S1").status());
        }

        /** The smallest capacity still rotates correctly. */
        @Test
        void singleSeatRotates() {
            CourseWaitlistService single = new CourseWaitlistService(registry(3), 1);
            ids(1, 3).forEach(single::enroll);
            assertEquals(Optional.of("S2"), single.drop("S1").promoted());
            assertEquals(Optional.of("S3"), single.drop("S2").promoted());
            assertEquals(Optional.empty(), single.drop("S3").promoted());
        }
    }

    /** Things that must not succeed. */
    @Nested
    class FalsePositives {

        /**
         * A similar id is a different learner.
         *
         * @param nearMiss id close to S1
         */
        @ParameterizedTest
        @ValueSource(strings = {"S10", "S01", "S1X", "S"})
        void nearMissIdCannotDropAnotherLearner(String nearMiss) {
            enroll("S1");
            assertEquals(Status.NOT_FOUND, service.drop(nearMiss).status());
            assertEquals(List.of("S1"), enrolled());
        }

        /**
         * Malformed ids, including a non-ASCII look-alike, change nothing.
         *
         * @param id bad input
         */
        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"", "   ", "S 1", "S@1", "S1,S2", "ABCDEFGHIJKLMNOPQRSTU", "\u017F1", "S1\u0000"})
        void malformedIdChangesNothing(String id) {
            ids(1, 3).forEach(service::enroll);
            CourseSnapshot before = service.snapshot();
            assertEquals(Status.INVALID_REQUEST, service.enroll(id).status());
            assertEquals(Status.INVALID_REQUEST, service.drop(id).status());
            assertEquals(before, service.snapshot());
        }
    }

    /** Construction and immutability. */
    @Nested
    class Construction {

        /**
         * A course needs at least one seat.
         *
         * @param capacity invalid seat count
         */
        @ParameterizedTest
        @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
        void nonPositiveCapacityIsRejected(int capacity) {
            assertThrows(IllegalArgumentException.class,
                    () -> new CourseWaitlistService(registry(1), capacity));
        }

        /** A missing registry fails immediately. */
        @Test
        void nullRegistryIsRejected() {
            assertThrows(NullPointerException.class, () -> new CourseWaitlistService(null));
        }

        /** A snapshot cannot be edited and does not change later. */
        @Test
        void snapshotIsImmutable() {
            enroll("S1");
            CourseSnapshot view = service.snapshot();
            enroll("S2");
            assertEquals(List.of("S1"), view.enrolled());
            assertThrows(UnsupportedOperationException.class, () -> view.enrolled().clear());
        }
    }
}
