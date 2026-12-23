package com.coursewaitlist.service;

import java.util.Optional;

/** Trusted source of marks. Learners never supply their own percentage. */
@FunctionalInterface
public interface MarksRegistry {

    /**
     * Looks up a verified record.
     *
     * @param learnerId canonical (upper-case) learner id
     * @return the record, or empty if there is none; never null
     */
    Optional<Learner> find(String learnerId);
}
