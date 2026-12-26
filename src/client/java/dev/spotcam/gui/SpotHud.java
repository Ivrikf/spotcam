package dev.spotcam.gui;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotcamClient;
import dev.spotcam.render.SpotView;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The live window on the game screen. */
public final class SpotHud implements HudElement {
	static final int MARGIN = 8;

	/** Where the window sits, in GUI units. */
	record Frame(int x, int y, int size) {
		boolean contains(final double px, final double py) {
			return px >= this.x && px < this.x + this.size && py >= this.y && py < this.y + this.size;
		}
	}

	/** The window's side in real screen pixels, so the picture is never scaled. */
	public static int pixelSize(final Minecraft minecraft, final SpotCamera camera) {
		var window = minecraft.getWindow();
		return frame(window.getGuiScaledWidth(), window.getGuiScaledHeight(), camera).size * Math.max(1, window.getGuiScale());
	}

	static Frame frame(final int screenWidth, final int screenHeight, final SpotCamera camera) {
		int room = Math.min(screenWidth, screenHeight) - 2 * MARGIN;
		int size = Math.max(24, Math.round(room * camera.size));
		return new Frame(
			MARGIN + Math.round((screenWidth - 2 * MARGIN - size) * camera.anchorX), MARGIN + Math.round((screenHeight - 2 * MARGIN - size) * camera.anchorY), size
		);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		// The mod's own screens draw the picture themselves.
		if (!(Minecraft.getInstance().gui.screen() instanceof SpotScreen)) {
			SpotCamera camera = SpotcamClient.camera();
			if (camera != null && camera.enabled) {
				drawWindow(graphics, frame(graphics.guiWidth(), graphics.guiHeight(), camera), false);
			}
		}
	}

	static void drawWindow(final GuiGraphicsExtractor graphics, final Frame frame, final boolean active) {
		SpotView view = SpotcamClient.view();
		// Right after aiming, the last picture is still the full-screen one. It is replaced within a frame.
		GpuTextureView image = view == null || view.isWide() ? null : view.image();
		if (image != null) {
			int outer = frame.size + 2 * Look.FRAME;
			Look.picture(graphics, image, frame.x, frame.y, frame.size, frame.size);
			Look.sprite(graphics, active ? "frame_active" : "frame", frame.x - Look.FRAME, frame.y - Look.FRAME, outer, outer);
		}
	}
}
