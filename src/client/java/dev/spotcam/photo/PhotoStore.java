package dev.spotcam.photo;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.regex.Pattern;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Keeps small copies of the reference pictures on this computer and loads them for drawing. Nothing is ever sent. */
public final class PhotoStore {
	private static final Logger LOGGER = LoggerFactory.getLogger("spotcam");
	private static final Pattern OWN_FILE = Pattern.compile("[0-9a-f]{16}\\.png");
	private static final long MAX_FILE_BYTES = 40L * 1024 * 1024;
	private static final int MAX_SOURCE_SIDE = 12000;
	private static final int MAX_SIDE = 1024;
	private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("spotcam-photos");
	/** Null values are pictures that could not be loaded, so they are not tried again every frame. */
	private static final Map<String, @Nullable Texture> TEXTURES = new HashMap<>();

	private PhotoStore() {
	}

	public record Texture(GpuTexture texture, GpuTextureView view, int width, int height) {
		void close() {
			this.view.close();
			this.texture.close();
		}
	}

	/** Settings files can be edited by hand, so only names this class made itself are ever opened or deleted. */
	static boolean isOwnFile(final @Nullable String name) {
		return name != null && OWN_FILE.matcher(name).matches();
	}

	/** Copies a picture into the mod's folder, scaled down to a sensible size. */
	public static SpotPhoto add(final Path source) throws IOException {
		if (!Files.isRegularFile(source) || Files.size(source) > MAX_FILE_BYTES) {
			throw new IOException("Not a picture file, or too big");
		}

		byte[] bytes = Files.readAllBytes(source);
		String name = nameFor(bytes);
		Path copy = FOLDER.resolve(name);
		if (!Files.exists(copy)) {
			Files.createDirectories(FOLDER);
			try (NativeImage image = shrink(decode(bytes))) {
				image.writeToFile(copy);
			}
		}

		return new SpotPhoto(name);
	}

	public static @Nullable Texture texture(final SpotPhoto photo) {
		String key = photo.file + "/" + photo.turns;
		if (TEXTURES.containsKey(key)) {
			return TEXTURES.get(key);
		}

		Texture texture = null;
		if (photo.isValid()) {
			try (NativeImage image = turn(decode(Files.readAllBytes(FOLDER.resolve(photo.file))), photo.turns)) {
				var device = RenderSystem.getDevice();
				GpuTexture gpu = device.createTexture(
					"spotcam photo", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, image.getWidth(), image.getHeight(), 1, 1
				);
				image.writeToGpuTexture(device.createCommandEncoder(), gpu);
				texture = new Texture(gpu, device.createTextureView(gpu), image.getWidth(), image.getHeight());
			} catch (IOException e) {
				LOGGER.warn("Could not load the reference picture {}", photo.file, e);
			}
		}

		TEXTURES.put(key, texture);
		return texture;
	}

	/** Frees a picture that no camera uses any more, on the graphics card and on disk. */
	public static void forget(final String file) {
		unload(file);
		if (isOwnFile(file)) {
			try {
				Files.deleteIfExists(FOLDER.resolve(file));
			} catch (IOException e) {
				LOGGER.warn("Could not delete the reference picture {}", file, e);
			}
		}
	}

	public static void unloadAll() {
		TEXTURES.values().forEach(texture -> {
			if (texture != null) texture.close();
		});
		TEXTURES.clear();
	}

	private static void unload(final String file) {
		TEXTURES.entrySet().removeIf(entry -> {
			boolean match = entry.getKey().startsWith(file + "/");
			if (match && entry.getValue() != null) entry.getValue().close();
			return match;
		});
	}

