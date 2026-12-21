package dev.zmepe.client.module;

/** Sections shown in the menu. */
public enum ModuleCategory {
	FORAGING("Foraging"),
	FISHING("Fishing"),
	MINING("Mining"),
	FARMING("Farming"),
	RIFT("Rift"),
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
