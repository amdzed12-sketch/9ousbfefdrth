package dev.zmepe.client.client;

import java.util.List;

import dev.zmepe.client.Zmepeclient;
import dev.zmepe.client.config.ConfigStore;
import dev.zmepe.client.config.ZmepeConfig;
import dev.zmepe.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

public class ZmepeclientClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ConfigStore store = new ConfigStore(
			FabricLoader.getInstance().getConfigDir().resolve(Zmepeclient.MOD_ID + ".json"), Zmepeclient.LOGGER);
		ZmepeConfig config = store.load();

		HudStyle.init(config.hudStyle, () -> store.save(config));

		ModuleManager modules = new ModuleManager(Zmepeclient.LOGGER);

		// Modules are registered here, one line per module, as they are built.
		StatsHud stats = new StatsHud();
		InventoryHud inventory = new InventoryHud();
		List<HudModule> hudModules = List.of(stats, inventory);
		hudModules.forEach(modules::register);
		java.nio.file.Path profileDir = FabricLoader.getInstance().getConfigDir().resolve(Zmepeclient.MOD_ID).resolve("profile");
		LearnRecorder recorder = new LearnRecorder(config.analyser, profileDir);
		recorder.registerEvents();
		DirtMineModule dirtMine = new DirtMineModule(config.dirtMine, profileDir, recorder, () -> store.save(config));
		modules.register(dirtMine);
		dirtMine.registerEvents();
		dirtMine.setStopper(() -> modules.setEnabled(DirtMineModule.ID, false));
		// Dirt Mine never starts by itself when the game starts.
		config.modules.remove(DirtMineModule.ID);

		ModuleKeys keys = new ModuleKeys(modules);
		keys.registerAll();

		modules.applySavedStates(config.modules);
		modules.setOnSwitch((module, result) -> Chat.send(result == ModuleManager.Result.FAILED
			? Messages.failed(module.name()) : Messages.moduleSwitched(module.name(), module.isEnabled())));
		modules.setOnChange(() -> {
			config.modules = modules.snapshot();
			store.save(config);
		});

		HudManager hud = new HudManager(hudModules, config, () -> store.save(config));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Zmepeclient.id("hud"), (graphics, deltaTracker) -> {
			Minecraft minecraft = Minecraft.getInstance();
			if (minecraft.player == null) {
				return;
			}
			hud.render(graphics, minecraft.font,
				minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight());
		});
		ClientTickEvents.END_CLIENT_TICK.register(stats::sample);

		ClientTickEvents.END_CLIENT_TICK.register(keys::tick);
		ZmepeCommand.register(modules, hud, recorder, dirtMine, keys);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			modules.shutdown();
			recorder.stopLearning(true);
		});

		Zmepeclient.LOGGER.info("zmepeClient loaded with {} module(s)", modules.all().size());
	}
}
