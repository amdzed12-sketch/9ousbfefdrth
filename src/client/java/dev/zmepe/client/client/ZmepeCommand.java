package dev.zmepe.client.client;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import dev.zmepe.client.config.FarmingOptions;
import dev.zmepe.client.farming.FarmingServices;
import dev.zmepe.client.module.ModuleManager;
import dev.zmepe.client.module.ZmepeModule;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class ZmepeCommand {
    private static final String MODULE_ARG = "module";
    private ZmepeCommand() {}

    static void register(ModuleManager modules, HudManager hud, ModuleKeys keys) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(menuOnly("zc", modules, hud, keys));
            dispatcher.register(menuOnly("zmepeclient", modules, hud, keys));
            dispatcher.register(menuOnly("zmepe", modules, hud, keys)
                    .then(literal("list").executes(ctx -> list(ctx, modules)))
                    .then(literal("toggle")
                            .then(argument(MODULE_ARG, StringArgumentType.word())
                                    .suggests((ctx, builder) -> {
                                        modules.all().forEach(m -> builder.suggest(m.id()));
                                        return builder.buildFuture();
                                    })
                                    .executes(ctx -> toggle(ctx, modules))))
                    .then(literal("rewarp")
                            .then(literal("macro").then(argument("id", StringArgumentType.word())
                                    .suggests((ctx, builder) -> builder.suggest("sds_mushroom_macro").suggest("vertical_crop_macro").buildFuture())
                                    .executes(ZmepeCommand::selectRewarpMacro)))
                            .then(literal("setspawn").executes(ctx -> savePoint(ctx, true)))
                            .then(literal("setstart").executes(ctx -> savePoint(ctx, true)))
                            .then(literal("setpoint").executes(ctx -> savePoint(ctx, false)))
                            .then(literal("setend").executes(ctx -> savePoint(ctx, false)))
                            .then(literal("on").executes(ctx -> setRewarp(ctx, true)))
                            .then(literal("off").executes(ctx -> setRewarp(ctx, false)))
                            .then(literal("radius").then(argument("blocks", DoubleArgumentType.doubleArg(0.5, 5.0))
                                    .executes(ctx -> setRadius(ctx, DoubleArgumentType.getDouble(ctx, "blocks")))))
                            .then(literal("status").executes(ZmepeCommand::rewarpStatus)))
                    .then(literal("farming")
                            .then(literal("mousemat").then(literal("on").executes(ctx -> setFarmingFlag(ctx, "mousemat", true)))
                                    .then(literal("off").executes(ctx -> setFarmingFlag(ctx, "mousemat", false))))
                            .then(literal("sprayonator").then(literal("on").executes(ctx -> setFarmingFlag(ctx, "sprayonator", true)))
                                    .then(literal("off").executes(ctx -> setFarmingFlag(ctx, "sprayonator", false))))
                            .then(literal("killpests").then(literal("on").executes(ctx -> setFarmingFlag(ctx, "killpests", true)))
                                    .then(literal("off").executes(ctx -> setFarmingFlag(ctx, "killpests", false)))))
                    .then(literal("loadout")
                            .then(literal("farm").then(argument("slot", IntegerArgumentType.integer(1, 12))
                                    .executes(ctx -> setLoadout(ctx, "farm", IntegerArgumentType.getInteger(ctx, "slot")))))
                            .then(literal("pestspawn").then(argument("slot", IntegerArgumentType.integer(1, 12))
                                    .executes(ctx -> setLoadout(ctx, "pestspawn", IntegerArgumentType.getInteger(ctx, "slot")))))
                            .then(literal("pestkill").then(argument("slot", IntegerArgumentType.integer(1, 12))
                                    .executes(ctx -> setLoadout(ctx, "pestkill", IntegerArgumentType.getInteger(ctx, "slot")))))
                            .then(literal("visitor").then(argument("slot", IntegerArgumentType.integer(1, 12))
                                    .executes(ctx -> setLoadout(ctx, "visitor", IntegerArgumentType.getInteger(ctx, "slot")))))
                            .then(literal("pestcooldown").then(argument("seconds", IntegerArgumentType.integer(0, 300))
                                    .executes(ctx -> setLoadout(ctx, "pestcooldown", IntegerArgumentType.getInteger(ctx, "seconds"))))))
                    .then(literal("test")
                            .then(literal("rotation").executes(ctx -> LocalEventAlerts.test("rotation")))
                            .then(literal("teleport").executes(ctx -> LocalEventAlerts.test("teleport")))
                            .then(literal("hotbar").executes(ctx -> LocalEventAlerts.test("hotbar")))));
        });
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> menuOnly(String name, ModuleManager modules, HudManager hud, ModuleKeys keys) {
        return literal(name).executes(ctx -> openMenu(modules, hud, keys));
    }

    private static int openMenu(ModuleManager modules, HudManager hud, ModuleKeys keys) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> minecraft.gui.setScreen(new ZmepeScreen(modules, hud, keys)));
        return Command.SINGLE_SUCCESS;
    }

    private static int selectRewarpMacro(CommandContext<FabricClientCommandSource> ctx) {
        String id = StringArgumentType.getString(ctx, "id");
        if (!id.equals("sds_mushroom_macro") && !id.equals("vertical_crop_macro")) {
            ctx.getSource().sendError(Component.literal("Unknown farming macro. Use sds_mushroom_macro or vertical_crop_macro."));
            return 0;
        }
        FarmingOptions options = FarmingServices.options();
        options.selectedRewarpMacro = id;
        FarmingServices.save();
        ctx.getSource().sendFeedback(Component.literal("§b[zmepe] §fRewarp points now target " + macroName(id) + "."));
        return Command.SINGLE_SUCCESS;
    }

    private static int savePoint(CommandContext<FabricClientCommandSource> ctx, boolean start) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            ctx.getSource().sendError(Component.literal("Join the Garden before saving a rewarp point."));
            return 0;
        }
        FarmingOptions options = FarmingServices.options();
        FarmingOptions.RewarpPoints points = selectedPoints(options);
        FarmingOptions.Point point = new FarmingOptions.Point(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        if (start) points.start = point;
        else points.end = point;
        FarmingServices.save();
        ctx.getSource().sendFeedback(Component.literal(start
                ? "§a" + macroName(options.selectedRewarpMacro) + " Rewarp Start saved at the Garden arrival point."
                : "§a" + macroName(options.selectedRewarpMacro) + " Rewarp End saved at the farm endpoint."));
        return Command.SINGLE_SUCCESS;
    }

    private static int setRewarp(CommandContext<FabricClientCommandSource> ctx, boolean enabled) {
        FarmingOptions options = FarmingServices.options();
        FarmingOptions.RewarpPoints points = selectedPoints(options);
        if (enabled && (points.start == null || points.end == null)) {
            ctx.getSource().sendError(Component.literal("Save both points for " + macroName(options.selectedRewarpMacro)
                    + " first: /zmepe rewarp setspawn and /zmepe rewarp setpoint"));
            return 0;
        }
        options.rewarpEnabled = enabled;
        FarmingServices.save();
        ctx.getSource().sendFeedback(Component.literal("§b[zmepe] §fGarden rewarp " + (enabled ? "enabled." : "disabled.")));
        return Command.SINGLE_SUCCESS;
    }

    private static int setRadius(CommandContext<FabricClientCommandSource> ctx, double radius) {
        FarmingServices.options().rewarpTriggerRadius = radius;
        FarmingServices.save();
        ctx.getSource().sendFeedback(Component.literal("§aRewarp trigger radius set to " + radius + " blocks."));
        return Command.SINGLE_SUCCESS;
    }

    private static int rewarpStatus(CommandContext<FabricClientCommandSource> ctx) {
        FarmingOptions options = FarmingServices.options();
        FarmingOptions.RewarpPoints points = selectedPoints(options);
        String start = points.start == null ? "not set" : coords(points.start);
        String end = points.end == null ? "not set" : coords(points.end);
        ctx.getSource().sendFeedback(Component.literal("§b[zmepe] §f" + macroName(options.selectedRewarpMacro)
                + " rewarp: " + (options.rewarpEnabled ? "ON" : "OFF")
                + " | radius: " + options.rewarpTriggerRadius + " | Start: " + start + " | End: " + end));
        return Command.SINGLE_SUCCESS;
    }

    private static FarmingOptions.RewarpPoints selectedPoints(FarmingOptions options) {
        FarmingOptions.RewarpPoints points = options.pointsFor(options.selectedRewarpMacro);
        if (points.start == null) points.start = options.rewarpStart;
        if (points.end == null) points.end = options.rewarpEnd;
        return points;
    }

    private static String macroName(String id) {
        return "vertical_crop_macro".equals(id) ? "Vertical Crop" : "SDS Staircase";
    }

    private static String coords(FarmingOptions.Point point) {
        return String.format(java.util.Locale.ROOT, "%.2f, %.2f, %.2f", point.x, point.y, point.z);
    }

    private static int setFarmingFlag(CommandContext<FabricClientCommandSource> ctx, String flag, boolean value) {
        FarmingOptions options = FarmingServices.options();
        switch (flag) {
            case "mousemat" -> options.useMousemat = value;
            case "sprayonator" -> options.useSprayonator = value;
            case "killpests" -> options.killNearbyPests = value;
            default -> { return 0; }
        }
        FarmingServices.save();
        ctx.getSource().sendFeedback(Component.literal("§b[zmepe] §f" + flag + " " + (value ? "enabled." : "disabled.")));
        return Command.SINGLE_SUCCESS;
    }

    private static int setLoadout(CommandContext<FabricClientCommandSource> ctx, String kind, int value) {
        FarmingOptions options = FarmingServices.options();
        switch (kind) {
            case "farm" -> options.farmingLoadoutSlot = value;
            case "pestspawn" -> options.pestSpawningLoadoutSlot = value;
            case "pestkill" -> options.pestKillingLoadoutSlot = value;
            case "visitor" -> options.visitorLoadoutSlot = value;
            case "pestcooldown" -> options.pestSpawnSwapCooldown = value;
            default -> { return 0; }
        }
        FarmingServices.save();
        ctx.getSource().sendFeedback(Component.literal("§aLoadout setting " + kind + " saved: " + value + "."));
        return Command.SINGLE_SUCCESS;
    }

    private static int list(CommandContext<FabricClientCommandSource> ctx, ModuleManager modules) {
        FabricClientCommandSource source = ctx.getSource();
        if (modules.all().isEmpty()) {
            source.sendFeedback(Messages.noModules());
            return Command.SINGLE_SUCCESS;
        }
        source.sendFeedback(Messages.listHeader(modules.all().size()));
        for (ZmepeModule m : modules.all()) {
            source.sendFeedback(Messages.listEntry(m.id(), m.name(), m.isEnabled(), m.description()));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int toggle(CommandContext<FabricClientCommandSource> ctx, ModuleManager modules) {
        FabricClientCommandSource source = ctx.getSource();
        String id = StringArgumentType.getString(ctx, MODULE_ARG);
        ZmepeModule module = modules.find(id).orElse(null);
        if (module == null) {
            source.sendError(Messages.unknownModule(id));
            return 0;
        }
        modules.setEnabled(id, !module.isEnabled());
        return Command.SINGLE_SUCCESS;
    }
}
