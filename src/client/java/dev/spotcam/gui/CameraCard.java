package dev.spotcam.gui;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotcamClient;
import dev.spotcam.render.SpotView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;

/** One camera in the row: a small live picture. The chosen one is orange, a pinned one carries a pin. */
final class CameraCard extends AbstractButton {
	static final int SIZE = 30;
	private static final int BORDER = 3;
	private final SpotCamera camera;
	private final boolean chosen;
	private final Runnable action;

	CameraCard(final SpotCamera camera, final boolean chosen, final Runnable action) {
		super(0, 0, SIZE, SIZE, SpotcamClient.nameOf(camera));
		this.camera = camera;
		this.chosen = chosen;
		this.action = action;
		this.setTooltip(Tooltip.create(this.getMessage()));
	}

	@Override
	public void onPress(final InputWithModifiers input) {
		this.action.run();
	}

	@Override
	protected void extractContents(final GuiGraphicsExtractor graphics) {
		Look.sprite(graphics, this.chosen ? "card_active" : this.isHighlighted() ? "card_hover" : "card", this.getX(), this.getY(), SIZE, SIZE);
		SpotView view = SpotcamClient.view(this.camera);
		GpuTextureView image = view == null || view.isFullScreen() ? null : view.image();
		if (image != null) {
			Look.thumbnail(graphics, image, this.camera.shape.aspect(), this.getX() + BORDER, this.getY() + BORDER, SIZE - 2 * BORDER);
		}

		if (this.camera.pinned) {
			graphics.nextStratum();
			Look.icon(graphics, "pin", this.getX() + SIZE - 9, this.getY() + 1, Look.NIGHT);
			Look.icon(graphics, "pin", this.getX() + SIZE - 10, this.getY(), Look.WHITE);
		}
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
