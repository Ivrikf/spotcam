package dev.spotcam.gui;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A glossy pixel button. It sinks while the mouse holds it and acts when it is let go. */
final class CandyButton extends AbstractButton {
	static final int HEIGHT = 20;
	private static final int PADDING = 8;
	private static final int ICON = 9;
	private static final int GAP = 4;

	enum Color {
		BLUE(0xFF27327F),
		GREEN(0xFF17513F),
		ORANGE(0xFF8F3420),
		RED(0xFF6E1B39),
		LAVENDER(0xFF3B365A),
		PINK(0xFF66205D);

		private final int shadow;

		Color(final int shadow) {
			this.shadow = shadow;
		}
	}

	private final Color color;
	private final String icon;
	private final Runnable action;
	private final boolean iconOnly;
	private boolean held;

	CandyButton(final Component label, final Color color, final String icon, final Runnable action) {
		this(label, color, icon, false, action);
	}

	/** A small button without words. Its label shows up when the mouse rests on it. */
	static CandyButton icon(final Component label, final Color color, final String icon, final Runnable action) {
		CandyButton button = new CandyButton(label, color, icon, true, action);
		button.setTooltip(Tooltip.create(label));
		return button;
	}

	private CandyButton(final Component label, final Color color, final String icon, final boolean iconOnly, final Runnable action) {
		super(0, 0, 2 * PADDING + ICON + (iconOnly ? 0 : GAP + Minecraft.getInstance().font.width(label)), HEIGHT, label);
		this.iconOnly = iconOnly;
		this.color = color;
		this.icon = icon;
		this.action = action;
	}

	@Override
	public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
		this.held = true;
	}

	@Override
	public void onRelease(final MouseButtonEvent event) {
		boolean act = this.held && this.isMouseOver(event.x(), event.y());
		this.held = false;
		if (act) {
			this.action.run();
		}
	}

	/** Reached from the keyboard only. The mouse goes through {@link #onRelease}. */
	@Override
	public void onPress(final InputWithModifiers input) {
		this.action.run();
	}

	@Override
	protected void extractContents(final GuiGraphicsExtractor graphics) {
		boolean pressed = this.held && this.isHovered();
		String state = pressed ? "pressed" : this.isHighlighted() || this.held ? "hover" : "normal";
		Look.sprite(graphics, "button_" + this.color.name().toLowerCase(Locale.ROOT) + "_" + state, this.getX(), this.getY(), this.width, this.height);
		int x = this.getX() + PADDING;
		int y = this.getY() + 4 + (pressed ? 2 : 0);
		Look.icon(graphics, this.icon, x + 1, y + 1, this.color.shadow);
		Look.icon(graphics, this.icon, x, y, Look.WHITE);
		if (this.iconOnly) {
			return;
		}

		Font font = Minecraft.getInstance().font;
		int textX = x + ICON + GAP;
		graphics.text(font, this.getMessage(), textX + 1, y + 1, this.color.shadow, false);
		graphics.text(font, this.getMessage(), textX, y, Look.WHITE, false);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
