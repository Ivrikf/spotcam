package dev.spotcam.gui;

import it.unimi.dsi.fastutil.floats.FloatConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A value between 0 and 1: a sunken track with an orange knob. */
final class CandySlider extends AbstractWidget {
	static final int HEIGHT = 13;
	private final FloatConsumer changed;
	private float value;

	CandySlider(final Component label, final int x, final int y, final int width, final float value, final FloatConsumer changed) {
		super(x, y, width, HEIGHT, label);
		this.value = value;
		this.changed = changed;
	}

	private void set(final double value) {
		this.value = (float)Math.clamp(value, 0.0, 1.0);
		this.changed.accept(this.value);
	}

	private void follow(final double mouseX) {
		this.set((mouseX - this.getX() - Look.KNOB / 2.0) / (this.width - Look.KNOB));
	}

	@Override
	public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
		this.follow(event.x());
	}

	@Override
	protected void onDrag(final MouseButtonEvent event, final double dx, final double dy) {
		this.follow(event.x());
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (event.isLeft() || event.isRight()) {
			this.set(this.value + (event.isRight() ? 0.05 : -0.05));
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		int knobX = this.getX() + Math.round((this.width - Look.KNOB) * this.value);
		Look.sprite(graphics, "track", this.getX(), this.getY() + 3, this.width, 7);
		if (knobX + 5 > this.getX() + 8) {
			Look.sprite(graphics, "track_fill", this.getX(), this.getY() + 3, knobX + 5 - this.getX(), 7);
		}

		Look.sprite(graphics, "knob", knobX, this.getY() + 1, Look.KNOB, Look.KNOB);
		this.handleCursor(graphics);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, this.getMessage());
	}
}
