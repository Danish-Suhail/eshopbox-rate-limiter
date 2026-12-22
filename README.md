# Eshopbox - Thread-Safe Rate Limiter

## Overview

A thread-safe rate limiter implemented in Java that allows a maximum of N requests per second using the Sliding Window algorithm.

The `allowRequest()` method returns `true` if a request is allowed and `false` if the configured limit has been reached.

## Implementation

The rate limiter stores accepted request timestamps in an `ArrayDeque`. Before accepting a new request, it removes timestamps that are at least one second old and checks the remaining capacity.

`System.nanoTime()` is used to measure elapsed time independently of system clock changes.

## Thread Safety

I used the `synchronized` keyword on the `allowRequest()` method to ensure that only one thread at a time can access and modify the shared request queue.

This prevents race conditions by making timestamp removal, limit checking and request insertion atomic.

## Testing

The implementation is tested for the following scenarios:

- Requests within and beyond the configured limit.
- Sliding window expiration and second boundaries.
- Invalid rate limit configurations.
- Concurrent requests from 100 threads sharing a rate limit of 10.

`CountDownLatch` is used to release threads together, and a controllable clock ensures consistent test results. All tests passed, with exactly 10 requests accepted and 90 rejected in the concurrency test.

## Assumptions and Limitations

- I interpreted the rate limit as a rolling one-second interval rather than fixed clock-based seconds.
- All threads share the same rate limiter instance.
- Excess requests are rejected rather than queued.
- The implementation operates within a single JVM.

## Complexity

- Time Complexity: Amortized O(1), worst-case O(N), excluding lock contention.
- Space Complexity: O(N).

The implementation uses core Java without any external dependencies.