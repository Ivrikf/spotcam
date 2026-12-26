package dev.spotcam.gui;

import dev.spotcam.SpotCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** Shared by the mod's screens: the game keeps running behind them, and short messages can pop up. */
public abstract class SpotScreen extends Screen {
	private static final long MESSAGE_MILLIS = 3500L;
	protected SpotCamera camera;
	private @Nullable Component message;
	private long messageEnd;

	protected SpotScreen(final Component title, final SpotCamera camera) {
		super(Minecraft.getInstance(), Minecraft.getInstance().font, title);
		this.camera = camera;
	}

	protected void say(final Component text) {
		this.message = text;
		this.messageEnd = Util.getMillis() + MESSAGE_MILLIS;
	}

	protected void drawMessage(final GuiGraphicsExtractor graphics) {
		if (this.message != null && Util.getMillis() < this.messageEnd) {
			int width = Math.min(this.width - 2 * SpotHud.MARGIN, this.font.width(this.message) + 17);
			graphics.nextStratum();
			Look.note(graphics, this.font, this.message, (this.width - width) / 2, this.height / 2 - 13, width);
		}
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics) {
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
