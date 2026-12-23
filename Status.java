package com.coursewaitlist.service;

/** Outcome of a service request. */
public enum Status {
    /** The learner got a seat. */
    ENROLLED,
    /** The course is full and the learner joined the queue. */
    WAITLISTED,
    /** The learner already has a seat. */
    ALREADY_ENROLLED,
    /** The learner is already in the queue. */
    ALREADY_WAITLISTED,
    /** The verified marks are below the prerequisite. */
    NOT_ELIGIBLE,
    /** There are no verified marks for this id. */
    NOT_VERIFIED,
    /** A seat was released. */
    DROPPED,
    /** The learner left the queue. */
    REMOVED_FROM_WAITLIST,
    /** The learner has neither a seat nor a place in the queue. */
    NOT_FOUND,
    /** The request was malformed. */
    INVALID_REQUEST
}
