package dev.spotcam.gui;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotcamClient;
import dev.spotcam.render.SpotView;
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

/** Looks through the camera at full size. What is inside the frame is exactly what the window will show. */
public final class AimScreen extends SpotScreen {
	/** Share of the screen height taken by the frame. The rest is context around the picture. */
	private static final float FRAME_SHARE = 0.86F;
	private static final double MOVE_PER_SECOND = 6.0;
	private static final int MIN_SIDE = 70;
	private final double startX, startY, startZ;
	private final float startYaw, startPitch, startFov;
	private final Set<KeyMapping> held = new HashSet<>();
	private boolean dragging;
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

	/** The full screen sees wider than the window by just enough to make the frame match it. */
	public static float screenFov(final float windowFov) {
		return (float)Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(windowFov) / 2.0) / FRAME_SHARE));
	}

	@Override
	protected Component hint() {
		return Component.translatable("spotcam.aim.hint");
	}

	@Override
	protected void init() {
		this.held.clear();
		InkButton cancel = new InkButton(Component.translatable("spotcam.cancel"), InkButton.Kind.PLAIN, this::onClose);
		InkButton save = new InkButton(Component.translatable("spotcam.save"), InkButton.Kind.MAIN, this::saveAndClose);
		int room = this.sideRoom();
		if (room >= Math.max(MIN_SIDE, Math.max(cancel.getWidth(), save.getWidth()))) {
			// Beside the picture, so nothing covers what is being framed.
			this.removeBar();
			int y = this.height - SpotHud.MARGIN - InkButton.HEIGHT;
			cancel.setPosition(SpotHud.MARGIN, y);
			save.setPosition(this.width - SpotHud.MARGIN - save.getWidth(), y);
			this.addRenderableWidget(cancel);
			this.addRenderableWidget(save);
		} else {
			this.layoutBar(List.of(cancel, save), false);
		}
	}

	/** Free width on each side of the frame. */
	private int sideRoom() {
		return (this.width - Math.round(this.height * FRAME_SHARE)) / 2 - 2 * SpotHud.MARGIN;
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
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		SpotView view = SpotcamClient.view();
		GpuTextureView image = view == null ? null : view.image();
		if (image == null || !view.isWide()) {
			graphics.fill(0, 0, this.width, this.height, Look.INK_SOLID);
		} else {
			Look.picture(graphics, image, 0, 0, this.width, this.height);
		}

		int size = Math.round(this.height * FRAME_SHARE);
		int x = (this.width - size) / 2;
		int y = (this.height - size) / 2;
		graphics.nextStratum();
		graphics.fill(0, 0, this.width, y, Look.SHADE);
		graphics.fill(0, y + size, this.width, this.height, Look.SHADE);
		graphics.fill(0, y, x, y + size, Look.SHADE);
		graphics.fill(x + size, y, this.width, y + size, Look.SHADE);
		// Thirds, the way a draughtsman squares up a drawing.
		for (int i = 1; i < 3; i++) {
			graphics.fill(x + size * i / 3, y, x + size * i / 3 + 1, y + size, Look.CHALK_FAINT);
			graphics.fill(x, y + size * i / 3, x + size, y + size * i / 3 + 1, Look.CHALK_FAINT);
		}

		Look.ticks(graphics, x, y, size, size, 16, 2, this.dragging ? Look.MARIGOLD : Look.CHALK);
		Component zoom = Component.translatable("spotcam.aim.fov", Math.round(this.camera.fov));
		int zoomWidth = this.font.width(zoom);
		graphics.fill(this.width - SpotHud.MARGIN - zoomWidth - 10, SpotHud.MARGIN, this.width - SpotHud.MARGIN, SpotHud.MARGIN + 16, Look.INK);
		graphics.text(this.font, zoom, this.width - SpotHud.MARGIN - zoomWidth - 5, SpotHud.MARGIN + 4, Look.CHALK, false);
		if (!this.dragging) {
			graphics.nextStratum();
			if (this.hasBar()) {
				this.drawBar(graphics);
			} else {
				this.drawSideHint(graphics);
			}

			super.extractRenderState(graphics);
		}
	}

	private void drawSideHint(final GuiGraphicsExtractor graphics) {
		int room = this.sideRoom();
		int lines = this.font.split(this.hint(), room - 10).size();
		graphics.fill(SpotHud.MARGIN, SpotHud.MARGIN, SpotHud.MARGIN + room, SpotHud.MARGIN + 7 + lines * this.font.lineHeight, Look.INK);
		graphics.textWithWordWrap(this.font, this.hint(), SpotHud.MARGIN + 5, SpotHud.MARGIN + 4, room - 10, Look.CHALK, false);
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick) || this.overBar(event.x(), event.y())) {
			return true;
		}

		this.dragging = event.isLeftMouse();
		return this.dragging;
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (!this.dragging) {
			return super.mouseDragged(event, dx, dy);
		}

		// The world follows the pointer: a drag across the screen turns by what the screen shows.
		float degreesPerUnit = screenFov(this.camera.fov) / this.height;
		this.camera.yaw = Mth.wrapDegrees(this.camera.yaw - (float)dx * degreesPerUnit);
		this.camera.pitch = Math.clamp(this.camera.pitch - (float)dy * degreesPerUnit, -90.0F, 90.0F);
		return true;
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.dragging) {
			this.dragging = false;
			return true;
		}

		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		this.camera.fov = Math.clamp(this.camera.fov * (float)Math.pow(0.93, scrollY), SpotCamera.MIN_FOV, SpotCamera.MAX_FOV);
		return true;
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) {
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
	public void onClose() {
		this.minecraft.gui.setScreen(new LayoutScreen(this.camera));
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
