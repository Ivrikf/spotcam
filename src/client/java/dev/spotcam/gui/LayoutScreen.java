package dev.spotcam.gui;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotcamClient;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Move and resize the window, and reach everything else the camera can do. */
public final class LayoutScreen extends SpotScreen {
	private static final int GRIP = 8;
	private static final int SNAP = 5;

	private enum Drag {
		MOVE,
		RESIZE
	}

	private @Nullable Drag drag;
	private double grabX, grabY;
	private int anchorCornerX, anchorCornerY;
	private boolean snappedX, snappedY;
	private boolean barAtTop;

	public LayoutScreen(final SpotCamera camera) {
		super(Component.translatable("spotcam.edit.title"), camera);
		camera.enabled = true;
	}

	@Override
	protected Component hint() {
		return Component.translatable("spotcam.edit.hint");
	}

	@Override
	protected void init() {
		boolean shown = this.camera.showPlayer;
		this.layoutBar(
			List.of(
				new CandyButton(
					Component.translatable("spotcam.aim"), CandyButton.Color.BLUE, "aim", () -> this.minecraft.gui.setScreen(new AimScreen(this.camera))
				),
				new CandyButton(Component.translatable("spotcam.move_here"), CandyButton.Color.GREEN, "here", () -> SpotcamClient.placeHere(this.minecraft)),
				new CandyButton(
					Component.translatable(shown ? "spotcam.me_shown" : "spotcam.me_hidden"),
					shown ? CandyButton.Color.PINK : CandyButton.Color.LAVENDER,
					shown ? "eye" : "eye_off",
					() -> {
						this.camera.showPlayer = !this.camera.showPlayer;
						this.rebuildWidgets();
					}
				),
				new CandyButton(Component.translatable("spotcam.remove"), CandyButton.Color.RED, "trash", () -> {
					SpotcamClient.removeCamera();
					this.minecraft.gui.setScreen(null);
				}),
				new CandyButton(Component.translatable("spotcam.done"), CandyButton.Color.ORANGE, "check", this::onClose)
			),
			this.barAtTop
		);
		this.keepBarClear();
	}

	/** Moves the bar to the other edge when it would cover the window. */
	private void keepBarClear() {
		SpotHud.Frame frame = this.frame();
		int reach = this.barHeight() + SpotHud.MARGIN;
		boolean coversBottom = frame.y() + frame.size() > this.height - reach;
		boolean coversTop = frame.y() < reach;
		boolean top = coversBottom && !coversTop || (coversBottom && frame.y() + frame.size() / 2 > this.height / 2);
		if (top != this.barAtTop) {
			this.barAtTop = top;
			this.rebuildWidgets();
		}
	}

	private SpotHud.Frame frame() {
		return SpotHud.frame(this.width, this.height, this.camera);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		SpotHud.Frame frame = this.frame();
		graphics.fill(0, 0, this.width, this.height, Look.SHADE);
		if (this.drag == Drag.MOVE) {
			int cx = frame.x() + frame.size() / 2;
			int cy = frame.y() + frame.size() / 2;
			if (this.snappedX) graphics.fill(cx, 0, cx + 1, this.height, Look.GUIDE);
			if (this.snappedY) graphics.fill(0, cy, this.width, cy + 1, Look.GUIDE);
		}

		boolean active = this.drag != null || frame.contains(graphics.mouseX(), graphics.mouseY()) || this.overCorner(frame, graphics.mouseX(), graphics.mouseY());
		SpotHud.drawWindow(graphics, frame, active);
		for (int corner = 0; corner < 4; corner++) {
			int x = frame.x() - 2 + (corner % 2) * (frame.size() + 4);
			int y = frame.y() - 2 + (corner / 2) * (frame.size() + 4);
			Look.sprite(graphics, "knob", x - Look.KNOB / 2, y - Look.KNOB / 2, Look.KNOB, Look.KNOB);
		}

		if (this.drag == Drag.RESIZE || this.overCorner(frame, graphics.mouseX(), graphics.mouseY())) {
			graphics.requestCursor(CursorTypes.CROSSHAIR);
		} else if (this.drag == Drag.MOVE || frame.contains(graphics.mouseX(), graphics.mouseY()) && !this.overBar(graphics.mouseX(), graphics.mouseY())) {
			graphics.requestCursor(CursorTypes.RESIZE_ALL);
		}

		graphics.nextStratum();
		this.drawBar(graphics);
		super.extractRenderState(graphics);
	}

