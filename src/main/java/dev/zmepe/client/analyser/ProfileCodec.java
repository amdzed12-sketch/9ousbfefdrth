package dev.zmepe.client.analyser;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Compressed binary format for profile files. Reading never trusts the data: counts and enums are checked. */
public final class ProfileCodec {
	static final int MAGIC = 0x5A504131; // "ZPA1"
	static final int VERSION = 2;
	private static final int MAX_EPISODES = 1_000_000;
	private static final int MAX_ITEMS = 100_000;

	private ProfileCodec() {
	}

	/** Writes everything and finishes the compressed stream. Does not close {@code out}. */
	public static void write(List<Episode> episodes, OutputStream out) throws IOException {
		GZIPOutputStream gzip = new GZIPOutputStream(out);
		DataOutputStream d = new DataOutputStream(gzip);
		d.writeInt(MAGIC);
		d.writeInt(VERSION);
		d.writeInt(episodes.size());
		for (Episode e : episodes) {
			writeKey(d, e.key());
			d.writeUTF(e.task());
			d.writeInt(e.frames().size());
			for (Frame f : e.frames()) {
				d.writeShort(f.controls());
				d.writeByte(f.hotbar());
				d.writeFloat(f.yawDelta());
				d.writeFloat(f.pitchDelta());
				writeContext(d, f.context());
			}
			d.writeInt(e.events().size());
			for (GameEvent ev : e.events()) {
				d.writeByte(ev.type().ordinal());
				d.writeInt(ev.tick());
				d.writeUTF(ev.a());
				d.writeInt(ev.b());
				d.writeInt(ev.c());
			}
		}
		d.flush();
		gzip.finish();
	}

	/** Throws IOException for anything that is not a complete, valid profile of a supported version. */
	public static List<Episode> read(InputStream in) throws IOException {
		DataInputStream d = new DataInputStream(new GZIPInputStream(in));
		if (d.readInt() != MAGIC) {
			throw new IOException("not a profile file");
		}
		int version = d.readInt();
		if (version != VERSION) {
			throw new IOException("unsupported profile version " + version);
		}
		int count = checkCount(d.readInt(), MAX_EPISODES);
		List<Episode> episodes = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			EpisodeKey key = readKey(d);
			String task = d.readUTF();
			int frameCount = checkCount(d.readInt(), MAX_ITEMS);
			List<Frame> frames = new ArrayList<>();
			for (int j = 0; j < frameCount; j++) {
				int controls = d.readUnsignedShort();
				int hotbar = d.readUnsignedByte();
				float yaw = d.readFloat();
				float pitch = d.readFloat();
				frames.add(new Frame(controls, hotbar, yaw, pitch, readContext(d)));
			}
			int eventCount = checkCount(d.readInt(), MAX_ITEMS);
			List<GameEvent> events = new ArrayList<>();
			for (int j = 0; j < eventCount; j++) {
				int type = d.readUnsignedByte();
				if (type >= GameEvent.Type.values().length) {
					throw new IOException("bad event type " + type);
				}
				events.add(new GameEvent(GameEvent.Type.values()[type], d.readInt(), d.readUTF(), d.readInt(), d.readInt()));
			}
			episodes.add(new Episode(key, task, frames, events));
		}
		// Reading to the end also checks the compressed stream's checksum, so cut-off files are rejected.
		if (d.read() != -1) {
			throw new IOException("unexpected data after the profile");
		}
		return episodes;
	}

	private static int checkCount(int n, int max) throws IOException {
		if (n < 0 || n > max) {
			throw new IOException("bad count " + n);
		}
		return n;
	}

	private static void writeKey(DataOutputStream d, EpisodeKey k) throws IOException {
		d.writeByte(k.kind().ordinal());
		d.writeUTF(k.targetId());
		d.writeUTF(k.screen());
		d.writeUTF(k.heldItem());
	}

	private static EpisodeKey readKey(DataInputStream d) throws IOException {
		return new EpisodeKey(readKind(d), d.readUTF(), d.readUTF(), d.readUTF());
	}

	private static void writeContext(DataOutputStream d, Context c) throws IOException {
		d.writeByte(c.kind().ordinal());
		d.writeUTF(c.targetId());
		d.writeByte(c.distance());
		d.writeUTF(c.heldItem());
		d.writeByte(c.health());
		d.writeUTF(c.screen());
		d.writeBoolean(c.containerNearby());
		d.writeByte(c.gameMode());
	}

	private static Context readContext(DataInputStream d) throws IOException {
		TargetKind kind = readKind(d);
		String target = d.readUTF();
		int distance = d.readUnsignedByte();
		String held = d.readUTF();
		int health = d.readUnsignedByte();
		String screen = d.readUTF();
		boolean container = d.readBoolean();
		int mode = d.readUnsignedByte();
		return new Context(kind, target, distance, held, health, screen, container, mode);
	}

	private static TargetKind readKind(DataInputStream d) throws IOException {
		int kind = d.readUnsignedByte();
		if (kind >= TargetKind.values().length) {
			throw new IOException("bad target kind " + kind);
		}
		return TargetKind.values()[kind];
	}
}
