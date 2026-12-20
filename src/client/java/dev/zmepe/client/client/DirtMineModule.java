package dev.zmepe.client.client;

import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.zmepe.client.Zmepeclient;
import dev.zmepe.client.analyser.ProfileStore;
import dev.zmepe.client.autopilot.Action;
import dev.zmepe.client.autopilot.ModelBuilder;
import dev.zmepe.client.autopilot.Planner;
import dev.zmepe.client.autopilot.PlannerOptions;
import dev.zmepe.client.autopilot.PlannerView;
import dev.zmepe.client.autopilot.SkillModel;
import dev.zmepe.client.autopilot.Tuning;
import dev.zmepe.client.config.DirtMineOptions;
import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 * Mines dirt and grass blocks around the player: mines what is in reach, walks on while mining, walks to dirt in
 * sight, and walks in a circle when there is none. It works with no recordings; what the owner recorded with the
 * Learn button (task "dirt") only tunes how it moves. It presses the game's own keys and turns the player, and stops
 * itself on anything unusual. See docs/modules/dirt_mine.md.
 */
final class DirtMineModule extends ZmepeModule implements Learnable {
	static final String ID = "dirt_mine";
	static final String TASK = "dirt";

	private final DirtMineOptions options;
	private final ProfileStore store;
	private final LearnRecorder recorder;
	private final Runnable saveConfig;
	private final WorldView world = new WorldView();
	private final InputDriver driver = new InputDriver();

	private Runnable stopper = () -> {
	};
	private boolean running;
	private int generation;
	private Planner planner;
	private ExecutorService loader;
	private boolean stopping;
	private volatile int percent = -1;

	DirtMineModule(DirtMineOptions options, Path profileDir, LearnRecorder recorder, Runnable saveConfig) {
		super(ID, ModuleCategory.MINING, Messages.DIRT_MINE_NAME, Messages.DIRT_MINE_DESCRIPTION);
		this.options = options;
		this.store = new ProfileStore(profileDir, Zmepeclient.LOGGER);
		this.recorder = recorder;
		this.saveConfig = saveConfig;
		recorder.setAfterSave(this::computePercent);
	}

	/** How the module switches itself off (through the module manager, so the chat line and saved state follow). */
	void setStopper(Runnable stopper) {
		this.stopper = stopper;
	}

	void registerEvents() {
		ClientTickEvents.START_CLIENT_TICK.register(this::tick);
	}

	@Override
	protected void onEnable() {
		stopping = false;
		world.reset();
		planner = new Planner(Tuning.DEFAULTS, new PlannerOptions(options.stopHealthPercentClamped(), options.maxTicks()),
			System.nanoTime());
		planner.setSmoothness(options.smoothnessClamped());
		running = true;
		int mine = ++generation;
		recorder.setPaused(true);
		loader = Executors.newSingleThreadExecutor(runnable -> {
			Thread thread = new Thread(runnable, "zmepeclient-dirtmine-loader");
			thread.setDaemon(true);
			return thread;
		});
		loader.execute(() -> {
			SkillModel model = null;
			try {
				model = ModelBuilder.build(TASK, store.loadAll().episodes());
			} catch (RuntimeException e) {
				Zmepeclient.LOGGER.error("Could not build the Dirt Mine model", e);
			}
			SkillModel built = model;
			Minecraft.getInstance().execute(() -> modelReady(mine, built));
		});
	}

	@Override
	protected void onDisable() {
		running = false;
		generation++;
		planner = null;
		driver.releaseAll(Minecraft.getInstance());
		recorder.setPaused(false);
		if (loader != null) {
			loader.shutdownNow();
			loader = null;
		}
	}

	/** The model arrives a moment after the start; the planner switches from the defaults to the learned values. */
	private void modelReady(int mine, SkillModel model) {
		if (mine != generation || !running || planner == null) {
			return;
		}
		if (model == null) {
			return;
		}
		percent = model.readinessPercent();
		planner.setTuning(model.tuning());
		Chat.send(Messages.dirtMineReady(percent));
	}

	private void tick(Minecraft mc) {
		if (!isEnabled() || !running || planner == null) {
			return;
		}
		try {
			if (mc.player == null || mc.level == null) {
				stop(Messages.stopLeftWorld());
				return;
			}
			if (!mc.player.isAlive()) {
				stop(Messages.stopDied());
				return;
			}
			if (mc.isPaused()) {
				return;
			}
			PlannerView view = world.build(mc, options.reachClamped(), options.searchRadiusClamped());
			Action action = planner.plan(view);
			if (action.isStop()) {
				stop(action.stopReason());
			} else {
				driver.apply(mc, action);
			}
		} catch (Throwable t) {
			Zmepeclient.LOGGER.error("Dirt Mine error", t);
			stop("an error happened (see the game log)");
		}
	}

	/** Lets go of every key, tells the owner why, and switches the module off. */
	private void stop(String reason) {
		if (stopping) {
			return;
		}
		stopping = true;
		driver.releaseAll(Minecraft.getInstance());
		Chat.send(Messages.dirtMineStopped(reason));
		stopper.run();
	}

	// Smoothness slider (0 quick, 100 calm)

	int smoothness() {
		return options.smoothnessClamped();
	}

	void setSmoothness(int percent) {
		options.smoothness = Math.max(0, Math.min(100, percent));
		if (planner != null) {
			planner.setSmoothness(options.smoothness);
		}
	}

	void saveSmoothness() {
		saveConfig.run();
	}

	// Learnable

	@Override
	public String learnName() {
		return Messages.DIRT_MINE_NAME;
	}

	@Override
	public int learnPercent() {
		return percent;
	}

	@Override
	public boolean isLearning() {
		return recorder.isLearning();
	}

	@Override
	public void toggleLearning() {
		if (recorder.isLearning()) {
			recorder.stopLearning(false);
			Chat.send(Messages.learningToggled(Messages.DIRT_MINE_NAME, false));
		} else {
			recorder.startLearning(TASK);
			Chat.send(Messages.learningToggled(Messages.DIRT_MINE_NAME, true));
		}
	}

	@Override
	public void refreshPercent() {
		ExecutorService once = Executors.newSingleThreadExecutor(runnable -> {
			Thread thread = new Thread(runnable, "zmepeclient-dirtmine-percent");
			thread.setDaemon(true);
			return thread;
		});
		once.execute(this::computePercent);
		once.shutdown();
	}

	/** Reads the saved profile and updates the percentage. Runs on a background thread. */
	private void computePercent() {
		try {
			percent = ModelBuilder.build(TASK, store.loadAll().episodes()).readinessPercent();
		} catch (RuntimeException e) {
			Zmepeclient.LOGGER.error("Could not compute the Learn percentage", e);
		}
	}
}
