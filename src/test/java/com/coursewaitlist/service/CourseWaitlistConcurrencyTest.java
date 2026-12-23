package com.coursewaitlist.service;

import static com.coursewaitlist.service.TestSupport.ids;
import static com.coursewaitlist.service.TestSupport.registry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Concurrency scenarios. The "waits" tests are deterministic proof that a request in progress
 * blocks others. The race tests are stress checks and cannot prove the absence of races.
 */
@Timeout(30)
class CourseWaitlistConcurrencyTest {

    /** Worker threads. */
    private static final int THREADS = 32;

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
     * Releases all requests at once and collects the results.
     *
     * @param requests number of requests
     * @param request  work for request i
     * @param <T>      result type
     * @return results in request order
     * @throws Exception if any request fails
     */
    private static <T> List<T> runTogether(int requests, IntFunction<T> request) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                int n = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    return request.apply(n);
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(10, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    /**
     * Pauses one enrollment inside the registry lookup and checks another request waits.
     *
     * @param other the second request
     * @throws Exception if a request fails
     */
    private static void assertWaitsForRequestInProgress(Consumer<CourseWaitlistService> other)
            throws Exception {
        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch otherStarted = new CountDownLatch(1);
        MarksRegistry records = registry(5);
        CourseWaitlistService service = new CourseWaitlistService(id -> {
            if (id.equals("S1")) {
                inside.countDown();
                awaitQuietly(release);
            }
            return records.find(id);
        }, 2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = pool.submit(() -> service.enroll("S1"));
            assertTrue(inside.await(5, TimeUnit.SECONDS));
            Future<?> second = pool.submit(() -> {
                otherStarted.countDown();
                other.accept(service);
            });
            assertTrue(otherStarted.await(5, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class, () -> second.get(300, TimeUnit.MILLISECONDS));
            release.countDown();
            first.get(5, TimeUnit.SECONDS);
            second.get(5, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            throw new AssertionError(e);
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    /**
     * Waits for a latch inside a callback that cannot throw checked exceptions.
     *
     * @param latch latch to wait for
     */
    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * A second enrollment waits.
     *
     * @throws Exception on failure
     */
    @Test
    void enrollWaits() throws Exception {
        assertWaitsForRequestInProgress(service -> service.enroll("S2"));
    }

    /**
     * A drop waits.
     *
     * @throws Exception on failure
     */
    @Test
    void dropWaits() throws Exception {
        assertWaitsForRequestInProgress(service -> service.drop("S2"));
    }

    /**
     * A status read waits, so it never sees half an update.
     *
     * @throws Exception on failure
     */
    @Test
    void snapshotWaits() throws Exception {
        assertWaitsForRequestInProgress(CourseWaitlistService::snapshot);
    }

    /**
     * 100 learners race for 30 seats.
     *
     * @throws Exception on failure
     */
    @RepeatedTest(20)
    void thirtySeatsAreNeverExceeded() throws Exception {
        CourseWaitlistService service = new CourseWaitlistService(registry(100));
        runTogether(100, i -> service.enroll("S" + (i + 1)));
        assertEquals(30, service.snapshot().enrolled().size());
        assertEquals(70, service.snapshot().waitlist().size());
    }

    /**
     * One learner submitting many times gets one seat.
     *
     * @throws Exception on failure
     */
    @RepeatedTest(20)
    void duplicateRequestsGetOneSeat() throws Exception {
        CourseWaitlistService service = new CourseWaitlistService(registry(1), 5);
        List<Result> results = runTogether(THREADS, i -> service.enroll("S1"));
        assertEquals(1, results.stream().filter(r -> r.status() == Status.ENROLLED).count());
        assertEquals(List.of("S1"), service.snapshot().enrolled());
    }

    /**
     * One learner submitting many times gets one queue place.
     *
     * @throws Exception on failure
     */
    @RepeatedTest(20)
    void duplicateRequestsGetOneQueuePlace() throws Exception {
        CourseWaitlistService service = new CourseWaitlistService(registry(2), 1);
        service.enroll("S1");
        runTogether(THREADS, i -> service.enroll("S2"));
        assertEquals(List.of("S2"), service.snapshot().waitlist());
    }

    /**
     * Simultaneous drops of one learner promote once.
     *
     * @throws Exception on failure
     */
    @RepeatedTest(20)
    void sameDropPromotesOnce() throws Exception {
        CourseWaitlistService service = new CourseWaitlistService(registry(3), 1);
        ids(1, 3).forEach(service::enroll);
        List<Result> results = runTogether(THREADS, i -> service.drop("S1"));
        assertEquals(1, results.stream().filter(r -> r.promoted().isPresent()).count());
        assertEquals(List.of("S2"), service.snapshot().enrolled());
        assertEquals(List.of("S3"), service.snapshot().waitlist());
    }

    /**
     * Simultaneous drops of different learners promote the first in the queue.
     *
     * @throws Exception on failure
     */
    @RepeatedTest(20)
    void parallelDropsPromoteTheQueueHead() throws Exception {
        CourseWaitlistService service = new CourseWaitlistService(registry(15), 5);
        ids(1, 15).forEach(service::enroll);
        runTogether(5, i -> service.drop("S" + (i + 1)));
        assertEquals(new HashSet<>(ids(6, 10)), new HashSet<>(service.snapshot().enrolled()));
        assertEquals(ids(11, 15), service.snapshot().waitlist());
    }

    /**
     * Enrolls, drops and reads together; every observed state must be consistent.
     *
     * @throws Exception on failure
     */
    @RepeatedTest(20)
    void mixedTrafficStaysConsistent() throws Exception {
        CourseWaitlistService service = new CourseWaitlistService(registry(30), 5);
        ids(1, 20).forEach(service::enroll);
        List<CourseSnapshot> seen = runTogether(30, i -> {
            if (i < 10) {
                service.drop("S" + (i + 1));
            } else if (i < 20) {
                service.enroll("S" + (i + 11));
            }
            return service.snapshot();
        });
        for (CourseSnapshot state : seen) {
            Set<String> unique = new HashSet<>(state.enrolled());
            unique.addAll(state.waitlist());
            assertEquals(state.enrolled().size() + state.waitlist().size(), unique.size());
            assertEquals(5, state.enrolled().size());
        }
        assertEquals(15, service.snapshot().waitlist().size());
        assertTrue(IntStream.rangeClosed(1, 10)
                .noneMatch(i -> service.snapshot().enrolled().contains("S" + i)));
    }
}
