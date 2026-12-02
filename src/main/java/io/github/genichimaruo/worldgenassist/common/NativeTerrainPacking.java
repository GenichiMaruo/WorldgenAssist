package io.github.genichimaruo.worldgenassist.common;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.stream.LongStream;
import static java.lang.foreign.ValueLayout.*;

/** Optional, synchronous bulk conversion. All world access stays in Java. */
final class NativeTerrainPacking {
	private static final System.Logger LOG = System.getLogger("worldgen_assist");
	private static final MethodHandle PACK = load();

	private static MethodHandle load() {
		if (!Boolean.parseBoolean(System.getProperty("worldgen_assist.rust_terrain", "true"))) return null;
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String platform = os.startsWith("windows") ? "windows" : os.startsWith("linux") ? "linux" : os.startsWith("mac") ? "macos" : "";
		String arch = switch (System.getProperty("os.arch", "")) {
			case "x86_64", "amd64" -> "x86_64";
			case "aarch64", "arm64" -> "aarch64";
			default -> "";
		};
		String name = System.mapLibraryName("worldgen_assist_terrain");
		String resource = "/natives/" + platform + "-" + arch + "/" + name;
		try (var input = NativeTerrainPacking.class.getResourceAsStream(resource)) {
			if (input == null) return null;
			var path = Files.createTempFile("worldgen-assist-terrain-", name.substring(name.lastIndexOf('.')));
			path.toFile().deleteOnExit();
			Files.copy(input, path, StandardCopyOption.REPLACE_EXISTING);
			var library = SymbolLookup.libraryLookup(path, Arena.global());
			var signature = FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT);
			var handle = Linker.nativeLinker().downcallHandle(library.findOrThrow("wga_pack_terrain_v1"), signature);
			LOG.log(System.Logger.Level.INFO, "[CAWG] Rust terrain packing active on {0}-{1}", platform, arch);
			return handle;
		} catch (IOException | RuntimeException | LinkageError e) {
			LOG.log(System.Logger.Level.WARNING, "[CAWG] Could not load Rust terrain packing, using Java", e);
			return null;
		}
	}

	static boolean available() { return PACK != null; }

	static Packed pack(byte[] choices, int domain) {
		if (!available() || domain < 1 || domain > 255) return null;
		int sections = choices.length / 4096;
		int maxBits = Math.max(4, Integer.SIZE - Integer.numberOfLeadingZeros(domain - 1));
		int stride = Math.ceilDiv(4096, 64 / maxBits);
		int paletteLength = sections * (domain + 1);
		int wordCount = sections * stride;
		try (var arena = Arena.ofConfined()) {
			var source = arena.allocateFrom(JAVA_BYTE, choices);
			var palette = arena.allocate(paletteLength);
			var words = arena.allocate(JAVA_LONG, wordCount);
			int status;
			try {
				status = (int) PACK.invokeExact(source, choices.length, domain, palette, paletteLength, words, wordCount);
			} catch (RuntimeException | Error e) { throw e; }
			catch (Throwable e) { throw new IllegalStateException("Rust terrain invocation failed", e); }
			if (status != 0) throw new IllegalArgumentException("Invalid terrain packing buffers");
			return new Packed(palette.toArray(JAVA_BYTE), words.toArray(JAVA_LONG), domain + 1, stride);
		}
	}

	record Packed(byte[] palette, long[] words, int paletteStride, int wordStride) {
		int size(int section) { return Byte.toUnsignedInt(palette[section * paletteStride]); }
		int code(int section, int entry) { return Byte.toUnsignedInt(palette[section * paletteStride + 1 + entry]); }
		LongStream storage(int section, int bits) {
			return java.util.Arrays.stream(words, section * wordStride, section * wordStride + Math.ceilDiv(4096, 64 / bits));
		}
	}
}
