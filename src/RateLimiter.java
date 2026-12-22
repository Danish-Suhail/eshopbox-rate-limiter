import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

public class RateLimiter {

    private static final long ONE_SECOND = TimeUnit.SECONDS.toNanos(1);

    private final int maxRequests;
    private final LongSupplier clock;
    private final Deque<Long> acceptedRequests = new ArrayDeque<>();

    public RateLimiter(int maxRequests) {
        this(maxRequests, System::nanoTime);
    }

    // Allows tests to control elapsed time without sleeping.
    RateLimiter(int maxRequests, LongSupplier clock) {
        if (maxRequests <= 0) {
            throw new IllegalArgumentException("Rate limit must be greater than zero");
        }

        this.maxRequests = maxRequests;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized boolean allowRequest() {
        long now = clock.getAsLong();

        // Remove admissions that are at least one second old.
        // Subtraction measures elapsed time, even if nanoTime wraps around.
        while (!acceptedRequests.isEmpty()
                && now - acceptedRequests.peekFirst() >= ONE_SECOND) {
            acceptedRequests.removeFirst();
        }

        if (acceptedRequests.size() >= maxRequests) {
            return false;
        }

        acceptedRequests.addLast(now);
        return true;
    }
}
