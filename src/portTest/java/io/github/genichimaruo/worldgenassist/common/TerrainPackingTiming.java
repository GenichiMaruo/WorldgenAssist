package io.github.genichimaruo.worldgenassist.common;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

/** Single-thread time for preparing sections, including FFM and container serialization. */
public final class TerrainPackingTiming {
    private static volatile CompleteTerrainSectionStates consumed;

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        boolean rust = Boolean.getBoolean("worldgen_assist.rust_terrain");
        if (NativeTerrainPacking.available() != rust) throw new IllegalStateException("Unexpected packing backend");
        var samples = new CompleteTerrainData[16];
        var random = new Random(8675309);
        short[][] offsets = new short[24][0];
        for (int i = 0; i < samples.length; i++) {
            byte[] choices = new byte[384 * 256];
            for (int col = 0; col < 256; col++) {
                int surface = 164 + random.nextInt(32);
                for (int y = 0; y < surface; y++) choices[col * 384 + y] = (byte)(1 + random.nextInt(8));
            }
            samples[i] = new CompleteTerrainData(-64, 384, choices, new short[256], new short[256], offsets, new byte[32]);
        }
        double[] times = new double[9];
        for (int round = -8; round < times.length; round++) {
            long start = System.nanoTime();
            for (int i = 0; i < 256; i++) {
                // Bypass the per-result cache to measure one fresh preparation per chunk.
                consumed = CompleteTerrainSectionStates.prepare(samples[i % samples.length]);
            }
            if (round >= 0) times[round] = (System.nanoTime() - start) / 256_000.0;
        }
        Arrays.sort(times);
        System.out.printf(Locale.ROOT, "terrain_prepare backend=%s median_us=%.3f min_us=%.3f max_us=%.3f%n",
            rust ? "rust" : "java", times[4], times[0], times[8]);
    }
}