	private boolean overCorner(final SpotHud.Frame frame, final double x, final double y) {
		boolean nearX = Math.abs(x - frame.x()) <= GRIP || Math.abs(x - frame.x() - frame.size()) <= GRIP;
		boolean nearY = Math.abs(y - frame.y()) <= GRIP || Math.abs(y - frame.y() - frame.size()) <= GRIP;
		return nearX && nearY;
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick) || this.overBar(event.x(), event.y())) {
			return true;
		}

		SpotHud.Frame frame = this.frame();
		if (!event.isLeftMouse()) {
			return false;
		}

		if (this.overCorner(frame, event.x(), event.y())) {
			this.drag = Drag.RESIZE;
			// The opposite corner stays put while this one is dragged.
			this.anchorCornerX = event.x() < frame.x() + frame.size() / 2.0 ? frame.x() + frame.size() : frame.x();
			this.anchorCornerY = event.y() < frame.y() + frame.size() / 2.0 ? frame.y() + frame.size() : frame.y();
			return true;
		}

		if (frame.contains(event.x(), event.y())) {
			this.drag = Drag.MOVE;
			this.grabX = event.x() - frame.x();
			this.grabY = event.y() - frame.y();
			return true;
		}

		return false;
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.drag == Drag.MOVE) {
			this.moveTo(event.x() - this.grabX, event.y() - this.grabY, this.frame().size());
			return true;
		}

		if (this.drag == Drag.RESIZE) {
			double side = Math.max(Math.abs(event.x() - this.anchorCornerX), Math.abs(event.y() - this.anchorCornerY));
			boolean growsLeft = event.x() < this.anchorCornerX;
			boolean growsUp = event.y() < this.anchorCornerY;
			this.setSize(side);
			int size = this.frame().size();
			this.moveTo(growsLeft ? this.anchorCornerX - size : this.anchorCornerX, growsUp ? this.anchorCornerY - size : this.anchorCornerY, size);
			return true;
		}

		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.drag != null) {
			this.drag = null;
			this.keepBarClear();
			SpotcamClient.save();
			return true;
		}

		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		SpotHud.Frame before = this.frame();
		this.setSize(before.size() * (1.0 + 0.06 * scrollY));
		int size = this.frame().size();
		this.moveTo(before.x() + (before.size() - size) / 2.0, before.y() + (before.size() - size) / 2.0, size);
		this.keepBarClear();
		return true;
	}

	private void setSize(final double side) {
		double room = Math.min(this.width, this.height) - 2 * SpotHud.MARGIN;
		this.camera.size = (float)Math.clamp(side / room, SpotCamera.MIN_SIZE, SpotCamera.MAX_SIZE);
	}

	private void moveTo(final double x, final double y, final int size) {
		double roomX = Math.max(1, this.width - 2 * SpotHud.MARGIN - size);
		double roomY = Math.max(1, this.height - 2 * SpotHud.MARGIN - size);
		double px = Math.clamp(x - SpotHud.MARGIN, 0, roomX);
		double py = Math.clamp(y - SpotHud.MARGIN, 0, roomY);
		this.snappedX = Math.abs(px - roomX / 2) <= SNAP;
		this.snappedY = Math.abs(py - roomY / 2) <= SNAP;
		this.camera.anchorX = (float)(snap(px, roomX) / roomX);
		this.camera.anchorY = (float)(snap(py, roomY) / roomY);
	}

	private static double snap(final double value, final double room) {
		if (value <= SNAP) return 0;
		if (value >= room - SNAP) return room;
		return Math.abs(value - room / 2) <= SNAP ? room / 2 : value;
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (SpotcamClient.EDIT.matches(event)) {
			this.onClose();
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		SpotcamClient.save();
	}
}
