package com.coursewaitlist.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Marks registry read once from a UTF-8 file with one {@code learnerId,percentage} row per line.
 * A header row and blank lines are allowed. Any bad row rejects the whole file.
 */
public final class CsvMarksRegistry implements MarksRegistry {

    /** Optional first row of the file. */
    private static final Pattern HEADER = Pattern.compile("(?i)learnerId\\s*,\\s*percentage");
    /** Plain decimal: no sign, exponent or percent symbol. */
    private static final Pattern PERCENTAGE = Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");

    /** Records keyed by canonical id. */
    private final Map<String, Learner> records;

    /**
     * Creates a registry over already validated records.
     *
     * @param records records keyed by canonical id
     */
    private CsvMarksRegistry(Map<String, Learner> records) {
        this.records = Map.copyOf(records);
    }

    /**
     * Loads and validates a marks file.
     *
     * @param file file to read
     * @return the loaded registry
     * @throws IOException              if the file cannot be read as UTF-8 text
     * @throws IllegalArgumentException if the file has no records, a bad row or a repeated id;
     *                                  the message gives the line number but not the row content
     * @throws NullPointerException     if the file is null
     */
    public static CsvMarksRegistry load(Path file) throws IOException {
        Objects.requireNonNull(file, "file");
        Map<String, Learner> records = new HashMap<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            int number = 0;
            boolean firstRow = true;
            while ((line = reader.readLine()) != null) {
                number++;
                String row = (number == 1 ? line.replaceFirst("^\uFEFF", "") : line).strip();
                if (row.isEmpty()) {
                    continue;
                }
                if (!(firstRow && HEADER.matcher(row).matches())) {
                    Learner learner = parse(row, number);
                    if (records.put(learner.id(), learner) != null) {
                        throw new IllegalArgumentException("line " + number + ": repeated learner id");
                    }
                }
                firstRow = false;
            }
        }
        if (records.isEmpty()) {
            throw new IllegalArgumentException("the file has no records");
        }
        return new CsvMarksRegistry(records);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Learner> find(String learnerId) {
        return Optional.ofNullable(learnerId).map(records::get);
    }

    /**
     * Parses one data row.
     *
     * @param row    non-blank row
     * @param number line number used in error messages
     * @return the parsed record
     * @throws IllegalArgumentException if the row is invalid
     */
    private static Learner parse(String row, int number) {
        String[] columns = row.split(",", -1);
        if (columns.length != 2 || !PERCENTAGE.matcher(columns[1].strip()).matches()) {
            throw new IllegalArgumentException("line " + number + ": expected learnerId,percentage");
        }
        try {
            return new Learner(columns[0], new BigDecimal(columns[1].strip()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("line " + number + ": " + e.getMessage(), e);
        }
    }
}
