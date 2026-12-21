package dev.zmepe.client.client;

import java.util.List;

import com.froggylord.musicoverlay.MusicOverlay;
import dev.zmepe.client.Zmepeclient;
import dev.zmepe.client.config.ConfigStore;
import dev.zmepe.client.config.ZmepeConfig;
import dev.zmepe.client.farming.FarmingServices;
import dev.zmepe.client.farming.SdsStaircaseMushroomMacro;
import dev.zmepe.client.farming.VerticalCropMacro;
import dev.zmepe.client.other.AutoFusionRepeat;
import dev.zmepe.client.rift.AgaricusCapTriggerbot;
import dev.zmepe.client.visuals.PestEsp;
import dev.zmepe.client.module.MacroModule;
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
        FarmingServices.initialise(config, () -> store.save(config));
        new MusicOverlay().onInitializeClient();

        HudStyle.init(config.hudStyle, () -> store.save(config));

        ModuleManager modules = new ModuleManager(Zmepeclient.LOGGER);
        LocalEventAlerts.setActiveMacroSupplier(() -> modules.all().stream()
                .filter(MacroModule.class::isInstance)
                .map(MacroModule.class::cast)
                .anyMatch(MacroModule::isMacroRunning));

        SdsStaircaseMushroomMacro sdsMushroom = new SdsStaircaseMushroomMacro();
        modules.register(sdsMushroom);
        VerticalCropMacro verticalCrop = new VerticalCropMacro();
        modules.register(verticalCrop);
        AutoFusionRepeat autoFusionRepeat = new AutoFusionRepeat();
        modules.register(autoFusionRepeat);
        AgaricusCapTriggerbot agaricusCapTriggerbot = new AgaricusCapTriggerbot();
        modules.register(agaricusCapTriggerbot);
        PestEsp pestEsp = new PestEsp();
        modules.register(pestEsp);

        StatsHud stats = new StatsHud();
        InventoryHud inventory = new InventoryHud();
        MusicOverlayHud musicOverlayHud = new MusicOverlayHud();
        SchedulerHud scheduler = new SchedulerHud(modules);
        List<HudModule> hudModules = List.of(stats, inventory, musicOverlayHud, scheduler);
        hudModules.forEach(modules::register);
        config.modules.put("stats_hud", false);
        config.modules.put("inventory_hud", false);
        config.modules.put("music_overlay", false);
        config.modules.put("scheduler_hud", true);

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
            if (minecraft.player == null) return;
            int scaledWidth = minecraft.getWindow().getGuiScaledWidth();
            int scaledHeight = minecraft.getWindow().getGuiScaledHeight();
            hud.render(graphics, minecraft.font, scaledWidth, scaledHeight);
            pestEsp.renderHud(graphics, scaledWidth, scaledHeight);
        });

        ClientTickEvents.END_CLIENT_TICK.register(stats::sample);
        ClientTickEvents.END_CLIENT_TICK.register(sdsMushroom::tick);
        ClientTickEvents.END_CLIENT_TICK.register(verticalCrop::tick);
        ClientTickEvents.END_CLIENT_TICK.register(autoFusionRepeat::tick);
        ClientTickEvents.END_CLIENT_TICK.register(agaricusCapTriggerbot::tick);
        ClientTickEvents.END_CLIENT_TICK.register(pestEsp::tick);
        ClientTickEvents.END_CLIENT_TICK.register(client -> scheduler.tick());
        ClientTickEvents.END_CLIENT_TICK.register(keys::tick);

        ZmepeCommand.register(modules, hud, keys);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> modules.shutdown());
        Zmepeclient.LOGGER.info("zmepeClient loaded with {} module(s)", modules.all().size());
    }
}
