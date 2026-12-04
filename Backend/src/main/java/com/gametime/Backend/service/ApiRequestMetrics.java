package com.gametime.Backend.service;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;

@Component
public class ApiRequestMetrics {

    private static final long WINDOW_MILLIS = 5 * 60 * 1000;
    private final Deque<RequestSample> samples = new ArrayDeque<>();

    public synchronized void record(long durationMillis, int status) {
        long now = System.currentTimeMillis();
        discardExpired(now);
        samples.addLast(new RequestSample(now, Math.max(0, durationMillis), status >= 500));
    }

    public synchronized Snapshot snapshot() {
        discardExpired(System.currentTimeMillis());
        long errors = samples.stream().filter(RequestSample::serverError).count();
        long durationTotal = samples.stream().mapToLong(RequestSample::durationMillis).sum();
        long count = samples.size();
        double averageLatencyMillis = count == 0 ? 0 : (double) durationTotal / count;
        double requestsPerMinute = (double) count * 60_000 / WINDOW_MILLIS;
        return new Snapshot(count, errors, averageLatencyMillis, requestsPerMinute);
    }

    private void discardExpired(long now) {
        long cutoff = now - WINDOW_MILLIS;
        while (!samples.isEmpty() && samples.peekFirst().completedAtMillis() < cutoff) {
            samples.removeFirst();
        }
    }

    private record RequestSample(long completedAtMillis, long durationMillis, boolean serverError) {}

    public record Snapshot(
            long requestCount,
            long serverErrorCount,
            double averageLatencyMillis,
            double requestsPerMinute
    ) {
        public double serverErrorRatePercent() {
            return requestCount == 0 ? 0 : (double) serverErrorCount * 100 / requestCount;
        }
    }
}
