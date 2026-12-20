package dev.zmepe.client.client;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import dev.zmepe.client.Zmepeclient;
import dev.zmepe.client.analyser.Episode;
import dev.zmepe.client.analyser.Frame;
import dev.zmepe.client.analyser.GameEvent;
import dev.zmepe.client.analyser.ProfileStore;
import dev.zmepe.client.analyser.Recorder;
import dev.zmepe.client.config.AnalyserOptions;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;

/**
 * Records how the owner plays while a Learn button is on, and saves it under that feature's task label. It only
 * reads the game and never controls anything. Everything runs on the client thread except the file writes, which run
 * on one background thread. It is a service, not a module: the menu's Learn buttons start and stop it.
 */
final class LearnRecorder {
	private static final int CONFIRM_TICKS = 10;
	private static final int MAX_EPISODE_FRAMES = 6000;
	private static final int MAX_PENDING_FRAMES = 200_000;
	private static final long RESET_CONFIRM_MS = 30_000L;

	private final AnalyserOptions options;
	private final ProfileStore store;
	private final GameSampler sampler = new GameSampler();

	private Recorder recorder;
	private ExecutorService writer;
	private boolean learning;
	private String task = "";
	private String sessionName;
	private int part;
	private int sessionFrames;
	private long lastSaveNanos;
	private boolean writeFailureShown;
	private long resetArmedUntil;
	private boolean paused;
	private volatile long profileBytes;
	private Runnable afterSave = () -> {
	};

	LearnRecorder(AnalyserOptions options, Path profileDir) {
		this.options = options;
		this.store = new ProfileStore(profileDir, Zmepeclient.LOGGER);
	}

	/** Runs on the writer thread after every save, so percentages can be refreshed. */
	void setAfterSave(Runnable afterSave) {
		this.afterSave = afterSave;
	}

	/** Hooks that stay registered for the whole run (Fabric cannot remove them). Each checks {@link #learning}. */
	void registerEvents() {
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> endSession());
		ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> {
			if (recorder != null) {
				recorder.event(GameEvent.Type.BLOCK_BREAK, id(BuiltInRegistries.BLOCK.getKey(state.getBlock())), 0, 0);
			}
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (recorder != null && level.isClientSide()) {
				recorder.event(GameEvent.Type.USE_BLOCK,
					id(BuiltInRegistries.BLOCK.getKey(level.getBlockState(hit.getBlockPos()).getBlock())), hand.ordinal(), 0);
			}
			return InteractionResult.PASS;
		});
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof AbstractContainerScreen<?>) {
				ScreenMouseEvents.beforeMouseClick(screen).register((s, event) -> onScreenClick(s, event.x(), event.y(), event.button()));
			}
		});
	}

	private void onScreenClick(Screen screen, double x, double y, int button) {
		if (recorder == null || !options.recordScreenClicks || screen.width <= 0 || screen.height <= 0) {
			return;
		}
		int px = (int) Math.max(0, Math.min(999, x / screen.width * 1000));
		int py = (int) Math.max(0, Math.min(999, y / screen.height * 1000));
		int packed = px | py << 10 | (button & 0xF) << 20 | (Minecraft.getInstance().hasShiftDown() ? 1 << 24 : 0);
		recorder.event(GameEvent.Type.SCREEN_CLICK, screen.getClass().getSimpleName(), packed, 0);
	}

	/** Starts recording under {@code taskLabel}. It records while the owner is in a world. */
	void startLearning(String taskLabel) {
		if (learning) {
			return;
		}
		learning = true;
		task = taskLabel;
		writeFailureShown = false;
		writer = Executors.newSingleThreadExecutor(runnable -> {
			Thread thread = new Thread(runnable, "zmepeclient-learn-writer");
			thread.setDaemon(true);
			return thread;
		});
		writer.execute(() -> profileBytes = store.totalBytes());
	}

	/** Stops recording and saves what is pending. With {@code wait} it also waits (at most 3 seconds) for the file. */
	void stopLearning(boolean wait) {
		if (!learning) {
			return;
		}
		learning = false;
		endSession();
		if (writer != null) {
			ExecutorService done = writer;
			writer = null;
			done.execute(afterSave);
			done.shutdown();
			if (wait) {
				try {
					done.awaitTermination(3, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
		}
	}

	private void tick(Minecraft mc) {
		if (!learning) {
			return;
		}
		if (mc.player == null || mc.level == null) {
			endSession();
			return;
		}
		if (recorder == null) {
			startSession();
		}
		if (mc.isPaused() || paused || mc.gui.screen() instanceof ZmepeScreen || mc.gui.screen() instanceof HudEditScreen) {
			return;
		}
		Frame frame = sampler.sample(mc);
		if (frame == null) {
			return;
		}
		recorder.frame(frame);
		sampler.detectEvents(mc, recorder);
		sessionFrames++;
		if (System.nanoTime() - lastSaveNanos >= options.autosaveSecondsClamped() * 1_000_000_000L) {
			flush(false);
		}
	}

	private void startSession() {
		recorder = new Recorder(CONFIRM_TICKS, MAX_EPISODE_FRAMES, MAX_PENDING_FRAMES);
		recorder.setTask(task);
		sampler.reset();
		sessionName = "session-" + System.currentTimeMillis();
		part = 0;
		sessionFrames = 0;
		lastSaveNanos = System.nanoTime();
	}

	/** Ends the running session and hands the data to the writer thread. */
	private void endSession() {
		if (recorder == null) {
			return;
		}
		flush(true);
		recorder = null;
	}

	private void flush(boolean includeOpen) {
		lastSaveNanos = System.nanoTime();
		List<Episode> episodes = recorder.takeFinished(includeOpen);
		if (episodes.isEmpty() || writer == null) {
			return;
		}
		String name = sessionName + "-" + (++part);
		long maxBytes = options.maxProfileBytes();
		writer.execute(() -> {
			boolean ok = store.saveSession(name, episodes);
			store.enforceCap(maxBytes);
			profileBytes = store.totalBytes();
			if (!ok) {
				Minecraft.getInstance().execute(this::showWriteFailure);
			}
		});
	}

	private void showWriteFailure() {
		if (!writeFailureShown) {
			writeFailureShown = true;
			Chat.send(Messages.learnWriteFailed());
		}
	}

	/** While paused (a feature is playing) nothing is recorded, so it never learns from its own play. */
	void setPaused(boolean paused) {
		if (this.paused && !paused) {
			sampler.reset();
		}
		this.paused = paused;
	}

	boolean isLearning() {
		return learning;
	}

	int sessionFrames() {
		return sessionFrames;
	}

	long profileBytes() {
		return profileBytes;
	}

	/** First call arms the reset, a second call within 30 seconds deletes the profile. Returns files deleted, or -1 when only armed. */
	int resetProfile() {
		long now = System.currentTimeMillis();
		if (now > resetArmedUntil) {
			resetArmedUntil = now + RESET_CONFIRM_MS;
			return -1;
		}
		resetArmedUntil = 0;
		int deleted = store.reset();
		profileBytes = 0;
		return deleted;
	}

	private static String id(Object identifier) {
		return identifier == null ? "" : identifier.toString();
	}
}
