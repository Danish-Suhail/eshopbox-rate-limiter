import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class Main {

    private static final int MAX_DEMO_THREADS = 100;

    public static void main(String[] args) throws Exception {
        try (Scanner scanner = new Scanner(System.in)) {
            System.out.print("Enter the rate limit (N): ");
            if (!scanner.hasNextInt()) {
                System.out.println("Please enter a positive integer.");
                return;
            }
            int limit = scanner.nextInt();

            System.out.print("Enter number of concurrent threads (1-100): ");
            if (!scanner.hasNextInt()) {
                System.out.println("Please enter a valid thread count.");
                return;
            }
            int threadCount = scanner.nextInt();

            if (limit <= 0 || threadCount <= 0 || threadCount > MAX_DEMO_THREADS) {
                System.out.println("Rate limit must be positive and thread count must be 1-100.");
                return;
            }

            runDemo(limit, threadCount);
        }
    }

    private static void runDemo(int limit, int threadCount) throws Exception {
        // Every worker uses the same limiter for this channel.
        RateLimiter limiter = new RateLimiter(limit);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> requests = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {
                requests.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return limiter.allowRequest();
                }));
            }

            if (!ready.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Workers did not become ready in time");
            }

            // All workers are waiting before the gate is released.
            long startedAt = System.nanoTime();
            start.countDown();

            List<Boolean> results = new ArrayList<>();
            for (Future<Boolean> request : requests) {
                results.add(request.get(10, TimeUnit.SECONDS));
            }
            long elapsed = System.nanoTime() - startedAt;

            // Print after decisions are made so logging does not delay workers.
            int allowed = 0;
            for (int i = 0; i < results.size(); i++) {
                boolean result = results.get(i);
                System.out.println("Thread-" + (i + 1) + ": " + result);
                if (result) {
                    allowed++;
                }
            }

            System.out.println("\nTotal requests : " + threadCount);
            System.out.println("Allowed (true) : " + allowed);
            System.out.println("Rejected (false): " + (threadCount - allowed));
            System.out.println("Configured limit: " + limit + " per rolling second");
            System.out.println("Batch duration (ms): " + TimeUnit.NANOSECONDS.toMillis(elapsed));

            if (elapsed >= TimeUnit.SECONDS.toNanos(1)) {
                System.out.println("Batch may span multiple seconds; total admissions alone "
                        + "cannot verify the rolling limit. Run RateLimiterTest for verification.");
            }
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }
}
