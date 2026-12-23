package com.coursewaitlist.service;

import java.util.List;

/**
 * Immutable, consistent view of the offering.
 *
 * @param capacity maximum number of seats
 * @param enrolled ids holding a seat
 * @param waitlist ids waiting, longest waiting first
 */
public record CourseSnapshot(int capacity, List<String> enrolled, List<String> waitlist) {

    /** Takes defensive copies of both lists. */
    public CourseSnapshot {
        enrolled = List.copyOf(enrolled);
        waitlist = List.copyOf(waitlist);
    }

    /**
     * Seats still free.
     *
     * @return capacity minus enrolled learners
     */
    public int openSeats() {
        return capacity - enrolled.size();
    }
}
