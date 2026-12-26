package dev.spotcam.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotcamClient;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Turns, moves and zooms a camera while looking through it. */
public final class AimScreen extends FramedScreen {
	private static final double MOVE_PER_SECOND = 6.0;
	private final double startX, startY, startZ;
	private final float startYaw, startPitch, startFov;
	private final Set<KeyMapping> held = new HashSet<>();
	private boolean saved;
	private long lastFrame;

	public AimScreen(final SpotCamera camera) {
		super(Component.translatable("spotcam.aim.title"), camera);
		this.startX = camera.x;
		this.startY = camera.y;
		this.startZ = camera.z;
		this.startYaw = camera.yaw;
		this.startPitch = camera.pitch;
		this.startFov = camera.fov;
	}

	@Override
	protected Component hint() {
		return Component.translatable("spotcam.aim.hint");
	}

	@Override
	protected void init() {
		this.held.clear();
		CandyButton cancel = new CandyButton(Component.translatable("spotcam.cancel"), CandyButton.Color.LAVENDER, "cross", this::onClose);
		CandyButton save = new CandyButton(Component.translatable("spotcam.save"), CandyButton.Color.GREEN, "check", this::saveAndClose);
		int y = this.height - SpotHud.MARGIN - CandyButton.HEIGHT;
		cancel.setPosition(SpotHud.MARGIN, y);
		save.setPosition(this.width - SpotHud.MARGIN - save.getWidth(), y);
		this.addRenderableWidget(cancel);
		this.addRenderableWidget(save);
	}

	@Override
	public void update(final DeltaTracker deltaTracker) {
		super.update(deltaTracker);
		long now = System.nanoTime();
		double seconds = this.lastFrame == 0 ? 0 : Math.min(0.1, (now - this.lastFrame) / 1.0e9);
		this.lastFrame = now;
		var options = this.minecraft.options;
		double forward = this.axis(options.keyUp, options.keyDown);
		double side = this.axis(options.keyRight, options.keyLeft);
		double up = this.axis(options.keyJump, options.keyShift);
		if (forward != 0 || side != 0 || up != 0) {
			double step = MOVE_PER_SECOND * seconds;
			double yaw = Math.toRadians(this.camera.yaw);
			this.camera.x += (-Math.sin(yaw) * forward - Math.cos(yaw) * side) * step;
			this.camera.z += (Math.cos(yaw) * forward - Math.sin(yaw) * side) * step;
			this.camera.y += up * step;
		}
	}

	private double axis(final KeyMapping positive, final KeyMapping negative) {
		return (this.held.contains(positive) ? 1 : 0) - (this.held.contains(negative) ? 1 : 0);
	}

	@Override
	protected void extractOverlay(final GuiGraphicsExtractor graphics, final SpotHud.Frame frame) {
		// Thirds, the way a draughtsman squares up a drawing.
		for (int i = 1; i < 3; i++) {
			int x = frame.x() + frame.width() * i / 3;
			int y = frame.y() + frame.height() * i / 3;
			graphics.fill(x, frame.y(), x + 1, frame.y() + frame.height(), Look.GRID);
			graphics.fill(frame.x(), y, frame.x() + frame.width(), y + 1, Look.GRID);
		}

		Component zoom = Component.translatable("spotcam.aim.fov", Math.round(this.camera.fov));
		int width = this.font.width(zoom) + 17;
		Look.note(graphics, this.font, zoom, this.width - SpotHud.MARGIN - width, this.sideRoom() > 0 ? SpotHud.MARGIN : 3, width);
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (!this.dragging) {
			return super.mouseDragged(event, dx, dy);
		}

		// The world follows the pointer: a drag across the screen turns by what the screen shows.
		float degreesPerUnit = this.screenFov() / this.height;
		this.camera.yaw = Mth.wrapDegrees(this.camera.yaw - (float)dx * degreesPerUnit);
		this.camera.pitch = Math.clamp(this.camera.pitch - (float)dy * degreesPerUnit, -90.0F, 90.0F);
		return true;
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		this.camera.fov = Math.clamp(this.camera.fov * (float)Math.pow(0.93, scrollY), SpotCamera.MIN_FOV, SpotCamera.MAX_FOV);
		return true;
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (event.key() == InputConstants.KEY_RETURN) {
			this.saveAndClose();
			return true;
		}

		var options = this.minecraft.options;
		for (KeyMapping key : List.of(options.keyUp, options.keyDown, options.keyLeft, options.keyRight, options.keyJump, options.keyShift)) {
			if (key.matches(event)) {
				this.held.add(key);
				return true;
			}
		}

		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(final KeyEvent event) {
		this.held.removeIf(key -> key.matches(event));
		return super.keyReleased(event);
	}

	private void saveAndClose() {
		this.saved = true;
		SpotcamClient.save();
		this.onClose();
	}

	@Override
	public void removed() {
		if (!this.saved) {
			this.camera.x = this.startX;
			this.camera.y = this.startY;
			this.camera.z = this.startZ;
			this.camera.yaw = this.startYaw;
			this.camera.pitch = this.startPitch;
			this.camera.fov = this.startFov;
		}
	}
}
