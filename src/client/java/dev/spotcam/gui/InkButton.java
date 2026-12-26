package dev.spotcam.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

final class InkButton extends AbstractButton {
	static final int HEIGHT = 18;

	enum Kind {
		PLAIN,
		MAIN,
		DANGER
	}

	private final Kind kind;
	private final Runnable action;

	InkButton(final Component label, final Kind kind, final Runnable action) {
		super(0, 0, widthFor(label), HEIGHT, label);
		this.kind = kind;
		this.action = action;
	}

	static int widthFor(final Component label) {
		return Minecraft.getInstance().font.width(label) + 14;
	}

	@Override
	public void onPress(final InputWithModifiers input) {
		this.action.run();
	}

	@Override
	protected void extractContents(final GuiGraphicsExtractor graphics) {
		boolean lit = this.isHighlighted();
		int accent = this.kind == Kind.DANGER ? Look.BRICK : Look.MARIGOLD;
		int background = this.kind == Kind.MAIN ? Look.MARIGOLD : lit ? Look.INK_HOVER : Look.INK_LIGHT;
		int text = this.kind == Kind.MAIN ? Look.INK_SOLID : this.kind == Kind.DANGER ? Look.BRICK : Look.CHALK;
		graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, background);
		if (lit) {
			Look.ticks(graphics, this.getX() + 1, this.getY() + 1, this.width - 2, this.height - 2, 4, 1, this.kind == Kind.MAIN ? Look.CHALK : accent);
		}

		Font font = Minecraft.getInstance().font;
		int x = this.getX() + (this.width - font.width(this.getMessage())) / 2;
		graphics.text(font, this.getMessage(), x, this.getY() + (this.height - 8) / 2, text, false);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
