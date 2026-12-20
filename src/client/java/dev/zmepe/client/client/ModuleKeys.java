package dev.zmepe.client.client;

import java.util.LinkedHashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;

import dev.zmepe.client.Zmepeclient;
import dev.zmepe.client.module.ModuleManager;
import dev.zmepe.client.module.ZmepeModule;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * One real Minecraft key binding per module, unbound by default. They show up in Options > Controls under
 * "zmepeClient", where the game warns about conflicts. The menu changes the same bindings.
 */
final class ModuleKeys {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Zmepeclient.id("keys"));

	private final ModuleManager modules;
	private final Map<String, KeyMapping> mappings = new LinkedHashMap<>();

	ModuleKeys(ModuleManager modules) {
		this.modules = modules;
	}

	/** Call once after every module is registered. */
	void registerAll() {
		for (ZmepeModule module : modules.all()) {
			KeyMapping mapping = new KeyMapping("key." + Zmepeclient.MOD_ID + "." + module.id(),
				InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), CATEGORY);
			mappings.put(module.id(), KeyMappingHelper.registerKeyMapping(mapping));
		}
	}

	/** One switch per key press. The game only counts presses while no screen is open. */
	void tick(Minecraft mc) {
		if (mc.player == null) {
			return;
		}
		for (Map.Entry<String, KeyMapping> entry : mappings.entrySet()) {
			boolean pressed = false;
			while (entry.getValue().consumeClick()) {
				pressed = true;
			}
			if (pressed) {
				modules.find(entry.getKey()).ifPresent(m -> modules.setEnabled(m.id(), !m.isEnabled()));
			}
		}
	}

	/** Short text for the key, or an empty string when unbound. */
	String keyText(String moduleId) {
		KeyMapping mapping = mappings.get(moduleId);
		return mapping == null || mapping.isUnbound() ? "" : mapping.getTranslatedKeyMessage().getString();
	}

	/** Binds the key (or removes it when {@code keyCode} is {@link InputConstants#UNKNOWN}'s value) and saves the controls. */
	void bind(Minecraft mc, String moduleId, int keyCode) {
		KeyMapping mapping = mappings.get(moduleId);
		if (mapping == null) {
			return;
		}
		mapping.setKey(InputConstants.Type.KEYSYM.getOrCreate(keyCode));
		KeyMapping.resetMapping();
		mc.options.save();
	}
}
