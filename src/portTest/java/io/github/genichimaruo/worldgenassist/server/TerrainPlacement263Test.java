package io.github.genichimaruo.worldgenassist.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class TerrainPlacement263Test {
	@Test void fastAndSlowOwnersSelectDifferentRoutesAndRespectLocalLoad() {
		var fast = trained(20);
		var slow = trained(80);
		assertEquals(20, fast.waitMillis(false, 0, 0, 100));
		assertEquals(0, slow.waitMillis(false, 0, 0, 100));
		slow.recordLocal(4, 150);
		assertEquals(80, slow.waitMillis(false, 0, 4, 100));
		assertEquals(0, slow.waitMillis(false, 0, 0, 100));
	}

	@Test void pendingResultsUseConditionalRemainingTimeAndFallbackCost() {
		var model = trained(200);
		for (int i = 0; i < 4; i++) {
			model.recordReady(true, 10);
			model.recordReady(true, 90);
		}
		model.waitMillis(true, 0, 0, 100);
		model.waitMillis(true, 0, 0, 100);
		assertEquals(10, model.waitMillis(true, 0, 0, 100));
		assertEquals(0, model.waitMillis(true, 20, 0, 100));
		assertEquals(10, model.waitMillis(true, 80, 0, 100));
		assertEquals(0, model.waitMillis(true, 80, 0, 5));
		assertEquals(0, model.waitMillis(true, 95, 0, 100));
	}

	@Test void timeoutsDisplaceSuccessesAndPeriodicProbesCanRecover() {
		var model = trained(15);
		for (int i = 0; i < 32; i++) model.recordTimeout(false);
		for (int i = 2; i < 32; i++) assertEquals(0, model.waitMillis(false, 0, 0, 100));
		assertEquals(100, model.waitMillis(false, 0, 0, 100));
		for (int i = 0; i < 32; i++) model.recordReady(false, 8.25);
		assertEquals(0, model.waitMillis(false, 0, 0, 100));
		assertEquals(9, model.waitMillis(false, 0, 0, 100));
	}

	private static TerrainPlacement trained(double ready) {
		var model = new TerrainPlacement();
		model.recordLocal(0, 50);
		model.recordApply(5);
		for (int i = 0; i < 4; i++) model.recordReady(false, ready);
		assertEquals(100, model.waitMillis(false, 0, 0, 100));
		assertEquals(0, model.waitMillis(false, 0, 0, 100));
		return model;
	}

	@Test void slowWorkerCanPrefetchWithEnoughDependencyLead() {
		var model = trained(90);
		for (int i = 0; i < 4; i++) model.recordReady(true, 90);
		model.recordLead(2, 120);
		assertTrue(model.shouldPrefetch(2, 0, 0));
		assertTrue(model.shouldPrefetch(2, 20, 0));
		assertFalse(model.shouldPrefetch(2, 110, 0));
		assertTrue(model.shouldPrefetch(1, 110, 0));
	}

	@Test void selectedBudgetMatchesExhaustiveSearch() {
		var random = new java.util.Random(17);
		for (int trial = 0; trial < 200; trial++) {
			var model = new TerrainPlacement();
			int local = 10 + random.nextInt(90), apply = 1 + random.nextInt(20), age = random.nextInt(30);
			model.recordLocal(0, local);
			model.recordApply(apply);
			int[] arrivals = random.ints(16, 1, 151).toArray();
			for (int arrival : arrivals) model.recordReady(true, arrival);
			long best = 0, bestCost = Long.MAX_VALUE;
			for (int wait = 0; wait <= 100; wait++) {
				long cost = 0;
				for (int arrival : arrivals) if (arrival > age) {
					int residual = arrival - age;
					cost += residual <= wait ? residual + apply : wait + local;
				}
				if (cost < bestCost) { bestCost = cost; best = wait; }
			}
			model.waitMillis(true, age, 0, 100);
			model.waitMillis(true, age, 0, 100);
			assertEquals(best, model.waitMillis(true, age, 0, 100));
		}
	}
}
