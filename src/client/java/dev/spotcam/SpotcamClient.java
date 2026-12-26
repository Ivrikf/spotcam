package dev.spotcam;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spotcam.gui.AimScreen;
import dev.spotcam.gui.LayoutScreen;
import dev.spotcam.gui.SpotHud;
import dev.spotcam.render.SpotView;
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
	public static final KeyMapping TOGGLE = new KeyMapping("key.spotcam.toggle", InputConstants.KEY_V, KEYS);
	public static final KeyMapping EDIT = new KeyMapping("key.spotcam.edit", InputConstants.KEY_B, KEYS);
	private static final SpotStore STORE = new SpotStore();
	private static @Nullable SpotView view;
	private static @Nullable String worldKey;
	private static boolean broken;

	public static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath("spotcam", path);
	}

	@Override
	public void onInitializeClient() {
		STORE.load();
		KeyMappingHelper.registerKeyMapping(PLACE);
		KeyMappingHelper.registerKeyMapping(TOGGLE);
		KeyMappingHelper.registerKeyMapping(EDIT);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("window"), new SpotHud());
		ClientTickEvents.END_CLIENT_TICK.register(SpotcamClient::tick);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> closeView());
	}

	public static @Nullable SpotCamera camera() {
		return STORE.get(worldKey);
	}

	public static @Nullable SpotView view() {
		return view;
	}

	/** False once drawing the camera has failed. */
	public static boolean isHealthy() {
		return !broken;
	}

	public static void save() {
		STORE.save();
	}

	private static void tick(final Minecraft minecraft) {
		worldKey = SpotStore.keyFor(minecraft);
		if (worldKey == null || minecraft.player == null) {
			closeView();
			broken = false;
			return;
		}

		while (PLACE.consumeClick()) {
			placeHere(minecraft);
		}

		while (TOGGLE.consumeClick()) {
			SpotCamera camera = cameraOrHint(minecraft);
			if (camera != null) {
				camera.enabled = !camera.enabled;
				save();
			}
		}

		while (EDIT.consumeClick()) {
			SpotCamera camera = cameraOrHint(minecraft);
			if (camera != null && minecraft.gui.screen() == null) {
				minecraft.gui.setScreen(new LayoutScreen(camera));
			}
		}

		SpotCamera camera = camera();
		if (view != null && camera != null) {
			view.tick(minecraft.level, camera);
		}
	}

	private static @Nullable SpotCamera cameraOrHint(final Minecraft minecraft) {
		SpotCamera camera = camera();
		if (camera == null) {
			minecraft.player.sendOverlayMessage(Component.translatable("spotcam.none", PLACE.getTranslatedKeyMessage()));
		}

		return camera;
	}

	public static void removeCamera() {
		if (worldKey != null) {
			STORE.remove(worldKey);
			save();
		}

		closeView();
	}

	/** Puts the camera at the player's eyes, looking the same way. Window settings survive a move. */
	public static void placeHere(final Minecraft minecraft) {
		SpotCamera camera = camera();
		if (camera == null) {
			camera = new SpotCamera();
			STORE.put(worldKey, camera);
		}

		camera.moveTo(minecraft.player.getEyePosition(), minecraft.player.getYRot(), minecraft.player.getXRot());
		camera.enabled = true;
		broken = false;
		save();
		minecraft.player.sendOverlayMessage(Component.translatable("spotcam.placed"));
	}

	/** Called by the game right after it finished drawing its own frame. */
	public static void renderSpot(final Minecraft minecraft) {
		SpotCamera camera = camera();
		if (broken || camera == null || !camera.enabled || minecraft.level == null || !minecraft.gameRenderer.gameRenderState().shouldRenderLevel) {
			return;
		}

		int width = SpotHud.pixelSize(minecraft, camera);
		int height = width;
		float fov = camera.fov;
		if (minecraft.gui.screen() instanceof AimScreen) {
			width = Math.max(1, minecraft.getWindow().getWidth());
			height = Math.max(1, minecraft.getWindow().getHeight());
			fov = AimScreen.screenFov(fov);
		}

		try {
			if (view == null) {
				view = new SpotView(minecraft, width, height);
				view.tick(minecraft.level, camera);
			}

			view.render(camera, width, height, fov, minecraft.getDeltaTracker());
		} catch (RuntimeException e) {
			// A picture-in-picture must never take the game down with it.
			LOGGER.error("Drawing the locked camera failed, turning it off until it is placed again", e);
			broken = true;
			closeView();
		}
	}

	private static void closeView() {
		if (view != null) {
			view.close();
			view = null;
		}
	}
}
