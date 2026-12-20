package dev.zmepe.client.analyser;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.slf4j.Logger;

/**
 * The profile folder: one file per save. Writes go to a temp file first. One broken file never stops the others
 * from loading, and is never changed or deleted by loading. Methods never throw.
 */
public final class ProfileStore {
	public static final String EXTENSION = ".zpa";
	private static final long MAX_READ_BYTES = 200L * 1024 * 1024;

	public record Loaded(List<Episode> episodes, int skippedFiles) {
	}

	private final Path dir;
	private final Logger logger;

	public ProfileStore(Path dir, Logger logger) {
		this.dir = dir;
		this.logger = logger;
	}

	/** Saves the episodes (without noise) as {@code name.zpa}. Returns false if writing failed. */
	public boolean saveSession(String name, List<Episode> episodes) {
		List<Episode> useful = new ArrayList<>();
		for (Episode e : episodes) {
			if (!e.isNoise()) {
				useful.add(e);
			}
		}
		if (useful.isEmpty()) {
			return true;
		}
		String safe = name.replaceAll("[^A-Za-z0-9_-]", "_");
		Path target = dir.resolve(safe + EXTENSION);
		Path temp = dir.resolve(safe + EXTENSION + ".tmp");
		try {
			Files.createDirectories(dir);
			try (OutputStream out = Files.newOutputStream(temp)) {
				ProfileCodec.write(useful, out);
			}
			try {
				Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
			}
			return true;
		} catch (IOException | RuntimeException e) {
			logger.error("Could not save profile file {}", target, e);
			try {
				Files.deleteIfExists(temp);
			} catch (IOException ignored) {
				// nothing more to do
			}
			return false;
		}
	}

	public Loaded loadAll() {
		List<Episode> all = new ArrayList<>();
		int skipped = 0;
		for (Path file : files()) {
			try {
				if (Files.size(file) > MAX_READ_BYTES) {
					throw new IOException("file too large");
				}
				try (InputStream in = Files.newInputStream(file)) {
					all.addAll(ProfileCodec.read(in));
				}
			} catch (IOException | RuntimeException e) {
				skipped++;
				logger.warn("Skipping unreadable profile file {}: {}", file.getFileName(), e.toString());
			}
		}
		return new Loaded(all, skipped);
	}

	public long totalBytes() {
		long total = 0;
		for (Path file : files()) {
			total += size(file);
		}
		return total;
	}

	/** Deletes the oldest files until the profile fits in {@code maxBytes}. */
	public void enforceCap(long maxBytes) {
		List<Path> byAge = new ArrayList<>(files());
		byAge.sort(Comparator.comparingLong(ProfileStore::modified));
		long total = totalBytes();
		for (Path file : byAge) {
			if (total <= maxBytes) {
				return;
			}
			long size = size(file);
			try {
				Files.deleteIfExists(file);
				total -= size;
			} catch (IOException e) {
				logger.warn("Could not delete old profile file {}", file.getFileName(), e);
			}
		}
	}

	/** Deletes every profile file (and leftover temp files) but nothing else. Returns how many were deleted. */
	public int reset() {
		int deleted = 0;
		try (Stream<Path> stream = Files.exists(dir) ? Files.list(dir) : Stream.<Path>empty()) {
			for (Path p : (Iterable<Path>) stream::iterator) {
				String n = p.getFileName().toString();
				if (n.endsWith(EXTENSION) || n.endsWith(EXTENSION + ".tmp")) {
					try {
						Files.deleteIfExists(p);
						deleted++;
					} catch (IOException e) {
						logger.warn("Could not delete {}", n, e);
					}
				}
			}
		} catch (IOException e) {
			logger.warn("Could not list the profile folder", e);
		}
		return deleted;
	}

	private List<Path> files() {
		List<Path> list = new ArrayList<>();
		if (!Files.isDirectory(dir)) {
			return list;
		}
		try (Stream<Path> stream = Files.list(dir)) {
			stream.filter(p -> p.getFileName().toString().endsWith(EXTENSION)).sorted().forEach(list::add);
		} catch (IOException e) {
			logger.warn("Could not list the profile folder", e);
		}
		return list;
	}

	private static long size(Path p) {
		try {
			return Files.size(p);
		} catch (IOException e) {
			return 0;
		}
	}

	private static long modified(Path p) {
		try {
			return Files.getLastModifiedTime(p).toMillis();
		} catch (IOException e) {
			return 0;
		}
	}
}
