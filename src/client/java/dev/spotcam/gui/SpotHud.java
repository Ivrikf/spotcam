package dev.spotcam.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotcamClient;
import dev.spotcam.render.SpotView;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The live window on the game screen. */
public final class SpotHud implements HudElement {
	private static final int MARGIN = 6;

	/** The window's side in real screen pixels, so the picture is never scaled. */
	public static int pixelSize(final Minecraft minecraft, final SpotCamera camera) {
		int scale = Math.max(1, (int)minecraft.getWindow().getGuiScale());
		return Math.max(32, guiSize(minecraft.getWindow().getGuiScaledHeight(), camera) * scale);
	}

	public static int guiSize(final int screenHeight, final SpotCamera camera) {
		return Math.max(32, Math.round((screenHeight - 2 * MARGIN) * camera.size));
	}

	public static int guiX(final int screenWidth, final int size, final SpotCamera camera) {
		return MARGIN + Math.round((screenWidth - 2 * MARGIN - size) * camera.anchorX);
	}

	public static int guiY(final int screenHeight, final int size, final SpotCamera camera) {
		return MARGIN + Math.round((screenHeight - 2 * MARGIN - size) * camera.anchorY);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		SpotCamera camera = SpotcamClient.camera();
		SpotView view = SpotcamClient.view();
		if (camera == null || view == null || !camera.enabled) {
			return;
		}

		GpuTextureView image = view.image();
		if (image == null) {
			return;
		}

		int size = guiSize(graphics.guiHeight(), camera);
		int x = guiX(graphics.guiWidth(), size, camera);
		int y = guiY(graphics.guiHeight(), size, camera);
		graphics.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF000000);
		graphics.blit(image, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST), x, y, x + size, y + size, 0.0F, 1.0F, 1.0F, 0.0F);
	}
}
