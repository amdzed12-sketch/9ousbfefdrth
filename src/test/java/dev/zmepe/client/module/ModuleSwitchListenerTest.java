package dev.zmepe.client.module;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.slf4j.helpers.NOPLogger;

class ModuleSwitchListenerTest {
	static final class Mod extends ZmepeModule {
		boolean failOnEnable;

		Mod(String id) {
			super(id, ModuleCategory.MISC, id, "test");
		}

		@Override
		protected void onEnable() {
			if (failOnEnable) {
				throw new IllegalStateException("nope");
			}
		}

		@Override
		protected void onDisable() {
		}
	}

	@Test
	void listenerSeesSwitchesButNotStartupOrShutdown() {
		ModuleManager manager = new ModuleManager(NOPLogger.NOP_LOGGER);
		Mod a = new Mod("a");
		manager.register(a);
		List<String> seen = new ArrayList<>();
		manager.setOnSwitch((m, r) -> seen.add(m.id() + ":" + r));
		manager.applySavedStates(Map.of("a", true));
		assertEquals(0, seen.size());
		manager.setEnabled("a", false);
		manager.setEnabled("a", false);
		manager.setEnabled("a", true);
		manager.shutdown();
		assertEquals(List.of("a:CHANGED", "a:CHANGED"), seen);
	}

	@Test
	void failedEnableIsReportedAndListenerErrorsAreContained() {
		ModuleManager manager = new ModuleManager(NOPLogger.NOP_LOGGER);
		Mod a = new Mod("a");
		a.failOnEnable = true;
		manager.register(a);
		List<ModuleManager.Result> seen = new ArrayList<>();
		manager.setOnSwitch((m, r) -> seen.add(r));
		manager.setEnabled("a", true);
		assertEquals(List.of(ModuleManager.Result.FAILED), seen);
		manager.setOnSwitch((m, r) -> {
			throw new IllegalStateException("listener broke");
		});
		assertEquals(ModuleManager.Result.FAILED, manager.setEnabled("a", true));
		assertTrue(!a.isEnabled());
	}
}
