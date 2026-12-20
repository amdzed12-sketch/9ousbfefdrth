package dev.zmepe.client.autopilot;

/** Limits for one run. {@code maxTicks} 0 means no time limit. */
public record PlannerOptions(int stopHealthPercent, int maxTicks) {
}
