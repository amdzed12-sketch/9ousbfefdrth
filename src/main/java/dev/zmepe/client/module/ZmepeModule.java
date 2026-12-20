package dev.zmepe.client.module;

import java.util.regex.Pattern;

/**
 * A self-contained feature. Modules are off by default and must leave nothing running when off.
 * Only {@link ModuleManager} changes the enabled state, so a failing module can be isolated.
 */
public abstract class ZmepeModule {
	private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_]{1,32}");

	private final String id;
	private final ModuleCategory category;
	private final String name;
	private final String description;
	private boolean enabled;

	protected ZmepeModule(String id, ModuleCategory category, String name, String description) {
		if (!ID_PATTERN.matcher(id).matches()) {
			throw new IllegalArgumentException("ZmepeModule id must match [a-z0-9_]{1,32}: " + id);
		}
		this.id = id;
		this.category = category;
		this.name = name;
		this.description = description;
	}

	public final String id() {
		return id;
	}

	public final ModuleCategory category() {
		return category;
	}

	public final String name() {
		return name;
	}

	public final String description() {
		return description;
	}

	public final boolean isEnabled() {
		return enabled;
	}

	final void setEnabledState(boolean enabled) {
		this.enabled = enabled;
	}

	/** Start everything the module needs (listeners, state). Called once per switch-on. */
	protected abstract void onEnable();

	/** Stop and release everything started in {@link #onEnable()}. Must be safe to call twice. */
	protected abstract void onDisable();
}
