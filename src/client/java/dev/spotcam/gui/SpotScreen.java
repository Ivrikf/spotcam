package dev.spotcam.gui;

import dev.spotcam.SpotCamera;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Shared by the mod's screens: the game keeps running behind them, and the buttons sit in one short bar. */
public abstract class SpotScreen extends Screen {
	protected static final int BAR_PADDING = 5;
	protected static final int BUTTON_GAP = 4;
	protected final SpotCamera camera;
	/** All zero while the screen has no bar. */
	private int barX, barY, barWidth, barHeight;

	protected SpotScreen(final Component title, final SpotCamera camera) {
		super(Minecraft.getInstance(), Minecraft.getInstance().font, title);
		this.camera = camera;
	}

	protected abstract Component hint();

	/** Lays the buttons out in as many rows as they need, centred at the bottom or the top edge. */
	protected void layoutBar(final List<InkButton> buttons, final boolean atTop) {
		int limit = this.width - 2 * SpotHud.MARGIN - 2 * BAR_PADDING;
		List<List<InkButton>> rows = new ArrayList<>();
		int used = Integer.MAX_VALUE;
		for (InkButton button : buttons) {
			if (used == Integer.MAX_VALUE || used + BUTTON_GAP + button.getWidth() > limit) {
				rows.add(new ArrayList<>());
				used = -BUTTON_GAP;
			}

			used += BUTTON_GAP + button.getWidth();
			rows.getLast().add(button);
		}

		int widest = Math.min(limit, this.font.width(this.hint()));
		for (var row : rows) {
			widest = Math.max(widest, rowWidth(row));
		}

		this.barWidth = widest + 2 * BAR_PADDING;
		this.barHeight = 2 * BAR_PADDING + 12 + rows.size() * (InkButton.HEIGHT + BUTTON_GAP) - BUTTON_GAP;
		this.barX = (this.width - this.barWidth) / 2;
		this.barY = atTop ? SpotHud.MARGIN : this.height - SpotHud.MARGIN - this.barHeight;
		int y = this.barY + BAR_PADDING + 12;
		for (var row : rows) {
			int x = (this.width - rowWidth(row)) / 2;
			for (InkButton button : row) {
				button.setPosition(x, y);
				this.addRenderableWidget(button);
				x += button.getWidth() + BUTTON_GAP;
			}

			y += InkButton.HEIGHT + BUTTON_GAP;
		}
	}

	private static int rowWidth(final List<InkButton> row) {
		int width = -BUTTON_GAP;
		for (InkButton button : row) {
			width += button.getWidth() + BUTTON_GAP;
		}

		return width;
	}

	protected int barHeight() {
		return this.barHeight;
	}

	protected void removeBar() {
		this.barWidth = 0;
		this.barHeight = 0;
	}

	protected boolean hasBar() {
		return this.barWidth > 0;
	}

	protected boolean overBar(final double x, final double y) {
		return x >= this.barX && x < this.barX + this.barWidth && y >= this.barY && y < this.barY + this.barHeight;
	}

	protected void drawBar(final GuiGraphicsExtractor graphics) {
		graphics.fill(this.barX, this.barY, this.barX + this.barWidth, this.barY + this.barHeight, Look.INK);
		graphics.fill(this.barX, this.barY, this.barX + this.barWidth, this.barY + 1, Look.CHALK_FAINT);
		graphics.centeredText(this.font, this.hint(), this.width / 2, this.barY + BAR_PADDING, Look.HINT);
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics) {
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
