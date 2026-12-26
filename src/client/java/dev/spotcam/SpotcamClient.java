package dev.spotcam;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spotcam.gui.FramedScreen;
import dev.spotcam.gui.LayoutScreen;
import dev.spotcam.gui.SpotHud;
import dev.spotcam.photo.PhotoStore;
import dev.spotcam.photo.SpotPhoto;
import dev.spotcam.render.SpotView;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SpotcamClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("spotcam");
	private static final KeyMapping.Category KEYS = KeyMapping.Category.register(id("keys"));
	public static final KeyMapping PLACE = new KeyMapping("key.spotcam.place", InputConstants.KEY_N, KEYS);
	public static final KeyMapping EDIT = new KeyMapping("key.spotcam.edit", InputConstants.KEY_B, KEYS);
	public static final KeyMapping TOGGLE = new KeyMapping("key.spotcam.toggle", InputConstants.KEY_V, KEYS);
	public static final KeyMapping NEXT = new KeyMapping("key.spotcam.next", InputConstants.KEY_K, KEYS);
	private static final SpotStore STORE = new SpotStore();
	private static final Map<SpotCamera, SpotView> VIEWS = new IdentityHashMap<>();
	private static @Nullable String worldKey;
	private static boolean broken;
	private static int turn;

	public static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath("spotcam", path);
	}

	@Override
	public void onInitializeClient() {
		STORE.load();
		for (KeyMapping key : List.of(PLACE, EDIT, TOGGLE, NEXT)) {
			KeyMappingHelper.registerKeyMapping(key);
		}

		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("window"), new SpotHud());
		ClientTickEvents.END_CLIENT_TICK.register(SpotcamClient::tick);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			closeViews();
			PhotoStore.unloadAll();
		});
	}

	/** The cameras here, or null while there are none. */
	public static @Nullable SpotWorld world() {
		SpotWorld world = STORE.get(worldKey);
		return world == null || world.cameras.isEmpty() ? null : world;
	}

	/** The chosen camera, or null while there is none. */
	public static @Nullable SpotCamera camera() {
		SpotWorld world = world();
		return world == null ? null : world.selected();
	}

	public static @Nullable SpotView view(final SpotCamera camera) {
		return VIEWS.get(camera);
	}

	/** What a camera is called on screen: its own name, or its number. */
	public static Component nameOf(final SpotCamera camera) {
		SpotWorld world = world();
		int number = world == null ? 1 : world.cameras.indexOf(camera) + 1;
		return camera.name.isEmpty() ? Component.translatable("spotcam.camera", number) : Component.literal(camera.name);
	}

	/** False once drawing a camera has failed. */
	public static boolean isHealthy() {
		return !broken;
	}

	public static void save() {
		STORE.save();
	}

	private static void tick(final Minecraft minecraft) {
		worldKey = SpotStore.keyFor(minecraft);
		if (worldKey == null || minecraft.player == null) {
			closeViews();
			broken = false;
			return;
		}

		while (PLACE.consumeClick()) {
			minecraft.player.sendOverlayMessage(addHere(minecraft));
		}

		while (TOGGLE.consumeClick()) {
			SpotWorld world = worldOrHint(minecraft);
			if (world != null) {
				world.visible = !world.visible;
				save();
			}
		}

		while (NEXT.consumeClick()) {
			SpotWorld world = worldOrHint(minecraft);
			if (world != null) {
				world.select(world.selected + 1);
				world.visible = true;
				save();
				minecraft.player.sendOverlayMessage(nameOf(world.selected()));
			}
		}

		while (EDIT.consumeClick()) {
			SpotWorld world = worldOrHint(minecraft);
			if (world != null && minecraft.gui.screen() == null) {
				minecraft.gui.setScreen(new LayoutScreen(world.selected()));
			}
		}

		VIEWS.forEach((camera, view) -> view.tick(minecraft.level, camera));
	}

	private static @Nullable SpotWorld worldOrHint(final Minecraft minecraft) {
		SpotWorld world = world();
		if (world == null) {
			minecraft.player.sendOverlayMessage(Component.translatable("spotcam.none", PLACE.getTranslatedKeyMessage()));
		}

		return world;
	}

	/** Adds a camera at the player's eyes, looking the same way. Returns what to tell the player. */
	public static Component addHere(final Minecraft minecraft) {
		SpotWorld world = STORE.getOrCreate(worldKey);
		if (world.isFull()) {
			return Component.translatable("spotcam.full", SpotWorld.MAX_CAMERAS);
		}

		SpotCamera camera = new SpotCamera();
		bringHere(minecraft, camera);
		world.add(camera);
		broken = false;
		save();
		return Component.translatable("spotcam.placed", nameOf(camera));
	}

	/** Moves a camera to the player's eyes. Its window and picture stay as they are. */
	public static void bringHere(final Minecraft minecraft, final SpotCamera camera) {
		camera.moveTo(minecraft.player.getEyePosition(), minecraft.player.getYRot(), minecraft.player.getXRot());
	}

	public static void removeCamera(final SpotCamera camera) {
		SpotWorld world = world();
		if (world != null) {
			world.remove(camera);
			setPhoto(camera, null);
			save();
		}
	}

	/** Changes or removes the reference picture, and drops the old file once nobody uses it. */
	public static void setPhoto(final SpotCamera camera, final @Nullable SpotPhoto photo) {
		String old = camera.photo == null ? null : camera.photo.file;
		camera.photo = photo;
		if (old != null && !STORE.usesPhoto(old)) {
			PhotoStore.forget(old);
		}
	}

	public static String shareCode(final Minecraft minecraft, final SpotCamera camera) {
		return ShareCode.write(camera, minecraft.level.dimension().identifier().toString());
	}

	/** Adds a camera from a friend's code, into the dimension it was made in. Returns what to tell the player. */
	public static Component addShared(final Minecraft minecraft, final @Nullable String text) {
		ShareCode.Shared shared = ShareCode.read(text);
		if (shared == null) {
			return Component.translatable("spotcam.paste.none");
		}

		String key = SpotStore.keyFor(minecraft, shared.dimension());
		SpotWorld world = STORE.getOrCreate(key);
		if (world.isFull()) {
			return Component.translatable("spotcam.full", SpotWorld.MAX_CAMERAS);
		}

		world.add(shared.camera());
		broken = false;
		save();
		return key.equals(worldKey)
			? Component.translatable("spotcam.paste.done", nameOf(shared.camera()))
			: Component.translatable("spotcam.paste.elsewhere", shared.dimension());
	}

	/** Called by the game right after it finished drawing its own frame. */
	public static void renderSpots(final Minecraft minecraft) {
		SpotWorld world = world();
		if (broken || world == null || minecraft.level == null || !minecraft.gameRenderer.gameRenderState().shouldRenderLevel) {
			return;
		}

		SpotCamera main = world.selected();
		FramedScreen framed = minecraft.gui.screen() instanceof FramedScreen screen ? screen : null;
		List<SpotCamera> wanted = framed != null ? List.of(main) : minecraft.gui.screen() instanceof LayoutScreen ? world.cameras : world.windows();
		VIEWS.entrySet().removeIf(entry -> {
			boolean stale = !wanted.contains(entry.getKey());
			if (stale) entry.getValue().close();
			return stale;
		});
		if (wanted.isEmpty()) {
			return;
		}

		try {
			render(minecraft, main, framed);
			// The other windows take turns, one a frame, so the cost stays the same however many there are.
			List<SpotCamera> others = wanted.stream().filter(camera -> camera != main).toList();
			if (!others.isEmpty()) {
				render(minecraft, others.get(Math.floorMod(turn++, others.size())), null);
			}
		} catch (RuntimeException e) {
			// A picture-in-picture must never take the game down with it.
			LOGGER.error("Drawing a locked camera failed, turning cameras off until a new one is placed", e);
			broken = true;
			closeViews();
		}
	}

	private static void render(final Minecraft minecraft, final SpotCamera camera, final @Nullable FramedScreen framed) {
		var window = minecraft.getWindow();
		int width;
		int height;
		float fov = camera.fov;
		if (framed != null) {
			width = Math.max(1, window.getWidth());
			height = Math.max(1, window.getHeight());
			fov = framed.screenFov();
		} else {
			// Exactly the size it has on screen, so the picture is never scaled.
			SpotHud.Frame frame = SpotHud.frame(window.getGuiScaledWidth(), window.getGuiScaledHeight(), camera);
			int scale = Math.max(1, window.getGuiScale());
			width = frame.width() * scale;
			height = frame.height() * scale;
		}

		SpotView view = VIEWS.get(camera);
		if (view == null) {
			view = new SpotView(minecraft, width, height);
			view.tick(minecraft.level, camera);
			VIEWS.put(camera, view);
		}

		view.render(camera, width, height, fov, framed != null, minecraft.getDeltaTracker());
	}

	private static void closeViews() {
		VIEWS.values().forEach(SpotView::close);
		VIEWS.clear();
	}
}
