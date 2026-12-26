package dev.spotcam.gui;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.spotcam.Shape;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotWorld;
import dev.spotcam.SpotcamClient;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Choose a camera, move and resize its window, and reach everything else it can do. */
public final class LayoutScreen extends SpotScreen {
	private static final int GRIP = 8;
	private static final int SNAP = 5;
	private static final int PADDING = 9;
	private static final int GAP = 4;
	private static final int NAME_WIDTH = 92;

	private enum Drag {
		MOVE,
		RESIZE
	}

	private @Nullable Drag drag;
	private double grabX, grabY;
	private int anchorCornerX, anchorCornerY;
	private boolean snappedX, snappedY;
	private boolean barAtTop;
	private SpotHud.Frame bar = new SpotHud.Frame(0, 0, 0, 0);
	private @Nullable EditBox nameBox;
	private SpotHud.Frame field = new SpotHud.Frame(0, 0, 0, 0);
	/** Removing takes two presses, so a slip does not cost a camera. */
	private boolean removeArmed;

	public LayoutScreen(final SpotCamera camera) {
		super(Component.translatable("spotcam.edit.title"), camera);
		SpotWorld world = SpotcamClient.world();
		if (world != null) {
			world.visible = true;
		}
	}

	@Override
	protected void init() {
		SpotWorld world = SpotcamClient.world();
		if (world == null) {
			return;
		}

		this.camera = world.selected();
		this.placeBar(List.of(this.cameraRow(world), this.toolRow(world)));
		// The box is laid out like any other widget, then its text moves inside the painted field.
		EditBox box = this.nameBox;
		this.field = new SpotHud.Frame(box.getX(), box.getY(), box.getWidth(), box.getHeight());
		box.setBordered(false);
		box.setPosition(box.getX() + 6, box.getY() + 5);
		box.setWidth(box.getWidth() - 12);
		box.setHeight(9);
		if (this.barShouldMove()) {
			this.barAtTop = !this.barAtTop;
			this.rebuildWidgets();
		}
	}

	private List<AbstractWidget> cameraRow(final SpotWorld world) {
		List<AbstractWidget> row = new ArrayList<>();
		for (int i = 0; i < world.cameras.size(); i++) {
			int index = i;
			SpotCamera other = world.cameras.get(i);
			row.add(new CameraCard(other, other == this.camera, () -> {
				world.select(index);
				this.refresh();
			}));
		}

		if (!world.isFull()) {
			row.add(CandyButton.icon(Component.translatable("spotcam.add"), CandyButton.Color.GREEN, "plus", () -> {
				this.say(SpotcamClient.addHere(this.minecraft));
				this.refresh();
			}));
			row.add(CandyButton.icon(Component.translatable("spotcam.paste"), CandyButton.Color.BLUE, "paste", () -> {
				this.say(SpotcamClient.addShared(this.minecraft, this.minecraft.keyboardHandler.getClipboard()));
				this.refresh();
			}));
		}

		this.nameBox = new EditBox(this.font, 0, 0, NAME_WIDTH, 18, Component.translatable("spotcam.name"));
		this.nameBox.setMaxLength(SpotCamera.MAX_NAME);
		this.nameBox.setValue(this.camera.name);
		String unnamed = Component.translatable("spotcam.camera", world.cameras.indexOf(this.camera) + 1).getString();
		this.nameBox.setHint(Component.literal(unnamed));
		SpotCamera named = this.camera;
		this.nameBox.setResponder(text -> named.name = SpotCamera.cleanName(text));
		row.add(this.nameBox);
		return row;
	}

