package com.coursewaitlist.cli;

import com.coursewaitlist.service.CourseSnapshot;
import com.coursewaitlist.service.CourseWaitlistService;
import com.coursewaitlist.service.Result;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Turns one line of text into a service call and a printable reply. */
public final class CommandProcessor {

    /** Text shown by the {@code help} command. */
    static final String HELP = String.join(System.lineSeparator(),
            "Commands:",
            "  enroll <learnerId>  register for the course",
            "  drop <learnerId>    free a seat (left or completed) or leave the waitlist",
            "  status              show seats and waitlist",
            "  help                show this help",
            "  exit                quit");

    /** Handles the commands. */
    private final CourseWaitlistService service;

    /**
     * Creates a processor.
     *
     * @param service service that handles the commands
     * @throws NullPointerException if the service is null
     */
    public CommandProcessor(CourseWaitlistService service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    /**
     * Runs one command.
     *
     * @param line text as typed, may be null
     * @return the reply, empty for null or blank input
     */
    public String process(String line) {
        if (line == null || line.isBlank()) {
            return "";
        }
        String[] parts = line.strip().split("\\s+");
        return switch (parts[0].toLowerCase(Locale.ROOT)) {
            case "enroll" -> parts.length == 2
                    ? format(service.enroll(parts[1]))
                    : "Usage: enroll <learnerId>";
            case "drop" -> parts.length == 2
                    ? format(service.drop(parts[1]))
                    : "Usage: drop <learnerId>";
            case "status" -> parts.length == 1 ? format(service.snapshot()) : "Usage: status";
            case "help" -> HELP;
            default -> "Unknown command. Type 'help' to list commands.";
        };
    }

    /**
     * Formats a result, adding a line for any promotion.
     *
     * @param result service result
     * @return printable text
     */
    private static String format(Result result) {
        String reply = result.status() + ": " + result.message();
        return reply + result.promoted()
                .map(id -> System.lineSeparator() + "PROMOTED: " + id + " moved from the waitlist to enrolled.")
                .orElse("");
    }

    /**
     * Formats the course state.
     *
     * @param snapshot current state
     * @return printable text
     */
    private static String format(CourseSnapshot snapshot) {
        List<String> waiting = snapshot.waitlist();
        String queue = IntStream.range(0, waiting.size())
                .mapToObj(i -> (i + 1) + ". " + waiting.get(i))
                .collect(Collectors.joining(", "));
        return String.join(System.lineSeparator(),
                "Seats: " + snapshot.capacity() + " | Enrolled: " + snapshot.enrolled().size()
                        + " | Open: " + snapshot.openSeats() + " | Waiting: " + waiting.size(),
                "Enrolled: " + (snapshot.enrolled().isEmpty() ? "(none)" : String.join(", ", snapshot.enrolled())),
                "Waitlist: " + (queue.isEmpty() ? "(none)" : queue));
    }
}
