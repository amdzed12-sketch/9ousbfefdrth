package dev.zmepe.client.module;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;

/** Registry and lifecycle for modules. One failing module never affects the others. */
public final class ModuleManager {
	public enum Result {
		CHANGED, UNCHANGED, UNKNOWN_MODULE, FAILED
	}

	/** Told after every switch requested through {@link #setEnabled}: the menu, a command or a key. */
	@FunctionalInterface
	public interface SwitchListener {
		void switched(ZmepeModule module, Result result);
	}

	private final Map<String, ZmepeModule> modules = new LinkedHashMap<>();
	private final Logger logger;
	private Runnable onChange = () -> {
	};
	private SwitchListener onSwitch = (module, result) -> {
	};

	public ModuleManager(Logger logger) {
		this.logger = logger;
	}

	/** Called after every successful or failed switch (not on shutdown), so state can be saved right away. */
	public void setOnChange(Runnable onChange) {
		this.onChange = onChange;
	}

	/** Not called for the saved states applied at start-up, nor on shutdown. A failing listener never breaks a switch. */
	public void setOnSwitch(SwitchListener onSwitch) {
		this.onSwitch = onSwitch;
	}

	public void register(ZmepeModule module) {
		if (modules.putIfAbsent(module.id(), module) != null) {
			throw new IllegalArgumentException("Duplicate module id: " + module.id());
		}
	}

	public Collection<ZmepeModule> all() {
		return Collections.unmodifiableCollection(modules.values());
	}

	public Optional<ZmepeModule> find(String id) {
		return Optional.ofNullable(modules.get(id));
	}

	/** Switches on every module that was saved as enabled. Unknown ids are ignored. Does not trigger onChange. */
	public void applySavedStates(Map<String, Boolean> saved) {
		for (ZmepeModule module : modules.values()) {
			if (Boolean.TRUE.equals(saved.get(module.id()))) {
				change(module, true);
			}
		}
	}

	/** Current enabled state of every registered module, in registration order. */
	public Map<String, Boolean> snapshot() {
		Map<String, Boolean> state = new LinkedHashMap<>();
		for (ZmepeModule module : modules.values()) {
			state.put(module.id(), module.isEnabled());
		}
		return state;
	}

	public Result setEnabled(String id, boolean enabled) {
		ZmepeModule module = modules.get(id);
		if (module == null) {
			return Result.UNKNOWN_MODULE;
		}
		if (module.isEnabled() == enabled) {
			return Result.UNCHANGED;
		}
		Result result = change(module, enabled);
		onChange.run();
		try {
			onSwitch.switched(module, result);
		} catch (Throwable t) {
			logger.error("Switch listener failed for module '{}'", module.id(), t);
		}
		return result;
	}

	/** Switches everything off without saving, so the next start keeps the player's choices. */
	public void shutdown() {
		for (ZmepeModule module : new ArrayList<>(modules.values())) {
			if (module.isEnabled()) {
				change(module, false);
			}
		}
	}

	private Result change(ZmepeModule module, boolean enabled) {
		if (enabled) {
			try {
				module.onEnable();
				module.setEnabledState(true);
				return Result.CHANGED;
			} catch (Throwable t) {
				logger.error("ZmepeModule '{}' failed to enable; switching it off", module.id(), t);
				safeDisable(module);
				return Result.FAILED;
			}
		}
		boolean clean = safeDisable(module);
		return clean ? Result.CHANGED : Result.FAILED;
	}

	private boolean safeDisable(ZmepeModule module) {
		try {
			module.onDisable();
			return true;
		} catch (Throwable t) {
			logger.error("ZmepeModule '{}' failed to disable cleanly", module.id(), t);
			return false;
		} finally {
			module.setEnabledState(false);
		}
	}
}
