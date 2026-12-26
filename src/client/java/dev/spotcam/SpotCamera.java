package dev.spotcam;

import net.minecraft.world.phys.Vec3;

/** One locked camera: where it stands, where it looks, and where its window sits on screen. */
public final class SpotCamera {
	public static final float MIN_FOV = 10.0F;
	public static final float MAX_FOV = 110.0F;
	public static final float MIN_SIZE = 0.15F;
	public static final float MAX_SIZE = 0.9F;

	public double x, y, z;
	public float yaw, pitch;
	public float fov = 50.0F;
	public boolean enabled = true;
	public boolean showPlayer = false;
	/** Window side as a share of the screen height. */
	public float size = 0.4F;
	/** Window position, 0..1 across the free space left by the window. */
	public float anchorX = 1.0F, anchorY = 0.0F;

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

	/** Repairs values that came from a hand-edited or damaged settings file. */
	public SpotCamera sanitize() {
		this.fov = clean(this.fov, MIN_FOV, MAX_FOV, 50.0F);
		this.size = clean(this.size, MIN_SIZE, MAX_SIZE, 0.4F);
		this.anchorX = clean(this.anchorX, 0.0F, 1.0F, 1.0F);
		this.anchorY = clean(this.anchorY, 0.0F, 1.0F, 0.0F);
		this.pitch = clean(this.pitch, -90.0F, 90.0F, 0.0F);
		if (!Float.isFinite(this.yaw)) this.yaw = 0.0F;
		return this;
	}

	public boolean isValid() {
		return Double.isFinite(this.x) && Double.isFinite(this.y) && Double.isFinite(this.z);
	}

	private static float clean(final float value, final float min, final float max, final float fallback) {
		return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
	}
}
