package dev.spotcam.gui;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotWorld;
import dev.spotcam.SpotcamClient;
import dev.spotcam.render.SpotView;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** The live windows on the game screen. */
public final class SpotHud implements HudElement {
	static final int MARGIN = 8;
	/** Height kept free under a window for the line with its place. */
	private static final int PLACE = 15;

	/** Where a window sits, in GUI units. */
	public record Frame(int x, int y, int width, int height) {
		boolean contains(final double px, final double py) {
			return px >= this.x && px < this.x + this.width && py >= this.y && py < this.y + this.height;
		}
	}

	public static Frame frame(final int screenWidth, final int screenHeight, final SpotCamera camera) {
		float roomX = screenWidth - 2 * MARGIN;
		float roomY = roomY(screenHeight, camera);
		float size = Math.max(24.0F, Math.min(roomX, roomY) * camera.size);
		size = Math.min(size, Math.min(roomX / camera.shape.width, roomY / camera.shape.height));
		int width = Math.max(1, Math.round(size * camera.shape.width));
		int height = Math.max(1, Math.round(size * camera.shape.height));
		return new Frame(MARGIN + Math.round((roomX - width) * camera.anchorX), MARGIN + Math.round((roomY - height) * camera.anchorY), width, height);
	}

	/** Height a window may use, without the line under it. */
	static int roomY(final int screenHeight, final SpotCamera camera) {
		return screenHeight - 2 * MARGIN - (camera.showPlace ? PLACE : 0);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		SpotWorld world = SpotcamClient.world();
		// The mod's own screens draw the pictures themselves.
		if (world != null && !(Minecraft.getInstance().gui.screen() instanceof SpotScreen)) {
			for (SpotCamera camera : world.windows()) {
				drawWindow(graphics, camera, frame(graphics.guiWidth(), graphics.guiHeight(), camera), false, false);
			}
		}
	}

	static void drawWindow(final GuiGraphicsExtractor graphics, final SpotCamera camera, final Frame frame, final boolean active, final boolean editing) {
		SpotView view = SpotcamClient.view(camera);
		// Right after aiming, the last picture is still the full-screen one. It is replaced within a frame.
		GpuTextureView image = view == null || view.isFullScreen() ? null : view.image();
		if (image != null) {
			Look.picture(graphics, image, camera.shape, frame.x, frame.y, frame.width, frame.height);
			Look.photo(graphics, camera.photo, camera.shape, frame.x, frame.y, frame.width, frame.height);
			Look.frame(graphics, camera.shape, frame.x, frame.y, frame.width, frame.height, active);
			if (camera.showPlace) {
				drawPlace(graphics, camera, frame, editing);
			}

			graphics.nextStratum();
		}
	}

	/** A line under the window, centred on it but never off the screen. */
	private static void drawPlace(final GuiGraphicsExtractor graphics, final SpotCamera camera, final Frame frame, final boolean editing) {
		Font font = Minecraft.getInstance().font;
		String text = camera.placeText();
		int width = font.width(text) + 11;
		int x = Math.clamp(frame.x + (frame.width - width) / 2, 2, Math.max(2, graphics.guiWidth() - width - 2));
		// Lower while editing, out from under the round handles.
		int y = frame.y + frame.height + Look.FRAME + (editing ? 4 : 0);
		Look.sprite(graphics, "plate", x, y, width, 14);
		// Always left to right. In a Hebrew game the minus sign would otherwise jump behind its number.
		graphics.text(font, FormattedCharSequence.forward(text, Style.EMPTY), x + 6, y + 3, Look.WHITE, false);
	}
}