	private static String nameFor(final byte[] bytes) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes), 0, 8) + ".png";
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Reads PNG, JPG, WebP, BMP and still GIF files. */
	private static NativeImage decode(final byte[] bytes) throws IOException {
		if ("WebP".equals(formatOf(bytes))) {
			return decodeWebP(bytes);
		}

		ByteBuffer file = MemoryUtil.memAlloc(bytes.length);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			file.put(bytes).flip();
			IntBuffer width = stack.mallocInt(1);
			IntBuffer height = stack.mallocInt(1);
			IntBuffer channels = stack.mallocInt(1);
			if (!STBImage.stbi_info_from_memory(file, width, height, channels)) {
				throw new UnsupportedPicture(formatOf(bytes));
			}

			if (width.get(0) > MAX_SOURCE_SIDE || height.get(0) > MAX_SOURCE_SIDE) {
				throw new IOException("Picture is too large");
			}

			ByteBuffer pixels = STBImage.stbi_load_from_memory(file, width, height, channels, 4);
			if (pixels == null) {
				throw new IOException("Damaged picture: " + STBImage.stbi_failure_reason());
			}

			try {
				NativeImage image = new NativeImage(width.get(0), height.get(0), false);
				MemoryUtil.memCopy(MemoryUtil.memAddress(pixels), image.getPointer(), pixels.remaining());
				return image;
			} finally {
				STBImage.stbi_image_free(pixels);
			}
		} finally {
			MemoryUtil.memFree(file);
		}
	}

	/** The game's own picture reader does not know WebP, which is what most pictures on the web are. */
	private static NativeImage decodeWebP(final byte[] bytes) throws IOException {
		// Asked for directly instead of through ImageIO's search, which cannot see inside a mod's class loader.
		ImageReader reader = new WebPImageReaderSpi().createReaderInstance(null);
		try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
			reader.setInput(in);
			if (reader.getWidth(0) > MAX_SOURCE_SIDE || reader.getHeight(0) > MAX_SOURCE_SIDE) {
				throw new IOException("Picture is too large");
			}

			BufferedImage picture = reader.read(0);
			NativeImage image = new NativeImage(picture.getWidth(), picture.getHeight(), false);
			int[] row = new int[picture.getWidth()];
			for (int y = 0; y < picture.getHeight(); y++) {
				picture.getRGB(0, y, row.length, 1, row, 0, row.length);
				for (int x = 0; x < row.length; x++) {
					image.setPixel(x, y, row[x]);
				}
			}

			return image;
		} catch (RuntimeException e) {
			throw new IOException("Damaged WebP picture", e);
		} finally {
			reader.dispose();
		}
	}

	/** A picture in a format this mod cannot read. */
	public static final class UnsupportedPicture extends IOException {
		/** What the file really is, or null when that is unknown. The name of a file often says something else. */
		public final @Nullable String format;

		private UnsupportedPicture(final @Nullable String format) {
			super("Unsupported picture format: " + format);
			this.format = format;
		}
	}

	private static @Nullable String formatOf(final byte[] bytes) {
		String start = new String(bytes, 0, Math.min(bytes.length, 16), StandardCharsets.ISO_8859_1);
		if (start.startsWith("RIFF") && start.startsWith("WEBP", 8)) {
			return "WebP";
		}

		if (start.startsWith("ftyp", 4)) {
			return start.startsWith("avif", 8) ? "AVIF" : "HEIC";
		}

		return null;
	}

	private static NativeImage shrink(final NativeImage image) {
		float scale = (float)MAX_SIDE / Math.max(image.getWidth(), image.getHeight());
		if (scale >= 1.0F) {
			return image;
		}

		try (image) {
			NativeImage small = new NativeImage(Math.max(1, Math.round(image.getWidth() * scale)), Math.max(1, Math.round(image.getHeight() * scale)), false);
			image.resizeSubRectTo(0, 0, image.getWidth(), image.getHeight(), small);
			return small;
		}
	}

	private static NativeImage turn(final NativeImage image, final int turns) {
		if (turns == 0) {
			return image;
		}

		try (image) {
			int width = image.getWidth();
			int height = image.getHeight();
			NativeImage turned = turns == 2 ? new NativeImage(width, height, false) : new NativeImage(height, width, false);
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					int color = image.getPixel(x, y);
					switch (turns) {
						case 1 -> turned.setPixel(height - 1 - y, x, color);
						case 2 -> turned.setPixel(width - 1 - x, height - 1 - y, color);
						default -> turned.setPixel(y, width - 1 - x, color);
					}
				}
			}

			return turned;
		}
	}
}
