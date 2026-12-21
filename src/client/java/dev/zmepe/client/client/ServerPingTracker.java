package dev.zmepe.client.client;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Measures real server round-trip latency from vanilla keep-alive packets. */
public final class ServerPingTracker {
    private static final ConcurrentMap<Long, Long> pending = new ConcurrentHashMap<>();
    private static final int SAMPLE_SIZE = 5;
    private static final int[] samples = new int[SAMPLE_SIZE];
    private static int sampleCount;
    private static int nextSample;
    private static volatile int latestPingMs = -1;

    private ServerPingTracker() {}

    /** Called when a server keep-alive reaches the client, before client-thread scheduling. */
    public static void received(long id) {
        pending.put(id, System.nanoTime());
        if (pending.size() > 16) {
            long cutoff = System.nanoTime() - 30_000_000_000L;
            pending.entrySet().removeIf(entry -> entry.getValue() < cutoff);
        }
    }

    /** Called when vanilla constructs its matching keep-alive response. */
    public static void responded(long id) {
        Long started = pending.remove(id);
        if (started == null) return;
        int ping = (int) Math.min(Integer.MAX_VALUE,
                Math.max(0L, (System.nanoTime() - started) / 1_000_000L));
        synchronized (samples) {
            samples[nextSample] = ping;
            nextSample = (nextSample + 1) % SAMPLE_SIZE;
            sampleCount = Math.min(SAMPLE_SIZE, sampleCount + 1);
            int[] sorted = new int[sampleCount];
            System.arraycopy(samples, 0, sorted, 0, sampleCount);
            java.util.Arrays.sort(sorted);
            latestPingMs = sorted[sampleCount / 2];
        }
    }

    /** -1 means no real keep-alive round trip has been measured yet. */
    public static int getPingMs() {
        return latestPingMs;
    }
}
