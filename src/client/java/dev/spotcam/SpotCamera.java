package dev.spotcam;

import dev.spotcam.photo.SpotPhoto;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One locked camera: where it stands, where it looks, and what its window looks like. */
public final class SpotCamera {
	public static final float MIN_FOV = 10.0F;
	public static final float MAX_FOV = 110.0F;
	public static final float MIN_SIZE = 0.15F;
	public static final float MAX_SIZE = 0.9F;
	public static final int MAX_NAME = 20;

	/** Empty until the player gives it one. */
	public String name = "";
	public double x, y, z;
	public float yaw, pitch;
	/** Top to bottom, in degrees. */
	public float fov = 50.0F;
	public boolean showPlayer = false;
	/** Writes the camera's exact place under its window. */
	public boolean showPlace = true;
	/** Stays on screen when another camera is chosen. */
	public boolean pinned = false;
	public Shape shape = Shape.SQUARE;
	/** Size of the window as a share of the smaller side of the screen. */
	public float size = 0.4F;
	/** Window position, 0..1 across the free space left by the window. */
	public float anchorX = 1.0F, anchorY = 0.0F;
	public @Nullable SpotPhoto photo;

	public Vec3 pos() {
		return new Vec3(this.x, this.y, this.z);
	}

	public void moveTo(final Vec3 pos, final float yaw, final float pitch) {
		this.x = pos.x;
		this.y = pos.y;
		this.z = pos.z;
		this.yaw = yaw;
		this.pitch = Math.clamp(pitch, -90.0F, 90.0F);
	}

	/** The exact place, always with two digits after the point: 192.11 / 64.00 / -8.50 */
	public String placeText() {
		return String.format(Locale.ROOT, "%.2f / %.2f / %.2f", this.x, this.y, this.z);
	}

	/** Repairs values that came from a hand-edited file or from another player. */
	public SpotCamera sanitize() {
		this.name = cleanName(this.name);
		this.fov = clean(this.fov, MIN_FOV, MAX_FOV, 50.0F);
		this.size = clean(this.size, MIN_SIZE, MAX_SIZE, 0.4F);
		this.anchorX = clean(this.anchorX, 0.0F, 1.0F, 1.0F);
		this.anchorY = clean(this.anchorY, 0.0F, 1.0F, 0.0F);
		this.pitch = clean(this.pitch, -90.0F, 90.0F, 0.0F);
		this.yaw = Float.isFinite(this.yaw) ? this.yaw % 360.0F : 0.0F;
		if (this.shape == null) this.shape = Shape.SQUARE;
		this.photo = this.photo != null && this.photo.isValid() ? this.photo.sanitize() : null;
		return this;
	}

	public boolean isValid() {
		return inWorld(this.x) && inWorld(this.y) && inWorld(this.z);
	}

	/** Drops formatting codes and control characters, and keeps names short. */
	public static String cleanName(final @Nullable String name) {
		if (name == null) {
			return "";
		}

		StringBuilder clean = new StringBuilder();
		name.codePoints()
			.filter(c -> c != '\u00a7' && !Character.isISOControl(c) && Character.getType(c) != Character.FORMAT)
			.limit(MAX_NAME)
			.forEach(clean::appendCodePoint);
		return clean.toString().strip();
	}

	public static boolean inWorld(final double value) {
		return Double.isFinite(value) && Math.abs(value) <= 3.0E7;
	}

	private static float clean(final float value, final float min, final float max, final float fallback) {
		return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
	}
}
