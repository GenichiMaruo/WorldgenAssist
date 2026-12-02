package io.github.genichimaruo.worldgenassist.server;

import java.util.Arrays;

/** Empirical minimum expected TERRAIN completion time for one owner and generation context.
 * All times are wall-clock milliseconds, including executor queues. Zero budget selects local. */
final class TerrainPlacement {
	private static final int HISTORY = 32;
	private final Samples direct = new Samples();
	private final Samples ahead = new Samples();
	private final double[] localByLoad = new double[8];
	private double local, apply;
	private final int[] decisions = new int[2];
	private final double[] hintLead = new double[3];
	private int aheadCandidates;

	synchronized void recordLead(int hint, double millis) { hintLead[hint] = update(hintLead[hint], millis); }

	synchronized boolean shouldPrefetch(int hint, double age, int localInFlight) {
		if (ahead.size < 4 || hintLead[hint] == 0 || local == 0 || apply == 0 || (aheadCandidates++ & 31) == 0) return true;
		double timeUntilDemand = Math.max(0, hintLead[hint] - age);
		double ready = ahead.sorted[ahead.size / 2];
		return Math.max(0, ready - timeUntilDemand) + apply < localEstimate(localInFlight);
	}

	synchronized void recordLocal(int inFlight, double millis) {
		local = update(local, millis);
		int bucket = bucket(inFlight);
		localByLoad[bucket] = update(localByLoad[bucket], millis);
	}

	synchronized void recordApply(double millis) { apply = update(apply, millis); }

	synchronized void recordReady(boolean speculative, double millis) {
		if (millis > 0 && Double.isFinite(millis)) (speculative ? ahead : direct).add(millis);
	}

	synchronized void recordTimeout(boolean speculative) {
		(speculative ? ahead : direct).add(Double.POSITIVE_INFINITY);
	}

	synchronized long waitMillis(boolean speculative, double age, int localInFlight, long maximum) {
		Samples samples = speculative ? ahead : direct;
		int sequence = decisions[speculative ? 1 : 0]++;
		// Keep sampling both alternatives even after a load or bandwidth change.
		if ((sequence & 31) == 0) return maximum;
		if ((sequence & 31) == 1) return 0;
		if (samples.size < 4 || local == 0 || apply == 0) return (sequence & 1) == 0 ? maximum : 0;

		return samples.bestWait(age, localEstimate(localInFlight), apply, maximum);
	}

	private double localEstimate(int inFlight) {
		double measured = localByLoad[bucket(inFlight)];
		return measured > 0 ? measured : local;
	}
	private static int bucket(int active) {
		return Math.min(7, Integer.SIZE - Integer.numberOfLeadingZeros(active));
	}

	private static double update(double old, double sample) {
		if (!(sample > 0) || !Double.isFinite(sample)) return old;
		return old == 0 ? sample : old + (sample - old) / 8;
	}

	private static final class Samples {
		final double[] history = new double[HISTORY];
		final double[] sorted = new double[HISTORY];
		int size, next;

		void add(double time) {
			history[next] = time;
			next = (next + 1) % HISTORY;
			size = Math.min(HISTORY, size + 1);
			System.arraycopy(history, 0, sorted, 0, size);
			Arrays.sort(sorted, 0, size);
		}

		long bestWait(double age, double local, double apply, long maximum) {
			// Condition on this request still being unfinished. Between consecutive
			// observed completion times, waiting longer can only increase cost.
			int first = 0;
			while (first < size && sorted[first] <= age) first++;
			int count = size - first;
			double best = count * local, completedCost = 0;
			long budget = 0;
			for (int i = first; i < size; i++) {
				double residual = sorted[i] - age;
				if (residual > maximum) break;
				completedCost += residual + apply;
				long wait = (long) Math.ceil(residual);
				double cost = completedCost + (size - i - 1) * (wait + local);
				if (cost < best) {
					best = cost;
					budget = wait;
				}
			}
			return budget;
		}
	}
}
