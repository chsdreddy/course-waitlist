package com.coursewaitlist.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Loading the verified marks file. */
class CsvMarksRegistryTest {

    /** Scratch directory. */
    @TempDir
    Path dir;

    /**
     * Writes and loads a file.
     *
     * @param content file content
     * @return the registry
     * @throws IOException on I/O failure
     */
    private CsvMarksRegistry load(String content) throws IOException {
        return CsvMarksRegistry.load(Files.writeString(dir.resolve("marks.csv"), content));
    }

    /**
     * Header, byte-order mark, Windows line ends, blank lines and spaces are accepted.
     *
     * @throws IOException on I/O failure
     */
    @Test
    void toleratesCommonFileVariations() throws IOException {
        CsvMarksRegistry registry = load("\uFEFFlearnerId, Percentage\r\n\r\n s1 , 85.5 \r\nS2,70\r\n");
        assertEquals("85.5", registry.find("S1").orElseThrow().percentage().toPlainString());
        assertTrue(registry.find("S2").isPresent());
    }

    /**
     * The header is optional, and unknown or null lookups are empty.
     *
     * @throws IOException on I/O failure
     */
    @Test
    void unknownAndNullLookupsAreEmpty() throws IOException {
        CsvMarksRegistry registry = load("S1,80\n");
        assertTrue(registry.find("S1").isPresent());
        assertTrue(registry.find("S2").isEmpty());
        assertTrue(registry.find(null).isEmpty());
    }

    /**
     * Any bad row rejects the file.
     *
     * @param row invalid row
     */
    @ParameterizedTest
    @ValueSource(strings = {"S1", "S1,85,x", "S1,", ",85", "S1,abc", "S1,101", "S1,-1",
            "S1,70.001", "S1,85%", "S1,1e2", "S 1,80"})
    void badRowIsRejectedWithItsLineNumber(String row) {
        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> load("S9,90\n" + row + "\n"));
        assertTrue(error.getMessage().startsWith("line 2:"), error.getMessage());
    }

    /** Ids that differ only in case are duplicates, and a late header is a bad row. */
    @Test
    void duplicatesAndLateHeaderAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> load("S1,80\ns1,90\n"));
        assertThrows(IllegalArgumentException.class, () -> load("S1,80\nlearnerId,percentage\n"));
    }

    /**
     * A file without records is a configuration mistake.
     *
     * @param content file without data rows
     */
    @ParameterizedTest
    @ValueSource(strings = {"", "\n\n", "learnerId,percentage\n"})
    void fileWithoutRecordsIsRejected(String content) {
        assertThrows(IllegalArgumentException.class, () -> load(content));
    }

    /** Error text does not leak the row. */
    @Test
    void errorMessageHidesRowContent() {
        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> load("PRIVATE,999\n"));
        assertFalse(error.getMessage().contains("PRIVATE"));
        assertFalse(error.getMessage().contains("999"));
    }

    /**
     * File system and encoding failures surface as I/O errors.
     *
     * @throws IOException on I/O failure
     */
    @Test
    void unreadableFilesAreReported() throws IOException {
        Path binary = Files.write(dir.resolve("bad.csv"), new byte[] {(byte) 0xFF, (byte) 0xFE, 0x41});
        assertThrows(CharacterCodingException.class, () -> CsvMarksRegistry.load(binary));
        assertThrows(NoSuchFileException.class, () -> CsvMarksRegistry.load(dir.resolve("none.csv")));
        assertThrows(IOException.class, () -> CsvMarksRegistry.load(dir));
        assertThrows(NullPointerException.class, () -> CsvMarksRegistry.load(null));
    }
}
