package dev.spotcam.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.spotcam.SpotcamClient;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2f;

/** The mod's colours and sprites. See DESIGN.md, and art/draw_ui.py for how the sprites are made. */
final class Look {
	static final int WHITE = 0xFFFFFFFF;
	static final int HINT = 0xFFD6D4EE;
	static final int SHADE = 0x8C14122B;
	static final int NIGHT = 0xFF1D1A36;
	static final int GRID = 0x50FFFFFF;
	static final int GUIDE = 0xFFF7B247;
	/** Width of the frame around a picture. */
	static final int FRAME = 4;
	static final int KNOB = 11;
	private static final int CORNER = 18;
	private static final int CORNER_THICKNESS = 5;

	private Look() {
	}

	static void sprite(final GuiGraphicsExtractor graphics, final String name, final int x, final int y, final int width, final int height) {
		graphics.blitSprite(GuiPipeline.TEXTURED, SpotcamClient.id(name), x, y, width, height);
	}

	static void icon(final GuiGraphicsExtractor graphics, final String name, final int x, final int y, final int color) {
		graphics.blitSprite(GuiPipeline.TEXTURED, SpotcamClient.id("icon_" + name), x, y, 9, 9, color);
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

	/** Four chunky viewfinder corners just outside a rectangle. */
	static void corners(final GuiGraphicsExtractor graphics, final int x, final int y, final int size, final boolean active) {
		String name = active ? "corner_active_" : "corner_";
		int near = -CORNER_THICKNESS;
		int far = size + CORNER_THICKNESS - CORNER;
		sprite(graphics, name + "tl", x + near, y + near, CORNER, CORNER);
		sprite(graphics, name + "tr", x + far, y + near, CORNER, CORNER);
		sprite(graphics, name + "bl", x + near, y + far, CORNER, CORNER);
		sprite(graphics, name + "br", x + far, y + far, CORNER, CORNER);
	}

	/** A small panel with a line or more of text. */
	static void note(final GuiGraphicsExtractor graphics, final Font font, final Component text, final int x, final int y, final int width) {
		int inner = width - 16;
		sprite(graphics, "panel", x, y, width, 16 + font.split(text, inner).size() * font.lineHeight);
		graphics.textWithWordWrap(font, text, x + 8, y + 7, inner, HINT, true);
	}
}
