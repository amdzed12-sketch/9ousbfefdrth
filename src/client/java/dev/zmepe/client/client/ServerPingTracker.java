package dev.zmepe.client.client;

import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.util.Util;
import net.minecraft.util.profiler.MultiValueDebugSampleLogImpl;

/**
 * Uses Minecraft's own debug-overlay ping measurements, matching Odin's
 * ServerUtils implementation instead of timing keep-alive packet construction.
 */
public final class ServerPingTracker {
    private static final int PING_SAMPLES = 20;
    private static final long MAX_PING_MS = 9_999L;
    private static volatile int currentPingMs = -1;
    private static volatile int averagePingMs = -1;

    private ServerPingTracker() {}

    /** Called after vanilla has processed a pong and recorded it in the debug ping log. */
    public static void onPongResponse(ClientboundPongResponsePacket packet) {
        long ping = Util.getMillis() - packet.time();
        if (ping < 0 || ping > MAX_PING_MS) return;

        currentPingMs = (int) ping;

        Minecraft mc = Minecraft.getInstance();
        if (mc.getDebugOverlay() == null) return;
        MultiValueDebugSampleLogImpl pingLog = mc.getDebugOverlay().getPingLogger();

        long total = 0L;
        int count = 0;
        int start = Math.max(0, pingLog.size() - PING_SAMPLES);
        for (int i = start; i < pingLog.size(); i++) {
            long sample = pingLog.get(i);
            if (sample >= 0 && sample <= MAX_PING_MS) {
                total += sample;
                count++;
            }
        }
        averagePingMs = count == 0 ? currentPingMs : (int) (total / count);
    }

    /** -1 means Minecraft has not produced a valid ping sample yet. */
    public static int getPingMs() {
        return averagePingMs >= 0 ? averagePingMs : currentPingMs;
    }
}
