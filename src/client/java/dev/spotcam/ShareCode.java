package dev.spotcam;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Turns a camera into a short line of text and back, so friends on the same server can look from the same spot.
 *
 * <p>The code holds the place, the direction, the lens, the shape and the name. A reference picture is never part of it.
 */
public final class ShareCode {
	private static final String PREFIX = "SPOT1.";
	private static final Pattern CODE = Pattern.compile("SPOT1\\.([A-Za-z0-9_-]{40,400})");

	private ShareCode() {
	}

	public record Shared(SpotCamera camera, String dimension) {
	}

	public static String write(final SpotCamera camera, final String dimension) {
		try {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			DataOutputStream out = new DataOutputStream(bytes);
			out.writeDouble(camera.x);
			out.writeDouble(camera.y);
			out.writeDouble(camera.z);
			out.writeFloat(camera.yaw);
			out.writeFloat(camera.pitch);
			out.writeFloat(camera.fov);
			out.writeByte(camera.shape.ordinal());
			out.writeUTF(dimension);
			out.writeUTF(camera.name);
			out.writeShort(checksum(bytes.toByteArray()));
			return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Finds a code anywhere in a text. Returns null when there is none or when it is damaged. */
	public static @Nullable Shared read(final @Nullable String text) {
		if (text == null) {
			return null;
		}

		Matcher matcher = CODE.matcher(text);
		if (!matcher.find()) {
			return null;
		}

		try {
			byte[] bytes = Base64.getUrlDecoder().decode(matcher.group(1));
			DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
			SpotCamera camera = new SpotCamera();
			camera.x = in.readDouble();
			camera.y = in.readDouble();
			camera.z = in.readDouble();
			camera.yaw = in.readFloat();
			camera.pitch = in.readFloat();
			camera.fov = in.readFloat();
			int shape = in.readUnsignedByte();
			String dimension = in.readUTF();
			camera.name = in.readUTF();
			short expected = in.readShort();
			boolean intact = in.available() == 0 && expected == checksum(Arrays.copyOf(bytes, bytes.length - 2));
			if (!intact || !camera.isValid() || Identifier.tryParse(dimension) == null) {
				return null;
			}

			camera.shape = shape < Shape.values().length ? Shape.values()[shape] : Shape.SQUARE;
			return new Shared(camera.sanitize(), dimension);
		} catch (IOException | IllegalArgumentException e) {
			return null;
		}
	}

	private static short checksum(final byte[] bytes) {
		CRC32 crc = new CRC32();
		crc.update(bytes);
		return (short)crc.getValue();
	}
}
