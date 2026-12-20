package dev.zmepe.client.client;

import net.minecraft.network.chat.Component;

/** Every line of text the player sees from zmepeClient lives here. */
final class Messages {
	private static final String PREFIX = "[zmepeClient] ";

	private Messages() {
	}

	// Menu
	static Component screenTitle() {
		return Component.literal("zmepeClient");
	}

	static Component menuHint() {
		return Component.literal("/zc");
	}

	static Component categoryCount(int count) {
		return Component.literal(count == 1 ? "1 module" : count + " modules");
	}

	static Component emptyTitle() {
		return Component.literal("No modules yet");
	}

	static Component emptyHint(String category) {
		return Component.literal(category + " modules will appear here.");
	}

	static Component editHud() {
		return Component.literal("Edit HUD");
	}

	static Component editHint() {
		return Component.literal("Drag to move. Scroll over an element to resize it. Esc to go back.");
	}

	static Component disabledHint(String name) {
		return Component.literal(name + " (off)");
	}

	// HUD modules
	static final String STATS_NAME = "Stats bar";
	static final String STATS_DESCRIPTION = "FPS, ping and TPS in one small bar.";
	static final String STATS_FPS = "FPS";
	static final String STATS_PING = "PING";
	static final String STATS_TPS = "TPS";
	static final String INVENTORY_NAME = "Inventory HUD";
	static final String INVENTORY_DESCRIPTION = "Shows your inventory on screen.";

	static String rgbLabel() {
		return "RGB";
	}

	static String reset() {
		return "Reset";
	}

	// Module keys
	static String pressAKey() {
		return "Press a key... (Esc cancels, Delete removes)";
	}

	static Component moduleSwitched(String name, boolean enabled) {
		return Component.literal("zmepeClient > " + name + (enabled ? " Enabled" : " Disabled"));
	}

	// Chat
	static Component noModules() {
		return line("No modules are installed yet.");
	}

	static Component listHeader(int count) {
		return line("Modules (" + count + "):");
	}

	static Component listEntry(String id, String name, boolean enabled, String description) {
		return Component.literal("  " + id + " - " + name + ": " + (enabled ? "ON" : "off") + " - " + description);
	}

	static Component unknownModule(String id) {
		return line("Unknown module: " + id + ". Use /zmepe list.");
	}

	static Component failed(String name) {
		return line(name + " hit an error and was switched off. See the game log.");
	}

	private static Component line(String text) {
		return Component.literal(PREFIX + text);
	}
}
