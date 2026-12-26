package dev.spotcam.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.joml.Matrix4f;

/** Entry point that never touches Sodium classes unless Sodium is installed. */
public final class SodiumCompat {
	private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("sodium");

	private SodiumCompat() {
	}

	public static boolean isActive() {
		return LOADED;
	}

	public static void begin(final CameraRenderState camera) {
		SodiumBridge.begin(camera);
	}

	public static void end() {
		SodiumBridge.end();
	}

	public static void setProjection(final Matrix4f projection) {
		SodiumBridge.setProjection(projection);
	}

	public static void extractBlockEntities(final Camera camera, final float partialTicks, final ClientLevel level, final LevelRenderState state) {
		SodiumBridge.extractBlockEntities(camera, partialTicks, level, state);
	}
}
