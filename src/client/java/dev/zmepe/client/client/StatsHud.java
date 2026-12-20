package dev.zmepe.client.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.UUID;

import dev.zmepe.client.util.RateCounter;
import dev.zmepe.client.util.StatColors;
import dev.zmepe.client.util.TpsEstimator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

/** One small bar: FPS | PING | TPS. */
final class StatsHud extends HudModule {
	static final String ID = "stats_hud";
	private static final int PAD_X = 4;
	private static final int PAD_Y = 2;
	private static final int UNKNOWN = -1;

	private record Segment(String text, int color) {
	}

	private final RateCounter fps = new RateCounter(500_000_000L);
	private final TpsEstimator tps = new TpsEstimator();
	private Object lastLevel;

	StatsHud() {
		super(ID, Messages.STATS_NAME, Messages.STATS_DESCRIPTION, 6, 6);
	}

	@Override
	void onFrame() {
		fps.event(System.nanoTime());
	}

	/** Called once per client tick by the entrypoint; does nothing while the module is off. */
	void sample(Minecraft minecraft) {
		if (!isEnabled()) {
			return;
		}
		if (minecraft.level == null) {
			tps.reset();
			lastLevel = null;
			return;
		}
		if (minecraft.level != lastLevel) {
			tps.reset();
			lastLevel = minecraft.level;
		}
		tps.sample(minecraft.level.getGameTime(), System.nanoTime());
	}

	@Override
	protected void onEnable() {
		fps.reset();
		tps.reset();
		lastLevel = null;
	}

	@Override
	protected void onDisable() {
		tps.reset();
		lastLevel = null;
	}

	@Override
	int width(Font font) {
		int total = PAD_X * 2;
		for (Segment s : segments()) {
			total += font.width(s.text());
		}
		return total;
	}

	@Override
	int height(Font font) {
		return 8 + PAD_Y * 2;
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, int x, int y) {
		Draw.roundedFill(g, x, y, width(font), height(font), 4, HudStyle.background());
		int cx = x + PAD_X;
		for (Segment s : segments()) {
			g.text(font, s.text(), cx, y + PAD_Y, s.color(), true);
			cx += font.width(s.text());
		}
	}

	private List<Segment> segments() {
		int label = HudStyle.color();
		int separator = HudStyle.color(0x80);
		boolean quality = HudStyle.colorNumbers();

		int ping = readPing();
		OptionalDouble tpsValue = tps.tps();
		int pingColor = ping == UNKNOWN ? Theme.TEXT_DIM : quality ? 0xFF000000 | StatColors.pingRgb(ping) : label;
		int tpsColor = tpsValue.isEmpty() ? Theme.TEXT_DIM : quality ? 0xFF000000 | StatColors.tpsRgb(tpsValue.getAsDouble()) : label;

		List<Segment> list = new ArrayList<>();
		list.add(new Segment(Messages.STATS_FPS + " ", label));
		list.add(new Segment(String.valueOf(fps.rate()), label));
		list.add(new Segment(" | ", separator));
		list.add(new Segment(Messages.STATS_PING + " ", label));
		list.add(new Segment(ping == UNKNOWN ? "-" : String.valueOf(ping), pingColor));
		list.add(new Segment(" | ", separator));
		list.add(new Segment(Messages.STATS_TPS + " ", label));
		list.add(new Segment(tpsValue.isEmpty() ? "-" : String.format(Locale.ROOT, "%.1f", tpsValue.getAsDouble()), tpsColor));
		return list;
	}

	/** The latency the server reports for you in the player list, or -1 when it is not known yet. */
	private static int readPing() {
		Minecraft minecraft = Minecraft.getInstance();
		ClientPacketListener connection = minecraft.getConnection();
		if (connection == null || minecraft.player == null) {
			return UNKNOWN;
		}
		UUID id = minecraft.player.getUUID();
		PlayerInfo info = connection.getPlayerInfo(id);
		return info == null ? UNKNOWN : info.getLatency();
	}
}
