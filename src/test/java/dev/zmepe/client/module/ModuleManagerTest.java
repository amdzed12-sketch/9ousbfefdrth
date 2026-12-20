package dev.zmepe.client.module;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.helpers.NOPLogger;

class ModuleManagerTest {
	static final class TestModule extends ZmepeModule {
		int enableCalls;
		int disableCalls;
		boolean failOnEnable;
		boolean failOnDisable;

		TestModule(String id) {
			super(id, ModuleCategory.MISC, id, "test module");
		}

		@Override
		protected void onEnable() {
			enableCalls++;
			if (failOnEnable) {
				throw new IllegalStateException("enable failed");
			}
		}

		@Override
		protected void onDisable() {
			disableCalls++;
			if (failOnDisable) {
				throw new IllegalStateException("disable failed");
			}
		}
	}

	ModuleManager manager;
	TestModule one;
	TestModule two;
	int changes;

	@BeforeEach
	void setUp() {
		manager = new ModuleManager(NOPLogger.NOP_LOGGER);
		one = new TestModule("one");
		two = new TestModule("two");
		manager.register(one);
		manager.register(two);
		changes = 0;
		manager.setOnChange(() -> changes++);
	}

	@Test
	void modulesAreOffByDefault() {
		assertFalse(one.isEnabled());
	}

	@Test
	void enablingTwiceCallsOnEnableOnce() {
		assertEquals(ModuleManager.Result.CHANGED, manager.setEnabled("one", true));
		assertEquals(ModuleManager.Result.UNCHANGED, manager.setEnabled("one", true));
		assertEquals(1, one.enableCalls);
		assertEquals(1, changes);
	}

	@Test
	void unknownIdIsReportedAndNotSaved() {
		assertEquals(ModuleManager.Result.UNKNOWN_MODULE, manager.setEnabled("nope", true));
		assertEquals(0, changes);
	}

	@Test
	void failingEnableLeavesModuleOffAndCleansUp() {
		one.failOnEnable = true;
		assertEquals(ModuleManager.Result.FAILED, manager.setEnabled("one", true));
		assertFalse(one.isEnabled());
		assertEquals(1, one.disableCalls);
		assertEquals(ModuleManager.Result.CHANGED, manager.setEnabled("two", true));
		assertTrue(two.isEnabled());
	}

	@Test
	void failingDisableStillEndsOff() {
		manager.setEnabled("one", true);
		one.failOnDisable = true;
		assertEquals(ModuleManager.Result.FAILED, manager.setEnabled("one", false));
		assertFalse(one.isEnabled());
	}

	@Test
	void shutdownDisablesEverythingWithoutSaving() {
		manager.setEnabled("one", true);
		changes = 0;
		manager.shutdown();
		assertFalse(one.isEnabled());
		assertEquals(0, changes);
	}

	@Test
	void savedStatesAreAppliedAndUnknownIdsIgnored() {
		manager.applySavedStates(Map.of("one", true, "ghost", true));
		assertTrue(one.isEnabled());
		assertFalse(two.isEnabled());
		assertEquals(0, changes);
	}

	@Test
	void snapshotListsEveryModuleInOrder() {
		manager.setEnabled("two", true);
		assertEquals("[one, two]", manager.snapshot().keySet().toString());
		assertTrue(manager.snapshot().get("two"));
	}

	@Test
	void duplicateAndInvalidIdsAreRejected() {
		assertThrows(IllegalArgumentException.class, () -> manager.register(new TestModule("one")));
		assertThrows(IllegalArgumentException.class, () -> new TestModule("Bad Id"));
	}
}
