package dev.zmepe.client.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.util.Util;

/** Java port of Odin's ServerUtils ping and TPS sampling. */
public final class ServerPingTracker {
    private static final int TPS_HISTORY = 20;
    private static final int PING_SAMPLES = 20;
    private static final long MAX_PING = 9999L;

    private static volatile long prevTime;
    private static volatile float averageTps = 20.0f;
    private static volatile int currentPing;
    private static volatile int averagePing;

    private static final float[] tpsLog = new float[TPS_HISTORY];
    private static int tpsIndex;
    private static int tpsCount;

    private ServerPingTracker() {}

    private static void addTpsSample(float tps) {
        tpsLog[tpsIndex] = tps;
        tpsIndex = (tpsIndex + 1) % TPS_HISTORY;
        if (tpsCount < TPS_HISTORY) tpsCount++;
    }

    /** Same calculation as Odin ServerUtils.onReceive<ClientboundSetTimePacket>. */
    public static void onServerTimeUpdate(ClientboundSetTimePacket packet) {
        long now = System.currentTimeMillis();
        if (prevTime != 0L) {
            averageTps = Math.max(0.0f, Math.min(20.0f, 20000.0f / (now - prevTime + 1L)));
            addTpsSample(averageTps);
        }
        prevTime = now;
    }

    /** Same ping calculation and last-20 vanilla debug-overlay samples as Odin ServerUtils. */
    public static void onPongResponse(ClientboundPongResponsePacket packet) {
        long ping = Util.getMillis() - packet.time();
        if (ping < 0L || ping > MAX_PING) return;
        currentPing = (int) ping;

        Minecraft mc = Minecraft.getInstance();
        var pingLog = mc.getDebugOverlay().getPingLogger();
        long total = 0L;
        int count = 0;
        for (int i = Math.max(0, pingLog.size() - PING_SAMPLES); i < pingLog.size(); i++) {
            long sample = pingLog.get(i);
            if (sample >= 0L && sample <= MAX_PING) {
                total += sample;
                count++;
            }
        }
        averagePing = count == 0 ? currentPing : (int) (total / count);
    }

    public static int getPingMs() {
        return averagePing > 0 ? averagePing : currentPing;
    }

    public static float getAverageTps() {
        return averageTps;
    }
}
