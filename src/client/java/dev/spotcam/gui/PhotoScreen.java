package dev.spotcam.gui;

import dev.spotcam.SpotCamera;
import dev.spotcam.SpotcamClient;
import dev.spotcam.photo.PhotoStore;
import dev.spotcam.photo.SpotPhoto;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/** Lays a reference picture over a camera's view, like tracing paper. */
public final class PhotoScreen extends FramedScreen {
	public PhotoScreen(final SpotCamera camera) {
		super(Component.translatable("spotcam.photo.title"), camera);
	}

	@Override
	protected Component hint() {
		return Component.translatable(this.camera.photo == null ? "spotcam.photo.empty" : "spotcam.photo.hint");
	}

	@Override
	protected void init() {
		SpotPhoto photo = this.camera.photo;
		int bottom = this.height - SpotHud.MARGIN - CandyButton.HEIGHT;
		CandyButton done = new CandyButton(Component.translatable("spotcam.done"), CandyButton.Color.ORANGE, "check", this::onClose);
		done.setPosition(this.width - SpotHud.MARGIN - done.getWidth(), bottom);
		CandyButton choose = new CandyButton(
			Component.translatable("spotcam.photo.choose"), CandyButton.Color.BLUE, "photo", () -> FilePicker.open(this.minecraft, this::take)
		);
		this.addRenderableWidget(done);
		this.addRenderableWidget(choose);
		if (photo == null) {
			choose.setPosition(SpotHud.MARGIN, bottom);
			return;
		}

		CandyButton remove = CandyButton.icon(Component.translatable("spotcam.photo.remove"), CandyButton.Color.RED, "trash", () -> {
			SpotcamClient.setPhoto(this.camera, null);
			this.rebuildWidgets();
		});
		CandyButton turn = CandyButton.icon(Component.translatable("spotcam.photo.turn"), CandyButton.Color.GREEN, "turn", () -> photo.turns = (photo.turns + 1) % 4);
		CandyButton show = CandyButton.icon(
			Component.translatable(photo.visible ? "spotcam.photo.shown" : "spotcam.photo.hidden"),
			photo.visible ? CandyButton.Color.PINK : CandyButton.Color.LAVENDER,
			photo.visible ? "eye" : "eye_off",
			() -> {
				photo.visible = !photo.visible;
				this.rebuildWidgets();
			}
		);
		int x = SpotHud.MARGIN;
		for (CandyButton button : List.of(remove, turn, show)) {
			button.setPosition(x, bottom);
			this.addRenderableWidget(button);
			x += button.getWidth() + 4;
		}

		int side = this.sideRoom();
		Component label = Component.translatable("spotcam.photo.opacity");
		if (side > 0) {
			choose.setPosition(SpotHud.MARGIN, bottom - CandyButton.HEIGHT - 4);
			this.addRenderableWidget(new CandySlider(label, SpotHud.MARGIN, bottom - CandyButton.HEIGHT - 22, side, photo.opacity, v -> photo.opacity = v));
		} else {
			choose.setPosition(x, bottom);
			x += choose.getWidth() + 8;
			int room = done.getX() - 8 - x;
			if (room >= 40) {
				this.addRenderableWidget(new CandySlider(label, x, bottom + 3, room, photo.opacity, v -> photo.opacity = v));
			}
		}
	}

	@Override
	public void onFilesDrop(final List<Path> files) {
		if (!files.isEmpty()) {
			this.take(files.getFirst());
		}
	}

	/** Copies the picture into the mod's folder and shows it. The way the old one was laid out is kept. */
	private void take(final Path file) {
		try {
			SpotPhoto photo = PhotoStore.add(file);
			SpotPhoto old = this.camera.photo;
			if (old != null) {
				photo.opacity = old.opacity;
			}

			SpotcamClient.setPhoto(this.camera, photo);
			SpotcamClient.save();
			this.rebuildWidgets();
		} catch (IOException | RuntimeException e) {
			LoggerFactory.getLogger("spotcam").warn("Could not use the picture", e);
			String format = e instanceof PhotoStore.UnsupportedPicture unsupported ? unsupported.format : null;
			this.say(format == null ? Component.translatable("spotcam.photo.failed") : Component.translatable("spotcam.photo.unsupported", format));
		}
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		SpotPhoto photo = this.camera.photo;
		if (!this.dragging || photo == null) {
			return super.mouseDragged(event, dx, dy);
		}

		float unit = this.frame().height();
		photo.x = Math.clamp(photo.x + (float)dx / unit, -3.0F, 3.0F);
		photo.y = Math.clamp(photo.y + (float)dy / unit, -3.0F, 3.0F);
		return true;
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		SpotPhoto photo = this.camera.photo;
		if (photo != null) {
			photo.zoom = Math.clamp(photo.zoom * (float)Math.pow(1.05, scrollY), SpotPhoto.MIN_ZOOM, SpotPhoto.MAX_ZOOM);
		}

		return true;
	}

	@Override
	public void removed() {
		SpotcamClient.save();
	}
}
