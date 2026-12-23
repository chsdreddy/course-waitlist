package com.coursewaitlist.service;

import java.util.Optional;

/**
 * Result of a service request.
 *
 * @param status            outcome
 * @param message           human-readable explanation
 * @param promotedLearnerId learner promoted as a side effect, or null if none
 */
public record Result(Status status, String message, String promotedLearnerId) {

    /**
     * The learner who moved from the waitlist into a seat, if any.
     *
     * @return the promoted learner id, or empty
     */
    public Optional<String> promoted() {
        return Optional.ofNullable(promotedLearnerId);
    }
}