	private List<AbstractWidget> toolRow(final SpotWorld world) {
		SpotCamera camera = this.camera;
		Shape shape = camera.shape;
		List<AbstractWidget> row = new ArrayList<>();
		row.add(new CandyButton(Component.translatable("spotcam.aim"), CandyButton.Color.BLUE, "aim", () -> this.minecraft.gui.setScreen(new AimScreen(camera))));
		row.add(
			new CandyButton(Component.translatable("spotcam.photo"), CandyButton.Color.PINK, "photo", () -> this.minecraft.gui.setScreen(new PhotoScreen(camera)))
		);
		String shapeName = shape.name().toLowerCase(Locale.ROOT);
		row.add(
			CandyButton.icon(
				Component.translatable("spotcam.shape", Component.translatable("spotcam.shape." + shapeName)),
				CandyButton.Color.GREEN,
				"shape_" + shapeName,
				() -> {
					camera.shape = shape.next();
					this.refresh();
				}
			)
		);
		row.add(CandyButton.icon(Component.translatable("spotcam.move_here"), CandyButton.Color.GREEN, "here", () -> {
			SpotcamClient.bringHere(this.minecraft, camera);
			this.say(Component.translatable("spotcam.moved"));
		}));
		row.add(
			CandyButton.icon(
				Component.translatable(camera.showPlace ? "spotcam.place_shown" : "spotcam.place_hidden"),
				camera.showPlace ? CandyButton.Color.PINK : CandyButton.Color.LAVENDER,
				"place",
				() -> {
					camera.showPlace = !camera.showPlace;
					this.refresh();
				}
			)
		);
		row.add(
			CandyButton.icon(
				Component.translatable(camera.showPlayer ? "spotcam.me_shown" : "spotcam.me_hidden"),
				camera.showPlayer ? CandyButton.Color.PINK : CandyButton.Color.LAVENDER,
				camera.showPlayer ? "eye" : "eye_off",
				() -> {
					camera.showPlayer = !camera.showPlayer;
					this.refresh();
				}
			)
		);
		row.add(
			CandyButton.icon(
				Component.translatable(camera.pinned ? "spotcam.pinned" : "spotcam.pin"),
				camera.pinned ? CandyButton.Color.PINK : CandyButton.Color.LAVENDER,
				"pin",
				() -> {
					if (!camera.pinned && !world.canPin(camera)) {
						this.say(Component.translatable("spotcam.pin.full", SpotWorld.MAX_WINDOWS));
						return;
					}

					camera.pinned = !camera.pinned;
					this.refresh();
				}
			)
		);
		row.add(CandyButton.icon(Component.translatable("spotcam.share"), CandyButton.Color.BLUE, "share", () -> {
			this.minecraft.keyboardHandler.setClipboard(SpotcamClient.shareCode(this.minecraft, camera));
			this.say(Component.translatable("spotcam.share.done"));
		}));
		row.add(
			this.removeArmed
				? new CandyButton(Component.translatable("spotcam.remove.sure"), CandyButton.Color.RED, "trash", this::removeCamera)
				: CandyButton.icon(Component.translatable("spotcam.remove"), CandyButton.Color.RED, "trash", () -> {
					this.removeArmed = true;
					this.rebuildWidgets();
				})
		);
		row.add(new CandyButton(Component.translatable("spotcam.done"), CandyButton.Color.ORANGE, "check", this::onClose));
		return row;
	}

	private void removeCamera() {
		SpotcamClient.removeCamera(this.camera);
		if (SpotcamClient.world() == null) {
			this.minecraft.gui.setScreen(null);
		} else {
			this.refresh();
		}
	}

	private void refresh() {
		this.removeArmed = false;
		SpotcamClient.save();
		this.rebuildWidgets();
	}

