package dev.spotcam.gui;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotcamClient;
import dev.spotcam.render.SpotView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Looks through a camera at full size. What is inside the frame is exactly what the window will show. */
public abstract class FramedScreen extends SpotScreen {
	private static final float TALL = 0.86F;
	private static final float LOW = 0.70F;
	private static final int MIN_SIDE = 70;
	protected boolean dragging;

	protected FramedScreen(final Component title, final SpotCamera camera) {
		super(title, camera);
	}

	protected abstract Component hint();

	/** Drawn over the picture, under the controls. */
	protected void extractOverlay(final GuiGraphicsExtractor graphics, final SpotHud.Frame frame) {
	}

	/** Share of the screen height taken by the frame. It leaves room for the controls beside it, or else above and below. */
	private float share() {
		float aspect = this.camera.shape.aspect();
		if ((this.width - this.height * TALL * aspect) / 2.0F - 2 * SpotHud.MARGIN >= MIN_SIDE) {
			return TALL;
		}

		return Math.min(LOW, (this.width - 2.0F * SpotHud.MARGIN) / (this.height * aspect));
	}

	protected SpotHud.Frame frame() {
		int frameHeight = Math.round(this.height * this.share());
		int frameWidth = Math.round(this.height * this.share() * this.camera.shape.aspect());
		return new SpotHud.Frame((this.width - frameWidth) / 2, (this.height - frameHeight) / 2, frameWidth, frameHeight);
	}

	/** Free width beside the frame, or 0 when the controls sit above and below it. */
	protected int sideRoom() {
		return this.share() == TALL ? (this.width - this.frame().width()) / 2 - 2 * SpotHud.MARGIN : 0;
	}

	/** The full screen sees wider than the window by just enough to make the frame match it. */
	public float screenFov() {
		return (float)Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(this.camera.fov) / 2.0) / this.share()));
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		SpotView view = SpotcamClient.view(this.camera);
		GpuTextureView image = view == null ? null : view.image();
		if (image == null || !view.isFullScreen()) {
			graphics.fill(0, 0, this.width, this.height, Look.NIGHT);
		} else {
			Look.picture(graphics, image, dev.spotcam.Shape.SQUARE, 0, 0, this.width, this.height);
		}

		SpotHud.Frame frame = this.frame();
		int right = frame.x() + frame.width();
		int bottom = frame.y() + frame.height();
		graphics.nextStratum();
		Look.photo(graphics, this.camera.photo, this.camera.shape, frame.x(), frame.y(), frame.width(), frame.height());
		graphics.nextStratum();
		graphics.fill(0, 0, this.width, frame.y(), Look.SHADE);
		graphics.fill(0, bottom, this.width, this.height, Look.SHADE);
		graphics.fill(0, frame.y(), frame.x(), bottom, Look.SHADE);
		graphics.fill(right, frame.y(), this.width, bottom, Look.SHADE);
		Look.shadeOutside(graphics, this.camera.shape, frame.x(), frame.y(), frame.width(), frame.height());
		this.extractOverlay(graphics, frame);
		Look.corners(graphics, frame.x(), frame.y(), frame.width(), frame.height(), this.dragging);
		if (!this.dragging) {
			graphics.nextStratum();
			this.drawHint(graphics);
			super.extractRenderState(graphics);
			this.drawMessage(graphics);
		}
	}

	private void drawHint(final GuiGraphicsExtractor graphics) {
		int side = this.sideRoom();
		int width = side > 0 ? side : Math.min(this.font.width(this.hint()) + 17, this.width - 2 * SpotHud.MARGIN);
		if (side > 0 || this.font.split(this.hint(), width - 16).size() == 1) {
			Look.note(graphics, this.font, this.hint(), SpotHud.MARGIN, side > 0 ? SpotHud.MARGIN : 3, width);
		}
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		this.setFocused(null);
		this.dragging = event.isLeftMouse();
		return this.dragging;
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
	public void onClose() {
		this.minecraft.gui.setScreen(new LayoutScreen(this.camera));
	}
}
