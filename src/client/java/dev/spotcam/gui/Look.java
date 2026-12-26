package dev.spotcam.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.spotcam.Shape;
import dev.spotcam.SpotcamClient;
import dev.spotcam.photo.PhotoStore;
import dev.spotcam.photo.SpotPhoto;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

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

	private static void blit(
		final GuiGraphicsExtractor graphics,
		final GuiPipeline pipeline,
		final GpuTextureView image,
		final FilterMode filter,
		final int x,
		final int y,
		final int width,
		final int height,
		final float u0,
		final float u1,
		final float v0,
		final float v1,
		final int color
	) {
		graphics.guiRenderState
			.addGuiElement(
				new BlitRenderState(
					pipeline,
					TextureSetup.singleTexture(image, RenderSystem.getSamplerCache().getClampToEdge(filter)),
					new Matrix3x2f(graphics.pose()),
					x,
					y,
					x + width,
					y + height,
					u0,
					u1,
					v0,
					v1,
					color,
					graphics.scissorStack.peek()
				)
			);
	}

	/**
	 * Draws a camera's picture cut to a shape. Blending is off because distant leaves leave see-through pixels behind.
	 * The picture is stored bottom up, so it is read upside down.
	 */
	static void picture(
		final GuiGraphicsExtractor graphics, final GpuTextureView image, final Shape shape, final int x, final int y, final int width, final int height
	) {
		for (ShapeMask.Box box : ShapeMask.of(shape, width, height).inside) {
			blit(
				graphics,
				GuiPipeline.OPAQUE_TEXTURED_BACKGROUND,
				image,
				FilterMode.NEAREST,
				x + box.x(),
				y + box.y(),
				box.width(),
				box.height(),
				(float)box.x() / width,
				(float)(box.x() + box.width()) / width,
				1.0F - (float)box.y() / height,
				1.0F - (float)(box.y() + box.height()) / height,
				WHITE
			);
		}
	}

	/** A small square preview, cut from the middle of a camera's picture. */
	static void thumbnail(final GuiGraphicsExtractor graphics, final GpuTextureView image, final float aspect, final int x, final int y, final int size) {
		float u = Math.min(1.0F, 1.0F / aspect) / 2.0F;
		float v = Math.min(1.0F, aspect) / 2.0F;
		blit(graphics, GuiPipeline.OPAQUE_TEXTURED_BACKGROUND, image, FilterMode.LINEAR, x, y, size, size, 0.5F - u, 0.5F + u, 0.5F + v, 0.5F - v, WHITE);
	}

	/** Lays the reference picture over a window, see-through and cut to the window's shape. */
	static void photo(
		final GuiGraphicsExtractor graphics, final @Nullable SpotPhoto photo, final Shape shape, final int x, final int y, final int width, final int height
	) {
		PhotoStore.Texture texture = photo == null || !photo.visible ? null : PhotoStore.texture(photo);
		int alpha = photo == null ? 0 : Math.round(photo.opacity * 255.0F);
		if (texture == null || alpha == 0) {
			return;
		}

		float fit = Math.min((float)width / texture.width(), (float)height / texture.height()) * photo.zoom;
		float photoWidth = texture.width() * fit;
		float photoHeight = texture.height() * fit;
		float left = width / 2.0F + photo.x * height - photoWidth / 2.0F;
		float top = height / 2.0F + photo.y * height - photoHeight / 2.0F;
		for (ShapeMask.Box box : ShapeMask.of(shape, width, height).inside) {
			int x0 = Math.max(box.x(), Math.round(left));
			int y0 = Math.max(box.y(), Math.round(top));
			int x1 = Math.min(box.x() + box.width(), Math.round(left + photoWidth));
			int y1 = Math.min(box.y() + box.height(), Math.round(top + photoHeight));
			if (x0 < x1 && y0 < y1) {
				blit(
					graphics,
					GuiPipeline.TEXTURED,
					texture.view(),
					FilterMode.LINEAR,
					x + x0,
					y + y0,
					x1 - x0,
					y1 - y0,
					(x0 - left) / photoWidth,
					(x1 - left) / photoWidth,
					(y0 - top) / photoHeight,
					(y1 - top) / photoHeight,
					alpha << 24 | 0xFFFFFF
				);
			}
		}
	}

	static void frame(final GuiGraphicsExtractor graphics, final Shape shape, final int x, final int y, final int width, final int height, final boolean active) {
		if (shape.isRectangle()) {
			sprite(graphics, active ? "frame_active" : "frame", x - FRAME, y - FRAME, width + 2 * FRAME, height + 2 * FRAME);
			return;
		}

		for (ShapeMask.Edge edge : ShapeMask.of(shape, width, height).frame) {
			int color = switch (edge.band()) {
				case 1 -> edge.upper() ? (active ? 0xFFF7B247 : 0xFFACA8D1) : (active ? 0xFFEC862C : 0xFF857FB4);
				case 2 -> edge.upper() ? (active ? 0xFFFDDC8A : 0xFFD6D4EE) : (active ? 0xFFB5472C : 0xFF4D4672);
				default -> NIGHT;
			};
			ShapeMask.Box box = edge.box();
			graphics.fill(x + box.x(), y + box.y(), x + box.x() + box.width(), y + box.y() + box.height(), color);
		}
	}

	/** Darkens what a rectangular frame holds but its shape leaves out. */
	static void shadeOutside(final GuiGraphicsExtractor graphics, final Shape shape, final int x, final int y, final int width, final int height) {
		for (ShapeMask.Box box : ShapeMask.of(shape, width, height).outside) {
			graphics.fill(x + box.x(), y + box.y(), x + box.x() + box.width(), y + box.y() + box.height(), SHADE);
		}
	}

	/** Four chunky viewfinder corners just outside a rectangle. */
	static void corners(final GuiGraphicsExtractor graphics, final int x, final int y, final int width, final int height, final boolean active) {
		String name = active ? "corner_active_" : "corner_";
		int left = x - CORNER_THICKNESS;
		int top = y - CORNER_THICKNESS;
		int right = x + width + CORNER_THICKNESS - CORNER;
		int bottom = y + height + CORNER_THICKNESS - CORNER;
		sprite(graphics, name + "tl", left, top, CORNER, CORNER);
		sprite(graphics, name + "tr", right, top, CORNER, CORNER);
		sprite(graphics, name + "bl", left, bottom, CORNER, CORNER);
		sprite(graphics, name + "br", right, bottom, CORNER, CORNER);
	}

	/** A small panel with a line or more of text. */
	static void note(final GuiGraphicsExtractor graphics, final Font font, final Component text, final int x, final int y, final int width) {
		int inner = width - 16;
		sprite(graphics, "panel", x, y, width, 16 + font.split(text, inner).size() * font.lineHeight);
		graphics.textWithWordWrap(font, text, x + 8, y + 7, inner, HINT, true);
	}
}
