package dev.spotcam.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotcamClient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.DoubleConsumer;
import java.util.function.DoublePredicate;
import java.util.function.DoubleSupplier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Turns, moves and zooms a camera while looking through it. */
public final class AimScreen extends FramedScreen {
	private static final double MOVE_PER_SECOND = 6.0;
	private final double startX, startY, startZ;
	private final float startYaw, startPitch, startFov;
	private final Set<KeyMapping> held = new HashSet<>();
	private final List<NumberField> fields = new ArrayList<>();
	private boolean saved;
	private long lastFrame;

	public AimScreen(final SpotCamera camera) {
		super(Component.translatable("spotcam.aim.title"), camera);
		this.startX = camera.x;
		this.startY = camera.y;
		this.startZ = camera.z;
		this.startYaw = camera.yaw;
		this.startPitch = camera.pitch;
		this.startFov = camera.fov;
	}

	@Override
	protected Component hint() {
		return Component.translatable("spotcam.aim.hint");
	}

	@Override
	protected void init() {
		this.held.clear();
		CandyButton cancel = new CandyButton(Component.translatable("spotcam.cancel"), CandyButton.Color.LAVENDER, "cross", this::onClose);
		CandyButton save = new CandyButton(Component.translatable("spotcam.save"), CandyButton.Color.GREEN, "check", this::saveAndClose);
		int y = this.height - SpotHud.MARGIN - CandyButton.HEIGHT;
		cancel.setPosition(SpotHud.MARGIN, y);
		save.setPosition(this.width - SpotHud.MARGIN - save.getWidth(), y);
		this.addRenderableWidget(cancel);
		this.addRenderableWidget(save);
		this.addFields(cancel.getX() + cancel.getWidth() + 6, save.getX() - 6, y);
	}

	/** Exact numbers to read and type over: in a column beside the picture, or in a row under it. */
	private void addFields(final int left, final int right, final int bottom) {
		this.fields.clear();
		int side = this.sideRoom();
		int gap = 3;
		int count = side > 0 || right - left >= 5 * 46 ? 5 : right - left >= 3 * 46 ? 3 : 0;
		int width = side > 0 ? side : Math.min(76, (right - left + gap) / Math.max(1, count) - gap);
		int x = side > 0 ? SpotHud.MARGIN : left + (right - left - count * (width + gap) + gap) / 2;
		int y = side > 0 ? bottom - 8 - count * (NumberField.HEIGHT + gap) : bottom + 2;
		SpotCamera camera = this.camera;
		String[] letters = {"X", "Y", "Z", "↔", "↕"};
		String[] names = {"spotcam.aim.x", "spotcam.aim.y", "spotcam.aim.z", "spotcam.aim.yaw", "spotcam.aim.pitch"};
		DoubleSupplier[] sources = {() -> camera.x, () -> camera.y, () -> camera.z, () -> camera.yaw, () -> camera.pitch};
		DoubleConsumer[] targets = {v -> camera.x = v, v -> camera.y = v, v -> camera.z = v, v -> camera.yaw = (float)v, v -> camera.pitch = (float)v};
		DoublePredicate[] limits = {SpotCamera::inWorld, SpotCamera::inWorld, SpotCamera::inWorld, v -> Math.abs(v) <= 360, v -> Math.abs(v) <= 90};
		for (int i = 0; i < count; i++) {
			NumberField field = new NumberField(
				Component.translatable(names[i]), letters[i], x, y, width, sources[i], limits[i], targets[i], this::pasteAll
			);
			field.setTooltip(Tooltip.create(Component.translatable(names[i])));
			this.fields.add(this.addRenderableWidget(field));
			if (side > 0) {
				y += NumberField.HEIGHT + gap;
			} else {
				x += width + gap;
			}
		}
	}

	/** Takes a whole pasted place, like "192.11 64 -8.5" or the command the game copies with F3 + C. */
	private boolean pasteAll(final String text) {
		List<Double> numbers = Arrays.stream(text.strip().split("[\\s/]+")).map(NumberField::parse).filter(Objects::nonNull).toList();
		if (numbers.size() < 3) {
			return false;
		}

		int start = numbers.size() >= 5 ? numbers.size() - 5 : numbers.size() - 3;
		if (!numbers.subList(start, start + 3).stream().allMatch(SpotCamera::inWorld)) {
			return false;
		}

		boolean direction = numbers.size() >= 5 && Math.abs(numbers.get(start + 4)) <= 90;
		this.camera
			.moveTo(
				new Vec3(numbers.get(start), numbers.get(start + 1), numbers.get(start + 2)),
				direction ? Mth.wrapDegrees(numbers.get(start + 3).floatValue()) : this.camera.yaw,
				direction ? numbers.get(start + 4).floatValue() : this.camera.pitch
			);
		this.minecraft.execute(() -> this.setFocused(null));
		return true;
	}