	/** Lays the rows out in one panel. A row that is too long for the screen continues on the next line. */
	private void placeBar(final List<List<AbstractWidget>> rows) {
		int limit = this.width - 2 * SpotHud.MARGIN - 2 * PADDING;
		List<List<AbstractWidget>> lines = new ArrayList<>();
		for (List<AbstractWidget> row : rows) {
			List<AbstractWidget> line = new ArrayList<>();
			for (AbstractWidget widget : row) {
				if (!line.isEmpty() && lineWidth(line) + GAP + widget.getWidth() > limit) {
					lines.add(line);
					line = new ArrayList<>();
				}

				line.add(widget);
			}

			lines.add(line);
		}

		int width = lines.stream().mapToInt(LayoutScreen::lineWidth).max().orElse(0) + 2 * PADDING;
		int height = lines.stream().mapToInt(LayoutScreen::lineHeight).sum() + (lines.size() - 1) * (GAP + 2) + 2 * PADDING;
		int top = this.barAtTop ? SpotHud.MARGIN : this.height - SpotHud.MARGIN - height;
		this.bar = new SpotHud.Frame((this.width - width) / 2, top, width, height);
		int y = top + PADDING - 1;
		for (List<AbstractWidget> line : lines) {
			int x = (this.width - lineWidth(line)) / 2;
			int lineHeight = lineHeight(line);
			for (AbstractWidget widget : line) {
				widget.setPosition(x, y + (lineHeight - widget.getHeight()) / 2);
				this.addRenderableWidget(widget);
				x += widget.getWidth() + GAP;
			}

			y += lineHeight + GAP + 2;
		}
	}

	private static int lineWidth(final List<AbstractWidget> line) {
		return line.stream().mapToInt(widget -> widget.getWidth() + GAP).sum() - GAP;
	}

	private static int lineHeight(final List<AbstractWidget> line) {
		return line.stream().mapToInt(AbstractWidget::getHeight).max().orElse(0);
	}

	/** Whether the bar covers less of the window from the other edge. */
	private boolean barShouldMove() {
		SpotHud.Frame frame = this.frame();
		int reach = this.bar.height() + SpotHud.MARGIN;
		int coveredAtTop = Math.max(0, reach - frame.y());
		int coveredAtBottom = Math.max(0, frame.y() + frame.height() - (this.height - reach));
		return this.barAtTop ? coveredAtBottom < coveredAtTop || coveredAtBottom == 0 : coveredAtTop < coveredAtBottom;
	}

	private void keepBarClear() {
		if (this.barShouldMove()) {
			this.barAtTop = !this.barAtTop;
			this.rebuildWidgets();
		}
	}

	private SpotHud.Frame frame() {
		return SpotHud.frame(this.width, this.height, this.camera);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		SpotHud.Frame frame = this.frame();
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		SpotWorld world = SpotcamClient.world();
		if (world != null) {
			for (SpotCamera other : world.windows()) {
				if (other != this.camera) {
					SpotHud.drawWindow(graphics, other, SpotHud.frame(this.width, this.height, other), false, false);
				}
			}
		}

		graphics.fill(0, 0, this.width, this.height, Look.SHADE);
		if (this.drag == Drag.MOVE) {
			int cx = frame.x() + frame.width() / 2;
			int cy = frame.y() + frame.height() / 2;
			if (this.snappedX) graphics.fill(cx, 0, cx + 1, this.height, Look.GUIDE);
			if (this.snappedY) graphics.fill(0, cy, this.width, cy + 1, Look.GUIDE);
		}

		graphics.nextStratum();
		boolean overBar = this.bar.contains(mouseX, mouseY);
		boolean overCorner = !overBar && this.overCorner(frame, mouseX, mouseY);
		boolean overWindow = !overBar && frame.contains(mouseX, mouseY);
		SpotHud.drawWindow(graphics, this.camera, frame, this.drag != null || overCorner || overWindow, true);
		for (int corner = 0; corner < 4; corner++) {
			int x = frame.x() - 2 + (corner % 2) * (frame.width() + 4);
			int y = frame.y() - 2 + (corner / 2) * (frame.height() + 4);
			Look.sprite(graphics, "knob", x - Look.KNOB / 2, y - Look.KNOB / 2, Look.KNOB, Look.KNOB);
		}

		if (this.drag == Drag.RESIZE || overCorner) {
			graphics.requestCursor(CursorTypes.CROSSHAIR);
		} else if (this.drag == Drag.MOVE || overWindow) {
			graphics.requestCursor(CursorTypes.RESIZE_ALL);
		}

		graphics.nextStratum();
		Look.sprite(graphics, "panel", this.bar.x(), this.bar.y(), this.bar.width(), this.bar.height());
		Look.sprite(graphics, this.nameBox != null && this.nameBox.isFocused() ? "field_active" : "field", this.field.x(), this.field.y(), this.field.width(), this.field.height());
		super.extractRenderState(graphics);
		this.drawMessage(graphics);
	}

