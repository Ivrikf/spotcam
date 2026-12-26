package dev.spotcam;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** The cameras of one world and dimension. */
public final class SpotWorld {
	public static final int MAX_CAMERAS = 6;
	/** Windows on screen at once, the chosen camera included. Every one of them draws the world again. */
	public static final int MAX_WINDOWS = 3;
	private static final float[][] CORNERS = {{1, 0}, {0, 0}, {1, 1}, {0, 1}};

	public List<SpotCamera> cameras = new ArrayList<>();
	public int selected;
	public boolean visible = true;

	public @Nullable SpotCamera selected() {
		return this.cameras.isEmpty() ? null : this.cameras.get(Math.clamp(this.selected, 0, this.cameras.size() - 1));
	}

	public boolean isFull() {
		return this.cameras.size() >= MAX_CAMERAS;
	}

	/** Adds a camera and chooses it. Its window takes over the size, shape and place of the one before it. */
	public void add(final SpotCamera camera) {
		SpotCamera previous = this.selected();
		if (previous != null) {
			camera.size = previous.size;
			camera.anchorX = previous.anchorX;
			camera.anchorY = previous.anchorY;
		}

		this.cameras.add(camera);
		this.select(this.cameras.size() - 1);
		this.visible = true;
	}

	public void select(final int index) {
		this.selected = Math.floorMod(index, Math.max(1, this.cameras.size()));
		SpotCamera camera = this.selected();
		if (camera == null || camera.pinned) {
			return;
		}

		// Two windows in exactly the same place would look like one.
		for (float[] corner : CORNERS) {
			if (!this.hidesPinned(camera)) {
				return;
			}

			camera.anchorX = corner[0];
			camera.anchorY = corner[1];
		}
	}

	private boolean hidesPinned(final SpotCamera camera) {
		return this.cameras.stream()
			.anyMatch(
				other -> other != camera && other.pinned && Math.abs(other.anchorX - camera.anchorX) < 0.1F && Math.abs(other.anchorY - camera.anchorY) < 0.1F
			);
	}

	public void remove(final SpotCamera camera) {
		this.cameras.remove(camera);
		this.selected = Math.clamp(this.selected, 0, Math.max(0, this.cameras.size() - 1));
	}

	/** The cameras with a window on the game screen, the chosen one last so that it is drawn on top. */
	public List<SpotCamera> windows() {
		List<SpotCamera> windows = new ArrayList<>();
		SpotCamera selected = this.selected();
		if (this.visible && selected != null) {
			for (SpotCamera camera : this.cameras) {
				if (camera != selected && camera.pinned && windows.size() < MAX_WINDOWS - 1) {
					windows.add(camera);
				}
			}

			windows.add(selected);
		}

		return windows;
	}

	public boolean canPin(final SpotCamera camera) {
		return this.cameras.stream().filter(other -> other != camera && other.pinned).count() < MAX_WINDOWS - 1;
	}

	SpotWorld sanitize() {
		this.cameras = this.cameras == null ? new ArrayList<>() : new ArrayList<>(this.cameras);
		this.cameras.removeIf(camera -> Objects.isNull(camera) || !camera.isValid());
		this.cameras.forEach(SpotCamera::sanitize);
		this.selected = Math.clamp(this.selected, 0, Math.max(0, this.cameras.size() - 1));
		return this;
	}
}
