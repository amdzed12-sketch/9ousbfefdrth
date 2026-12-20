package dev.zmepe.client.analyser;

/** Cleans up a task label typed by the owner. */
public final class TaskName {
	public static final int MAX_LENGTH = 60;

	private TaskName() {
	}

	/** Trims, collapses white space, drops control characters and limits the length. Empty means "no label". */
	public static String normalize(String raw) {
		if (raw == null) {
			return "";
		}
		String s = raw.replaceAll("\\p{Cntrl}", " ").trim().replaceAll("\\s+", " ");
		return s.length() <= MAX_LENGTH ? s : s.substring(0, MAX_LENGTH).trim();
	}
}
