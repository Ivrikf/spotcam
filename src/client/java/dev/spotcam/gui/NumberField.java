package dev.spotcam.gui;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.function.DoubleConsumer;
import java.util.function.DoublePredicate;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** A painted box with a letter and a number the player can type over. It follows the real value until then. */
final class NumberField extends EditBox {
	static final int HEIGHT = 16;
	private static final int LETTER = 12;
	private static final int BAD = 0xFFEF736B;
	private final String letter;
	private final int fieldX, fieldY, fieldWidth;
	private final DoubleSupplier source;
	private double shown = Double.NaN;
	private boolean following;

	/**
	 * @param whole gets the raw text first, and returns true when it used it (a pasted line with several numbers)
	 */
	NumberField(
		final Component label,
		final String letter,
		final int x,
		final int y,
		final int width,
		final DoubleSupplier source,
		final DoublePredicate allowed,
		final DoubleConsumer typed,
		final Predicate<String> whole
	) {
		super(Minecraft.getInstance().font, x + LETTER + 5, y + 4, width - LETTER - 9, 9, label);
		this.letter = letter;
		this.fieldX = x;
		this.fieldY = y;
		this.fieldWidth = width;
		this.source = source;
		this.setBordered(false);
		this.setMaxLength(160);
		this.setResponder(text -> {
			if (this.following || whole.test(text)) {
				return;
			}

			Double value = parse(text);
			boolean good = value != null && allowed.test(value);
			this.setTextColor(good ? Look.WHITE : BAD);
			if (good) {
				typed.accept(value);
				this.shown = this.source.getAsDouble();
			}
		});
		this.follow();
	}

	/** Shows the real value again, unless the player is typing here. */
	void follow() {
		double now = this.source.getAsDouble();
		if (!this.isFocused() && now != this.shown) {
			this.show(now);
		}
	}

	private void show(final double value) {
		this.shown = value;
		this.following = true;
		this.setTextColor(Look.WHITE);
		this.setValue(format(value));
		this.moveCursorToStart(false);
		this.following = false;
	}

	@Override
	public void setFocused(final boolean focused) {
		boolean left = this.isFocused() && !focused;
		super.setFocused(focused);
		if (left && this.source != null) {
			// Leaving the box also throws away anything that was not a number.
			this.show(this.source.getAsDouble());
		}
	}

	@Override
	public boolean isMouseOver(final double mouseX, final double mouseY) {
		return this.isActive() && mouseX >= this.fieldX && mouseX < this.fieldX + this.fieldWidth && mouseY >= this.fieldY && mouseY < this.fieldY + HEIGHT;
	}

	@Override
	public void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		Look.sprite(graphics, this.isFocused() ? "field_active" : "field", this.fieldX, this.fieldY, this.fieldWidth, HEIGHT);
		graphics.text(Minecraft.getInstance().font, this.letter, this.fieldX + 5, this.fieldY + 4, Look.GUIDE, false);
		super.extractWidgetRenderState(graphics);
	}

	/** Up to four digits after the point, without the zeros nobody needs. */
	static String format(final double value) {
		return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
	}

	static Double parse(final String text) {
		String clean = text.strip().replace(',', '.');
		// Java itself would also take things like "1e9", "NaN" and "5d".
		return clean.matches("[+-]?(\\d{1,9}(\\.\\d{0,12})?|\\.\\d{1,12})") ? Double.valueOf(clean) : null;
	}
}
