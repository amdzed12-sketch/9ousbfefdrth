package dev.zmepe.client.analyser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.helpers.NOPLogger;

class AnalyserCoreTest {
	static Context ctx(String target, String screen) {
		return new Context(target == null ? TargetKind.NONE : TargetKind.BLOCK, target == null ? "" : target,
			6, "minecraft:diamond_pickaxe", 3, screen == null ? "" : screen, false, 0);
	}

	static Frame frame(Context c) {
		return new Frame(Controls.FORWARD | Controls.ATTACK, 2, 1.5f, -0.5f, c);
	}

	@Test
	void sameContextStaysOneEpisode() {
		EpisodeBuilder b = new EpisodeBuilder(10, 6000);
		for (int i = 0; i < 100; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		List<Episode> done = b.finishAll();
		assertEquals(1, done.size());
		assertEquals(100, done.get(0).frames().size());
	}

	@Test
	void shortBlipDoesNotSplit() {
		EpisodeBuilder b = new EpisodeBuilder(10, 6000);
		for (int i = 0; i < 50; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		for (int i = 0; i < 3; i++) {
			b.frame(frame(ctx("minecraft:chest", null)));
		}
		for (int i = 0; i < 50; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		List<Episode> done = b.finishAll();
		assertEquals(1, done.size());
		assertEquals(103, done.get(0).frames().size());
	}

	@Test
	void lastingChangeSplitsAndKeepsChangedFramesInNewEpisode() {
		EpisodeBuilder b = new EpisodeBuilder(10, 6000);
		for (int i = 0; i < 50; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		for (int i = 0; i < 30; i++) {
			b.frame(frame(ctx("minecraft:chest", "ContainerScreen")));
		}
		for (int i = 0; i < 40; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		List<Episode> done = b.finishAll();
		assertEquals(3, done.size());
		assertEquals(50, done.get(0).frames().size());
		assertEquals(30, done.get(1).frames().size());
		assertEquals(40, done.get(2).frames().size());
		assertEquals("minecraft:chest", done.get(1).key().targetId());
	}

	@Test
	void eventsAttachToCurrentEpisode() {
		EpisodeBuilder b = new EpisodeBuilder(10, 6000);
		b.frame(frame(ctx("minecraft:stone", null)));
		b.event(new GameEvent(GameEvent.Type.BLOCK_BREAK, 0, "minecraft:stone", 0, 0));
		List<Episode> done = b.finishAll();
		assertEquals(1, done.get(0).events().size());
	}

	@Test
	void episodeLengthIsCapped() {
		EpisodeBuilder b = new EpisodeBuilder(10, 100);
		for (int i = 0; i < 250; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		List<Episode> done = b.finishAll();
		assertEquals(3, done.size());
		assertTrue(done.stream().allMatch(e -> e.frames().size() <= 100));
	}

	@Test
	void codecRoundTrips() throws Exception {
		EpisodeBuilder b = new EpisodeBuilder(10, 6000);
		for (int i = 0; i < 20; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		b.event(new GameEvent(GameEvent.Type.SCREEN_CLICK, 3, "ContainerScreen", 1, 0));
		List<Episode> in = b.finishAll();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ProfileCodec.write(in, out);
		List<Episode> back = ProfileCodec.read(new ByteArrayInputStream(out.toByteArray()));
		assertEquals(in, back);
	}

	@Test
	void codecRejectsGarbageAndNewerVersions() throws Exception {
		assertThrowsIo(() -> ProfileCodec.read(new ByteArrayInputStream(new byte[] {1, 2, 3, 4, 5})));
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ProfileCodec.write(List.of(), out);
		byte[] bytes = out.toByteArray();
		// Truncated gzip data must fail cleanly, not hang or run out of memory.
		byte[] cut = java.util.Arrays.copyOf(bytes, bytes.length - 6);
		assertThrowsIo(() -> ProfileCodec.read(new ByteArrayInputStream(cut)));
	}

	interface IoCall {
		void run() throws Exception;
	}

	static void assertThrowsIo(IoCall call) {
		try {
			call.run();
		} catch (java.io.IOException expected) {
			return;
		} catch (Exception other) {
			throw new AssertionError("expected IOException, got " + other, other);
		}
		throw new AssertionError("expected IOException");
	}

	@Test
	void storeSavesLoadsAndSkipsBrokenFiles(@TempDir Path dir) throws Exception {
		ProfileStore store = new ProfileStore(dir, NOPLogger.NOP_LOGGER);
		EpisodeBuilder b = new EpisodeBuilder(10, 6000);
		for (int i = 0; i < 100; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		assertTrue(store.saveSession("session-1", b.finishAll()));
		Files.writeString(dir.resolve("session-2" + ProfileStore.EXTENSION), "not a profile");
		ProfileStore.Loaded loaded = store.loadAll();
		assertEquals(1, loaded.episodes().size());
		assertEquals(1, loaded.skippedFiles());
		assertTrue(Files.exists(dir.resolve("session-2" + ProfileStore.EXTENSION)), "broken file is left untouched");
	}

	@Test
	void storeDropsNoiseEpisodes(@TempDir Path dir) {
		ProfileStore store = new ProfileStore(dir, NOPLogger.NOP_LOGGER);
		EpisodeBuilder b = new EpisodeBuilder(10, 6000);
		for (int i = 0; i < 5; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		assertTrue(store.saveSession("noise", b.finishAll()));
		assertEquals(0, store.loadAll().episodes().size());
	}

	@Test
	void capDeletesOldestFilesFirst(@TempDir Path dir) throws Exception {
		ProfileStore store = new ProfileStore(dir, NOPLogger.NOP_LOGGER);
		for (int s = 0; s < 3; s++) {
			EpisodeBuilder b = new EpisodeBuilder(10, 6000);
			for (int i = 0; i < 400; i++) {
				b.frame(new Frame(i, i % 9, i * 0.37f, i * 0.11f, ctx("minecraft:stone" + (i % 7), null)));
			}
			assertTrue(store.saveSession("s" + s, b.finishAll()));
			Files.setLastModifiedTime(dir.resolve("s" + s + ProfileStore.EXTENSION),
				java.nio.file.attribute.FileTime.fromMillis(1_000_000L * (s + 1)));
		}
		long total = store.totalBytes();
		long one = Files.size(dir.resolve("s2" + ProfileStore.EXTENSION));
		store.enforceCap(one + 1);
		assertTrue(store.totalBytes() <= one + 1);
		assertTrue(Files.exists(dir.resolve("s2" + ProfileStore.EXTENSION)), "newest file survives");
		assertFalse(Files.exists(dir.resolve("s0" + ProfileStore.EXTENSION)), "oldest file is dropped");
		assertTrue(total > store.totalBytes());
	}

	@Test
	void resetDeletesOnlyProfileFiles(@TempDir Path dir) throws Exception {
		ProfileStore store = new ProfileStore(dir, NOPLogger.NOP_LOGGER);
		Files.writeString(dir.resolve("a" + ProfileStore.EXTENSION), "x");
		Files.writeString(dir.resolve("keep.txt"), "x");
		store.reset();
		assertFalse(Files.exists(dir.resolve("a" + ProfileStore.EXTENSION)));
		assertTrue(Files.exists(dir.resolve("keep.txt")));
	}

	@Test
	void recorderBoundsMemory() {
		Recorder r = new Recorder(10, 100, 500);
		for (int i = 0; i < 5000; i++) {
			r.frame(frame(ctx("minecraft:b" + (i / 150), null)));
		}
		assertTrue(r.pendingFrames() <= 500 + 100, "pending frames stay near the cap, was " + r.pendingFrames());
	}

	@Test
	void recorderTakeFinishedKeepsOpenEpisodeUnlessAsked() {
		Recorder r = new Recorder(10, 6000, 100_000);
		for (int i = 0; i < 50; i++) {
			r.frame(frame(ctx("minecraft:stone", null)));
		}
		assertEquals(0, r.takeFinished(false).size());
		assertEquals(1, r.takeFinished(true).size());
		assertEquals(0, r.takeFinished(true).size());
	}

	@Test
	void healthAndDistanceBuckets() {
		assertEquals(0, Buckets.health(0f, 20f));
		assertEquals(3, Buckets.health(20f, 20f));
		assertEquals(1, Buckets.health(8f, 20f));
		assertEquals(0, Buckets.health(1f, 0f));
		assertEquals(0, Buckets.distance(0.2));
		assertEquals(127, Buckets.distance(1e9));
	}

	@Test
	void controlBitsCombine() {
		int bits = Controls.of(true, false, false, false, true, false, false, true, false);
		assertTrue((bits & Controls.FORWARD) != 0);
		assertTrue((bits & Controls.JUMP) != 0);
		assertTrue((bits & Controls.ATTACK) != 0);
		assertEquals(0, bits & Controls.USE);
	}

	@Test
	void taskLabelIsCarriedAndChangingItEndsTheEpisode() {
		EpisodeBuilder b = new EpisodeBuilder(10, 6000);
		b.setTask("gemstone powder mine");
		for (int i = 0; i < 30; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		b.setTask("");
		for (int i = 0; i < 30; i++) {
			b.frame(frame(ctx("minecraft:stone", null)));
		}
		List<Episode> done = b.finishAll();
		assertEquals(2, done.size());
		assertEquals("gemstone powder mine", done.get(0).task());
		assertEquals("", done.get(1).task());
	}

	@Test
	void taskSurvivesTheFile() throws Exception {
		EpisodeBuilder b = new EpisodeBuilder(10, 6000);
		b.setTask("farm");
		for (int i = 0; i < 20; i++) {
			b.frame(frame(ctx("minecraft:wheat", null)));
		}
		List<Episode> in = b.finishAll();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ProfileCodec.write(in, out);
		assertEquals("farm", ProfileCodec.read(new ByteArrayInputStream(out.toByteArray())).get(0).task());
	}

	@Test
	void taskNamesAreCleaned() {
		assertEquals("gemstone powder mine", TaskName.normalize("  gemstone   powder\tmine \n"));
		assertEquals("", TaskName.normalize(null));
		assertEquals("", TaskName.normalize("   "));
		assertEquals(60, TaskName.normalize("x".repeat(200)).length());
	}
}
