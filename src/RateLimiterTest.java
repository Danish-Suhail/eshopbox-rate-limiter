import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

public class RateLimiterTest {

    public static void main(String[] args) throws Exception {
        testSlidingWindow();
        testInvalidLimit();
        testConcurrentRequests();
        System.out.println("All tests passed!");
    }

    private static void testSlidingWindow() {
        AtomicLong clock = new AtomicLong(900_000_000L);
        RateLimiter limiter = new RateLimiter(2, clock::get);

        check(limiter.allowRequest(), "First request should pass");
        clock.set(950_000_000L);
        check(limiter.allowRequest(), "Second request should pass");
        check(!limiter.allowRequest(), "Third request should fail");

        clock.set(1_000_000_000L);
        check(!limiter.allowRequest(), "Second boundary must not reset the limit");

        clock.set(1_899_999_999L);
        check(!limiter.allowRequest(), "First request has not expired yet");

        clock.set(1_900_000_000L);
        check(limiter.allowRequest(), "First request has expired");
        check(!limiter.allowRequest(), "Second request is still in the window");

        clock.set(1_950_000_000L);
        check(limiter.allowRequest(), "Second request has expired");
        check(!limiter.allowRequest(), "Limit should still be enforced");

        System.out.println("PASS: Sliding window and request expiry");
    }

    private static void testInvalidLimit() {
        for (int limit : new int[]{0, -1}) {
            try {
                new RateLimiter(limit);
                throw new AssertionError("Invalid limit accepted");
            } catch (IllegalArgumentException expected) {
                // Invalid limits should be rejected.
            }
        }
        System.out.println("PASS: Invalid limits");
    }

    private static void testConcurrentRequests() throws Exception {
        int limit = 10;
        int threads = 100;
        RateLimiter limiter = new RateLimiter(limit, () -> 0L);

        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        try {
            for (int i = 0; i < threads; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return limiter.allowRequest();
                }));
            }

            check(ready.await(10, TimeUnit.SECONDS), "Workers not ready");
            start.countDown();

            int allowed = 0;
            for (Future<Boolean> result : results) {
                if (result.get(10, TimeUnit.SECONDS)) {
                    allowed++;
                }
            }

            check(allowed == limit, "Expected exactly " + limit + " allowed requests");
            System.out.println("PASS: Concurrent requests (" + allowed +
                    " allowed, " + (threads - allowed) + " rejected)");
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
