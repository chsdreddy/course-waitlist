package com.coursewaitlist.cli;

import com.coursewaitlist.service.CourseWaitlistService;
import com.coursewaitlist.service.CsvMarksRegistry;
import com.coursewaitlist.service.MarksRegistry;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

/** Command-line entry point. State lives in memory and is lost on exit. */
public final class Main {

    /** System property that sets the log line layout. */
    private static final String LOG_FORMAT_PROPERTY = "java.util.logging.SimpleFormatter.format";

    /** Not instantiable. */
    private Main() {
    }

    /**
     * Starts the program with one-line log records and exits with the status of {@link #run}.
     *
     * @param args the path of the verified marks file
     */
    public static void main(String[] args) {
        if (System.getProperty(LOG_FORMAT_PROPERTY) == null) {
            System.setProperty(LOG_FORMAT_PROPERTY, "[%1$tF %1$tT] %4$s %5$s%n");
        }
        System.exit(run(args, System.in, System.out, System.err));
    }

    /**
     * Loads the marks file, then processes commands until {@code exit} or end of input.
     *
     * @param args program arguments, may be null
     * @param in   command input
     * @param out  replies
     * @param err  problems
     * @return 0 on success, 1 if a file or the input cannot be used, 2 for bad arguments
     */
    static int run(String[] args, InputStream in, PrintStream out, PrintStream err) {
        if (args == null || args.length != 1 || args[0] == null || args[0].isBlank()) {
            err.println("Usage: java -jar course-waitlist.jar <verified-marks.csv>");
            return 2;
        }
        MarksRegistry registry;
        try {
            registry = CsvMarksRegistry.load(Path.of(args[0]));
        } catch (NoSuchFileException e) {
            err.println("Cannot read marks file: file not found.");
            return 1;
        } catch (CharacterCodingException e) {
            err.println("Cannot read marks file: it is not valid UTF-8.");
            return 1;
        } catch (IOException | InvalidPathException e) {
            err.println("Cannot read marks file: " + e.getMessage());
            return 1;
        } catch (IllegalArgumentException e) {
            err.println("Invalid marks file: " + e.getMessage());
            return 1;
        }
        return converse(new CommandProcessor(new CourseWaitlistService(registry)), in, out, err);
    }

    /**
     * Reads and handles commands.
     *
     * @param processor command handler
     * @param in        command input
     * @param out       replies
     * @param err       problems
     * @return 0 on a normal end, 1 if the input cannot be read
     */
    private static int converse(CommandProcessor processor, InputStream in, PrintStream out, PrintStream err) {
        out.println("Java course waitlist (" + CourseWaitlistService.MAX_SEATS
                + " seats). Type 'help' for commands.");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                if (firstLine) {
                    line = line.replaceFirst("^\uFEFF", "");
                    firstLine = false;
                }
                String command = line.strip();
                if (command.equalsIgnoreCase("exit") || command.equalsIgnoreCase("quit")) {
                    break;
                }
                handle(processor, line, out, err);
            }
        } catch (IOException e) {
            err.println("Could not read input: " + e.getMessage());
            return 1;
        }
        out.println("Goodbye.");
        return 0;
    }

    /**
     * Runs one command. An unexpected failure is reported and the session continues.
     *
     * @param processor command handler
     * @param line      command text
     * @param out       replies
     * @param err       problems
     */
    private static void handle(CommandProcessor processor, String line, PrintStream out, PrintStream err) {
        try {
            String reply = processor.process(line);
            if (!reply.isEmpty()) {
                out.println(reply);
            }
        } catch (RuntimeException e) {
            err.println("Unexpected error while processing the command: " + e);
        }
    }
}
