package dev.zmepe.client.client;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/** Measures actual client/server round-trip time from vanilla keep-alive packets. */
public final class ServerPingTracker {
    private static final ConcurrentMap<Long, Long> PENDING = new ConcurrentHashMap<>();
    private static final long[] SAMPLES = new long[5];
    private static final AtomicLong SAMPLE_COUNT = new AtomicLong();
    private static volatile int latestPingMs = -1;

    private ServerPingTracker() {}

    /** Called as soon as a server keep-alive packet is decoded, before client-thread scheduling. */
    public static void received(long id) {
        PENDING.put(id, System.nanoTime());
        // Keep the map bounded if a response is lost or a server changes connection state.
        if (PENDING.size() > 16) {
            PENDING.entrySet().removeIf(entry -> System.nanoTime() - entry.getValue() > 30_000_000_000L);
        }
    }

    /** Called when vanilla sends the matching response packet. */
    public static void responded(long id) {
        Long started = PENDING.remove(id);
        if (started == null) return;
        long elapsed = Math.max(0L, System.nanoTime() - started);
        int sample = (int) Math.min(Integer.MAX_VALUE, elapsed / 1_000_000L);
        synchronized (SAMPLES) {
            long index = SAMPLE_COUNT.getAndIncrement();
            SAMPLES[(int) (index % SAMPLES.length)] = sample;
            int count = (int) Math.min(SAMPLE_COUNT.get(), SAMPLES.length);
            long total = 0;
            for (int i = 0; i < count; i++) total += SAMPLES[i];
            latestPingMs = (int) (total / count);
        }
    }

    /** Returns -1 until a real keep-alive round trip has been measured. */
    public static int getPingMs() {
        return latestPingMs;
    }
}
