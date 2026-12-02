package io.github.genichimaruo.worldgenassist.common;

import java.util.Arrays;
import java.util.Random;
import net.minecraft.util.SimpleBitStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "worldgen_assist.test_native_terrain", matches = "true")
class NativeTerrainPacking263Test {
	@Test void nativeMatchesVanillaPackingAcrossPaletteWidthsAndHeights() {
		assertTrue(NativeTerrainPacking.available(), "Bundled Rust library must load for this test");
		for (int height : new int[]{16, 48, 384}) {
			for (int colors : new int[]{1, 2, 15, 16, 17, 31, 32, 33, 50}) {
				byte[] choices = new byte[height * 256];
				var random = new Random(8675309L + colors);
				for (int i = 0; i < choices.length; i++) choices[i] = (byte) random.nextInt(colors);
				// Cross-section transitions from a mixed to a uniform palette and back.
				if (height > 16) for (int column = 0; column < 256; column++) {
					Arrays.fill(choices, column * height + 16, column * height + 32, (byte) 49);
				}
				var packed = NativeTerrainPacking.pack(choices, 50);
				assertNotNull(packed);
				for (int section = 0; section < height / 16; section++) {
					int[] lookup = new int[50], ids = new int[4096];
					Arrays.fill(lookup, -1);
					int count = 0;
					for (int i = 0; i < ids.length; i++) {
						int code = choices[(i % 256) * height + section * 16 + i / 256];
						if (lookup[code] == -1) {
							assertEquals(code, packed.code(section, count));
							lookup[code] = count++;
						}
						ids[i] = lookup[code];
					}
					assertEquals(count, packed.size(section));
					if (count > 1) {
						int bits = Math.max(4, Integer.SIZE - Integer.numberOfLeadingZeros(count - 1));
						assertArrayEquals(new SimpleBitStorage(bits, 4096, ids).getRaw(), packed.storage(section, bits).toArray());
					}
				}
			}
		}
	}

	@Test void nativeRejectsOutOfDomainCode() {
		assertTrue(NativeTerrainPacking.available());
		byte[] invalid = new byte[4096];
		invalid[4095] = (byte) 255;
		assertThrows(IllegalArgumentException.class, () -> NativeTerrainPacking.pack(invalid, 50));
	}
}
