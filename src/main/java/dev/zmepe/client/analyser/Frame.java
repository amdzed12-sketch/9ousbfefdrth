package dev.zmepe.client.analyser;

/** One tick of play: what was held, how the camera turned, and the situation. */
public record Frame(int controls, int hotbar, float yawDelta, float pitchDelta, Context context) {
}
