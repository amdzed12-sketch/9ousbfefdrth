package dev.zmepe.client.client;

/** A feature that can learn from the owner. The menu shows a small Learn button with a percentage for it. */
interface Learnable {
	String learnName();

	/** How much of the owner's style was learned (0 to 100), or -1 while it is not known yet. */
	int learnPercent();

	boolean isLearning();

	void toggleLearning();

	/** Recalculates the percentage in the background. */
	void refreshPercent();
}
