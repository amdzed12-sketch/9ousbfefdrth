package dev.zmepe.client.client;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import dev.zmepe.client.module.ModuleManager;
import dev.zmepe.client.module.ZmepeModule;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;

/** Client commands for opening the menu, managing modules, and testing local alerts. */
final class ZmepeCommand {
	private static final String MODULE_ARG = "module";

	private ZmepeCommand() {
	}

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
