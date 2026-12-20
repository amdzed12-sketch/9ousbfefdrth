package dev.zmepe.client.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RateCounterTest {
	@Test
	void reportsEventsPerSecond() {
		RateCounter counter = new RateCounter(500_000_000L);
		long frame = 1_000_000_000L / 60;
		for (int i = 0; i < 120; i++) {
			counter.event(i * frame);
		}
		assertEquals(60, counter.rate(), 1);
	}

	@Test
	void zeroBeforeFirstWindowAndAfterReset() {
		RateCounter counter = new RateCounter(500_000_000L);
		counter.event(0);
		assertEquals(0, counter.rate());
		for (int i = 0; i < 100; i++) {
			counter.event(i * 10_000_000L);
		}
		counter.reset();
		assertEquals(0, counter.rate());
	}
}