	private boolean isTyping() {
		return this.getFocused() instanceof NumberField;
	}

	@Override
	public void update(final DeltaTracker deltaTracker) {
		super.update(deltaTracker);
		long now = System.nanoTime();
		double seconds = this.lastFrame == 0 ? 0 : Math.min(0.1, (now - this.lastFrame) / 1.0e9);
		this.lastFrame = now;
		var options = this.minecraft.options;
		double forward = this.axis(options.keyUp, options.keyDown);
		double side = this.axis(options.keyRight, options.keyLeft);
		double up = this.axis(options.keyJump, options.keyShift);
		if (forward != 0 || side != 0 || up != 0) {
			double step = MOVE_PER_SECOND * seconds;
			double yaw = Math.toRadians(this.camera.yaw);
			this.camera.x += (-Math.sin(yaw) * forward - Math.cos(yaw) * side) * step;
			this.camera.z += (Math.cos(yaw) * forward - Math.sin(yaw) * side) * step;
			this.camera.y += up * step;
		}

		this.fields.forEach(NumberField::follow);
	}

	private double axis(final KeyMapping positive, final KeyMapping negative) {
		return (this.held.contains(positive) ? 1 : 0) - (this.held.contains(negative) ? 1 : 0);
	}

	@Override
	protected void extractOverlay(final GuiGraphicsExtractor graphics, final SpotHud.Frame frame) {
		// Thirds, the way a draughtsman squares up a drawing.
		for (int i = 1; i < 3; i++) {
			int x = frame.x() + frame.width() * i / 3;
			int y = frame.y() + frame.height() * i / 3;
			graphics.fill(x, frame.y(), x + 1, frame.y() + frame.height(), Look.GRID);
			graphics.fill(frame.x(), y, frame.x() + frame.width(), y + 1, Look.GRID);
		}

		Component zoom = Component.translatable("spotcam.aim.fov", Math.round(this.camera.fov));
		int width = this.font.width(zoom) + 17;
		Look.note(graphics, this.font, zoom, this.width - SpotHud.MARGIN - width, this.sideRoom() > 0 ? SpotHud.MARGIN : 3, width);
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (!this.dragging) {
			return super.mouseDragged(event, dx, dy);
		}

		// The world follows the pointer: a drag across the screen turns by what the screen shows.
		float degreesPerUnit = this.screenFov() / this.height;
		this.camera.yaw = Mth.wrapDegrees(this.camera.yaw - (float)dx * degreesPerUnit);
		this.camera.pitch = Math.clamp(this.camera.pitch - (float)dy * degreesPerUnit, -90.0F, 90.0F);
		return true;
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		this.camera.fov = Math.clamp(this.camera.fov * (float)Math.pow(0.93, scrollY), SpotCamera.MIN_FOV, SpotCamera.MAX_FOV);
		return true;
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.isTyping()) {
			if (event.isEscape() || event.isConfirmation()) {
				this.setFocused(null);
				return true;
			}

			this.held.clear();
			return super.keyPressed(event);
		}

		if (event.key() == InputConstants.KEY_RETURN) {
			this.saveAndClose();
			return true;
		}

		var options = this.minecraft.options;
		for (KeyMapping key : List.of(options.keyUp, options.keyDown, options.keyLeft, options.keyRight, options.keyJump, options.keyShift)) {
			if (key.matches(event)) {
				this.held.add(key);
				return true;
			}
		}

		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(final KeyEvent event) {
		this.held.removeIf(key -> key.matches(event));
		return super.keyReleased(event);
	}

	private void saveAndClose() {
		this.saved = true;
		SpotcamClient.save();
		this.onClose();
	}

	@Override
	public void removed() {
		if (!this.saved) {
			this.camera.x = this.startX;
			this.camera.y = this.startY;
			this.camera.z = this.startZ;
			this.camera.yaw = this.startYaw;
			this.camera.pitch = this.startPitch;
			this.camera.fov = this.startFov;
		}
	}
}
