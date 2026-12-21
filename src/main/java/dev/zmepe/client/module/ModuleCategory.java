package dev.zmepe.client.module;

/** Sections shown in the menu. The names are placeholders and can be changed freely. */
public enum ModuleCategory {
	FORAGING("Foraging"),
	FISHING("Fishing"),
	MINING("Mining"),
	FARMING("Farming"),
	RIFT("Rift"),
	COMBAT("Combat"),
	DUNGEONS("Dungeons"),
	VISUALS("Visuals"),
	MISC("Misc");

	private final String displayName;

	ModuleCategory(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}
}
