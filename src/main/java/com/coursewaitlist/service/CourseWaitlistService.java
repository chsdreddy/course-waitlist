package com.coursewaitlist.service;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Enrollment, drop and FIFO waitlist promotion for one course offering, held in memory.
 *
 * <p>After every public call: seats used never exceed capacity; an id is in at most one of
 * enrolled or waitlist; and no seat is free while anyone is waiting. Only eligible learners
 * are ever stored. Bad input, including null, returns {@link Status#INVALID_REQUEST}.
 * Public methods are synchronized, so each request is atomic within one JVM.
 */
public final class CourseWaitlistService {

    /** Number of seats in the offering. */
    public static final int MAX_SEATS = 30;

    /** Records every outcome and promotion. */
    private static final Logger LOG = Logger.getLogger(CourseWaitlistService.class.getName());

    /** Source of verified marks. */
    private final MarksRegistry registry;
    /** Number of seats. */
    private final int capacity;
    /** Ids holding a seat, in the order seated. */
    private final Set<String> enrolled = new LinkedHashSet<>();
    /** FIFO queue: insertion-ordered and free of duplicates. */
    private final Set<String> waitlist = new LinkedHashSet<>();

    /**
     * Creates an offering with {@link #MAX_SEATS} seats.
     *
     * @param registry source of verified marks
     */
    public CourseWaitlistService(MarksRegistry registry) {
        this(registry, MAX_SEATS);
    }

    /**
     * Creates an offering with a chosen number of seats. Intended for tests.
     *
     * @param registry source of verified marks
     * @param capacity number of seats, at least 1
     * @throws NullPointerException     if the registry is null
     * @throws IllegalArgumentException if the capacity is below 1
     */
    CourseWaitlistService(MarksRegistry registry, int capacity) {
        this.registry = Objects.requireNonNull(registry, "registry");
        if (capacity < 1) {
            throw new IllegalArgumentException("Capacity must be at least 1, was " + capacity);
        }
        this.capacity = capacity;
    }

    /**
     * Gives an eligible learner a seat, or a place at the back of the waitlist if full.
     * A repeated request changes nothing.
     *
     * @param learnerId id as typed, may be null
     * @return the outcome
     */
    public synchronized Result enroll(String learnerId) {
        Optional<String> normalized = Learner.normalizeId(learnerId);
        if (normalized.isEmpty()) {
            return invalidId();
        }
        String id = normalized.get();
        if (enrolled.contains(id)) {
            return report(Status.ALREADY_ENROLLED, id + " is already enrolled.");
        }
        if (waitlist.contains(id)) {
            return report(Status.ALREADY_WAITLISTED,
                    id + " is already on the waitlist at position " + positionOf(id) + ".");
        }
        Optional<Learner> record = registry.find(id);
        if (record.isEmpty()) {
            return report(Status.NOT_VERIFIED, "No verified marks found for " + id + ".");
        }
        if (!record.get().meetsPrerequisite()) {
            return report(Status.NOT_ELIGIBLE, id + " is not eligible: at least "
                    + Learner.MINIMUM_PERCENTAGE + "% is required.");
        }
        if (enrolled.size() < capacity) {
            enrolled.add(id);
            return report(Status.ENROLLED, id + " is enrolled.");
        }
        waitlist.add(id);
        return report(Status.WAITLISTED, "Course is full. " + id
                + " joined the waitlist at position " + waitlist.size() + ".");
    }

    /**
     * Releases a seat (the learner left or completed the course) and promotes the longest
     * waiting learner. A waitlisted learner is simply removed from the queue.
     *
     * @param learnerId id as typed, may be null
     * @return the outcome, including any promoted learner
     */
    public synchronized Result drop(String learnerId) {
        Optional<String> normalized = Learner.normalizeId(learnerId);
        if (normalized.isEmpty()) {
            return invalidId();
        }
        String id = normalized.get();
        if (enrolled.remove(id)) {
            Result dropped = report(Status.DROPPED, id + " was dropped.");
            return new Result(dropped.status(), dropped.message(), promoteLongestWaiting());
        }
        if (waitlist.remove(id)) {
            return report(Status.REMOVED_FROM_WAITLIST, id + " was removed from the waitlist.");
        }
        return report(Status.NOT_FOUND, id + " is not enrolled or waitlisted. Nothing changed.");
    }

    /**
     * Returns the current state.
     *
     * @return an immutable copy
     */
    public synchronized CourseSnapshot snapshot() {
        return new CourseSnapshot(capacity, List.copyOf(enrolled), List.copyOf(waitlist));
    }

    /**
     * Moves the head of the queue into a free seat.
     *
     * @return the promoted id, or null if there was no seat or nobody waiting
     */
    private String promoteLongestWaiting() {
        if (enrolled.size() >= capacity || waitlist.isEmpty()) {
            return null;
        }
        Iterator<String> queue = waitlist.iterator();
        String head = queue.next();
        queue.remove();
        enrolled.add(head);
        LOG.info(() -> "PROMOTED " + head + " moved from the waitlist to enrolled.");
        return head;
    }

    /**
     * Finds a learner's place in the queue.
     *
     * @param id waitlisted id
     * @return position starting at 1
     */
    private int positionOf(String id) {
        return new ArrayList<>(waitlist).indexOf(id) + 1;
    }

    /**
     * Rejects a malformed id without echoing it, so input cannot forge log lines.
     *
     * @return the rejection
     */
    private static Result invalidId() {
        return report(Status.INVALID_REQUEST,
                "Learner id must be 1-20 characters: letters, digits, '-' or '_'.");
    }

    /**
     * Logs an outcome and wraps it as a result.
     *
     * @param status  outcome
     * @param message explanation, containing only validated ids
     * @return a result with no promotion
     */
    private static Result report(Status status, String message) {
        LOG.log(Level.INFO, () -> status + " " + message);
        return new Result(status, message, null);
    }
}
