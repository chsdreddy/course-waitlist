package com.coursewaitlist.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.coursewaitlist.service.TestSupport;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Start-up, shutdown and failure handling. */
class MainTest {

    /** Scratch directory. */
    @TempDir
    Path dir;

    /** Captured replies. */
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();

    /** Captured problems. */
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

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
     * Runs the program.
     *
     * @param in   command input
     * @param args program arguments
     * @return exit code
     */
    private int run(InputStream in, String... args) {
        return Main.run(args, in, new PrintStream(out, true), new PrintStream(err, true));
    }

    /**
     * Wraps text as input.
     *
     * @param text commands
     * @return the stream
     */
    private static InputStream input(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Creates a marks file.
     *
     * @param content file content
     * @return its path as text
     * @throws IOException on I/O failure
     */
    private String marks(String content) throws IOException {
        return Files.writeString(dir.resolve("marks.csv"), content).toString();
    }

    /** Missing, extra, null or blank arguments show usage. */
    @Test
    void badArgumentsExitWithTwo() {
        assertEquals(2, run(input("")));
        assertEquals(2, run(input(""), (String[]) null));
        assertEquals(2, run(input(""), (String) null));
        assertEquals(2, run(input(""), " "));
        assertEquals(2, run(input(""), "a", "b"));
        assertTrue(err.toString().startsWith("Usage:"));
    }

    /**
     * Marks file problems are explained without a stack trace.
     *
     * @throws IOException on I/O failure
     */
    @Test
    void marksFileProblemsExitWithOne() throws IOException {
        assertEquals(1, run(input(""), dir.resolve("none.csv").toString()));
        assertEquals(1, run(input(""), marks("S1,200\n")));
        assertEquals(1, run(input(""), dir.toString()));
        assertEquals(1, run(input(""), "bad\u0000path"));
        Path binary = Files.write(dir.resolve("bin.csv"), new byte[] {(byte) 0xFF});
        assertEquals(1, run(input(""), binary.toString()));
        assertTrue(err.toString().contains("file not found"));
        assertTrue(err.toString().contains("Invalid marks file: line 1"));
        assertTrue(err.toString().contains("not valid UTF-8"));
        assertFalse(err.toString().contains("\tat "));
    }

    /**
     * End of input ends the session cleanly, and a byte-order mark is ignored.
     *
     * @throws IOException on I/O failure
     */
    @Test
    void endOfInputExitsCleanly() throws IOException {
        assertEquals(0, run(input("\uFEFFenroll S1\n"), marks("S1,80\n")));
        assertTrue(out.toString().contains("(30 seats)"));
        assertTrue(out.toString().contains("ENROLLED"));
        assertTrue(out.toString().contains("Goodbye."));
    }

    /**
     * Nothing is processed after exit or quit.
     *
     * @throws IOException on I/O failure
     */
    @Test
    void exitAndQuitStopProcessing() throws IOException {
        String file = marks("S1,80\n");
        assertEquals(0, run(input("EXIT\nenroll S1\n"), file));
        assertEquals(0, run(input(" quit \nenroll S1\n"), file));
        assertFalse(out.toString().contains("ENROLLED"));
    }

    /**
     * A broken input stream is reported.
     *
     * @throws IOException on I/O failure
     */
    @Test
    void brokenInputExitsWithOne() throws IOException {
        InputStream broken = new InputStream() {
            /** Always fails. */
            @Override
            public int read() throws IOException {
                throw new IOException("stream closed");
            }
        };
        assertEquals(1, run(broken, marks("S1,80\n")));
        assertTrue(err.toString().contains("Could not read input"));
    }
}