	private boolean overCorner(final SpotHud.Frame frame, final double x, final double y) {
		boolean nearX = Math.abs(x - frame.x()) <= GRIP || Math.abs(x - frame.x() - frame.width()) <= GRIP;
		boolean nearY = Math.abs(y - frame.y()) <= GRIP || Math.abs(y - frame.y() - frame.height()) <= GRIP;
		return nearX && nearY;
	}

	/** A picture dropped anywhere on this screen goes to the chosen camera. */
	@Override
	public void onFilesDrop(final List<Path> files) {
		PhotoScreen screen = new PhotoScreen(this.camera);
		this.minecraft.gui.setScreen(screen);
		screen.onFilesDrop(files);
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick) || this.bar.contains(event.x(), event.y())) {
			return true;
		}

		this.setFocused(null);
		SpotHud.Frame frame = this.frame();
		if (!event.isLeftMouse()) {
			return false;
		}

		if (this.overCorner(frame, event.x(), event.y())) {
			this.drag = Drag.RESIZE;
			// The opposite corner stays put while this one is dragged.
			this.anchorCornerX = event.x() < frame.x() + frame.width() / 2.0 ? frame.x() + frame.width() : frame.x();
			this.anchorCornerY = event.y() < frame.y() + frame.height() / 2.0 ? frame.y() + frame.height() : frame.y();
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
			this.moveTo(event.x() - this.grabX, event.y() - this.grabY);
			return true;
		}

		if (this.drag == Drag.RESIZE) {
			boolean growsLeft = event.x() < this.anchorCornerX;
			boolean growsUp = event.y() < this.anchorCornerY;
			Shape shape = this.camera.shape;
			this.setSize(Math.max(Math.abs(event.x() - this.anchorCornerX) / shape.width, Math.abs(event.y() - this.anchorCornerY) / shape.height));
			SpotHud.Frame frame = this.frame();
			this.moveTo(growsLeft ? this.anchorCornerX - frame.width() : this.anchorCornerX, growsUp ? this.anchorCornerY - frame.height() : this.anchorCornerY);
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
		this.setSize(before.width() / this.camera.shape.width * (1.0 + 0.06 * scrollY));
		SpotHud.Frame after = this.frame();
		this.moveTo(before.x() + (before.width() - after.width()) / 2.0, before.y() + (before.height() - after.height()) / 2.0);
		this.keepBarClear();
		return true;
	}

	private void setSize(final double size) {
		double room = Math.min(this.width, this.height) - 2 * SpotHud.MARGIN;
		this.camera.size = (float)Math.clamp(size / room, SpotCamera.MIN_SIZE, SpotCamera.MAX_SIZE);
	}

	private void moveTo(final double x, final double y) {
		SpotHud.Frame frame = this.frame();
		double roomX = Math.max(1, this.width - 2 * SpotHud.MARGIN - frame.width());
		double roomY = Math.max(1, SpotHud.roomY(this.height, this.camera) - frame.height());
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
		if (this.nameBox != null && this.nameBox.isFocused()) {
			if (event.isEscape() || event.isConfirmation()) {
				this.setFocused(null);
				return true;
			}

			return super.keyPressed(event);
		}

		SpotWorld world = SpotcamClient.world();
		if (SpotcamClient.EDIT.matches(event)) {
			this.onClose();
			return true;
		}

		if (SpotcamClient.NEXT.matches(event) && world != null) {
			world.select(world.selected + 1);
			this.refresh();
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		SpotcamClient.save();
	}
}
