package dev.spotcam.photo;

/** A reference picture laid over a camera's view. The file itself lives in the mod's own folder. */
public final class SpotPhoto {
	public static final float MIN_ZOOM = 0.1F;
	public static final float MAX_ZOOM = 10.0F;

	public String file;
	public float opacity = 0.5F;
	/** At 1 the whole picture just fits inside the window. */
	public float zoom = 1.0F;
	/** Offset of the picture's centre from the window's centre, in window heights. */
	public float x, y;
	/** Quarter turns clockwise. */
	public int turns;
	public boolean visible = true;

	public SpotPhoto(final String file) {
		this.file = file;
	}

	public boolean isValid() {
		return PhotoStore.isOwnFile(this.file);
	}

	public SpotPhoto sanitize() {
		this.opacity = Float.isFinite(this.opacity) ? Math.clamp(this.opacity, 0.0F, 1.0F) : 0.5F;
		this.zoom = Float.isFinite(this.zoom) ? Math.clamp(this.zoom, MIN_ZOOM, MAX_ZOOM) : 1.0F;
		this.x = Float.isFinite(this.x) ? Math.clamp(this.x, -3.0F, 3.0F) : 0.0F;
		this.y = Float.isFinite(this.y) ? Math.clamp(this.y, -3.0F, 3.0F) : 0.0F;
		this.turns = Math.floorMod(this.turns, 4);
		return this;
	}
}
