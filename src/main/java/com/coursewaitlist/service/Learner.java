package com.coursewaitlist.service;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A verified 12th standard / Intermediate record. It is immutable, so marks cannot change.
 *
 * @param id         learner id, stored in upper case
 * @param percentage marks from 0 to 100 with at most two decimals
 */
public record Learner(String id, BigDecimal percentage) {

    /** Lowest percentage that satisfies the course prerequisite. */
    public static final BigDecimal MINIMUM_PERCENTAGE = new BigDecimal("70");

    private static final BigDecimal MAXIMUM_PERCENTAGE = new BigDecimal("100");
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,20}");

    /**
     * Validates and normalises the record.
     *
     * @throws NullPointerException     if a component is null
     * @throws IllegalArgumentException if the id or percentage is invalid
     */
    public Learner {
        Objects.requireNonNull(percentage, "percentage");
        id = normalizeId(Objects.requireNonNull(id, "id"))
                .orElseThrow(() -> new IllegalArgumentException("invalid learner id"));
        if (percentage.signum() < 0 || percentage.compareTo(MAXIMUM_PERCENTAGE) > 0
                || percentage.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("percentage must be 0-100 with at most 2 decimals");
        }
    }

    /**
     * Converts text to a canonical id. The text is validated before it is upper-cased,
     * because some non-ASCII letters upper-case into ASCII letters.
     *
     * @param raw text to convert, may be null
     * @return the canonical id, or empty if the text is not a valid id
     */
    public static Optional<String> normalizeId(String raw) {
        return Optional.ofNullable(raw)
                .map(String::strip)
                .filter(ID.asMatchPredicate())
                .map(id -> id.toUpperCase(Locale.ROOT));
    }

    /**
     * Checks the course prerequisite.
     *
     * @return true if the percentage is at least {@link #MINIMUM_PERCENTAGE}
     */
    public boolean meetsPrerequisite() {
        return percentage.compareTo(MINIMUM_PERCENTAGE) >= 0;
    }
}
