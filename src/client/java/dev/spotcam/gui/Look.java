package dev.spotcam.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import org.joml.Matrix3x2f;

/** The mod's colours and the few shapes it is drawn with. See DESIGN.md. */
final class Look {
	static final int INK = 0xE614212B;
	static final int INK_SOLID = 0xFF14212B;
	static final int INK_LIGHT = 0xFF2A3E4B;
	static final int INK_HOVER = 0xFF365061;
	static final int SHADE = 0x8C0B141B;
	static final int CHALK = 0xFFEAE4D3;
	static final int CHALK_FAINT = 0x50EAE4D3;
	static final int HINT = 0xFF9AA39F;
	static final int MARIGOLD = 0xFFF2B33D;
	static final int BRICK = 0xFFD9634A;

	private Look() {
	}

	/** Draws the camera's picture as it is. Blending is off because distant leaves leave see-through pixels behind. */
	static void picture(final GuiGraphicsExtractor graphics, final GpuTextureView image, final int x, final int y, final int width, final int height) {
		graphics.guiRenderState
			.addGuiElement(
				new BlitRenderState(
					GuiPipeline.OPAQUE_TEXTURED_BACKGROUND,
					TextureSetup.singleTexture(image, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)),
					new Matrix3x2f(graphics.pose()),
					x,
					y,
					x + width,
					y + height,
					0.0F,
					1.0F,
					1.0F,
					0.0F,
					-1,
					graphics.scissorStack.peek()
				)
			);
	}

	/** Four viewfinder corners just outside a rectangle. */
	static void ticks(final GuiGraphicsExtractor graphics, final int x, final int y, final int width, final int height, final int length, final int thickness, final int color) {
		int left = x - thickness;
		int top = y - thickness;
		int right = x + width + thickness;
		int bottom = y + height + thickness;
		graphics.fill(left, top, left + length, top + thickness, color);
		graphics.fill(left, top + thickness, left + thickness, top + length, color);
		graphics.fill(right - length, top, right, top + thickness, color);
		graphics.fill(right - thickness, top + thickness, right, top + length, color);
		graphics.fill(left, bottom - thickness, left + length, bottom, color);
		graphics.fill(left, bottom - length, left + thickness, bottom - thickness, color);
		graphics.fill(right - length, bottom - thickness, right, bottom, color);
		graphics.fill(right - thickness, bottom - length, right, bottom - thickness, color);
	}
}
