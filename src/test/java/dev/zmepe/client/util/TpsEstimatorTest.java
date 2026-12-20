package dev.zmepe.client.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TpsEstimatorTest {
	private static final long TICK_NANOS = 50_000_000L;

	@Test
	void emptyUntilEnoughSamples() {
		TpsEstimator estimator = new TpsEstimator();
		assertTrue(estimator.tps().isEmpty());
		for (int i = 0; i < 20; i++) {
			estimator.sample(i, i * TICK_NANOS);
		}
		assertTrue(estimator.tps().isEmpty());
	}

	@Test
	void steadyTwentyTicksPerSecond() {
		TpsEstimator estimator = new TpsEstimator();
		for (int i = 0; i < 200; i++) {
			estimator.sample(i, i * TICK_NANOS);
		}
		assertEquals(20.0, estimator.tps().orElseThrow(), 0.05);
	}

	@Test
	void slowServerIsReportedFromTheCorrections() {
		TpsEstimator estimator = new TpsEstimator();
		long gameTime = 0;
		for (int i = 0; i < 400; i++) {
			gameTime++;
			if (i % 20 == 19) {
				gameTime -= 2; // the server's update says it is 2 ticks behind the client's count
			}
			estimator.sample(gameTime, i * TICK_NANOS);
		}
		assertEquals(18.0, estimator.tps().orElseThrow(), 0.3);
	}

	@Test
	void neverAboveTwenty() {
		TpsEstimator estimator = new TpsEstimator();
		long gameTime = 0;
		for (int i = 0; i < 400; i++) {
			gameTime += (i % 20 == 19) ? 3 : 1;
			estimator.sample(gameTime, i * TICK_NANOS);
		}
		assertEquals(20.0, estimator.tps().orElseThrow(), 0.0001);
	}

	@Test
	void bigJumpOrWorldChangeResets() {
		TpsEstimator estimator = new TpsEstimator();
		for (int i = 0; i < 200; i++) {
			estimator.sample(i, i * TICK_NANOS);
		}
		estimator.sample(100_000, 200 * TICK_NANOS);
		assertTrue(estimator.tps().isEmpty());
		estimator.sample(5, 201 * TICK_NANOS);
		assertTrue(estimator.tps().isEmpty());
	}

	@Test
	void smallBackwardCorrectionDoesNotReset() {
		TpsEstimator estimator = new TpsEstimator();
		for (int i = 0; i < 100; i++) {
			estimator.sample(i, i * TICK_NANOS);
		}
		estimator.sample(95, 100 * TICK_NANOS);
		assertTrue(estimator.tps().isPresent());
	}
}
