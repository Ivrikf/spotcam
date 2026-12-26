package dev.spotcam.compat;

import dev.spotcam.mixin.sodium.RenderSectionManagerAccessor;
import dev.spotcam.mixin.sodium.SodiumWorldRendererAccessor;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.DeferredTaskList;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.SortedRenderLists;
import net.caffeinemc.mods.sodium.client.render.chunk.occlusion.SectionTree;
import net.caffeinemc.mods.sodium.client.render.viewport.ViewportProvider;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.caffeinemc.mods.sodium.client.util.GameRendererStorage;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.joml.Matrix4f;

/**
 * Asks Sodium for the terrain in front of the locked camera, then puts its state back.
 *
 * <p>Sodium's asynchronous visibility search belongs to the player's camera and is never started from here. Only its
 * plain "everything in view" collection is used, so the two cameras cannot fight over it.
 */
final class SodiumBridge {
	private static SortedRenderLists savedLists;
	private static DeferredTaskList savedTasks;
	private static SectionTree savedTree;
	private static FogParameters savedFog;
	private static boolean borrowed;

	private SodiumBridge() {
	}

	static void begin(final CameraRenderState camera) {
		SodiumWorldRendererAccessor world = (SodiumWorldRendererAccessor)SodiumWorldRenderer.instance();
		RenderSectionManager manager = world.spotcam$getSectionManager();
		RenderSectionManagerAccessor access = (RenderSectionManagerAccessor)manager;
		savedLists = access.spotcam$getRenderLists();
		savedTasks = access.spotcam$getTaskLists();
		savedTree = access.spotcam$getRenderTree();
		savedFog = world.spotcam$getFog();
		borrowed = true;
		FogData fog = camera.fogData;
		FogParameters fogParameters = new FogParameters(
			fog.color.x, fog.color.y, fog.color.z, fog.color.w, fog.environmentalStart, fog.environmentalEnd, fog.renderDistanceStart, fog.renderDistanceEnd
		);
		world.spotcam$setFog(fogParameters);
		world.spotcam$getUniforms().prepareFrame();
		// Per-region draw lists are recycled by frame number, so this pass needs a number of its own.
		access.spotcam$setFrame(access.spotcam$getFrame() + 1);
		manager.getChunkRenderer().rotate();
		access.spotcam$collectVisible(((ViewportProvider)camera.cullFrustum).sodium$createViewport(), fogParameters);
	}

	static void end() {
		if (!borrowed) {
			return;
		}

		borrowed = false;
		SodiumWorldRendererAccessor world = (SodiumWorldRendererAccessor)SodiumWorldRenderer.instance();
		RenderSectionManagerAccessor access = (RenderSectionManagerAccessor)world.spotcam$getSectionManager();
		access.spotcam$setRenderLists(savedLists);
		access.spotcam$setTaskLists(savedTasks);
		access.spotcam$setRenderTree(savedTree);
		// The saved lists share storage with the ones just drawn. Make Sodium rebuild them before the next frame.
		access.spotcam$setNeedsRenderListUpdate(true);
		world.spotcam$setFog(savedFog);
		savedLists = null;
		savedTasks = null;
		savedTree = null;
		savedFog = null;
	}

	static void setProjection(final Matrix4f projection) {
		Matrix4f stored = (Matrix4f)((GameRendererStorage)Minecraft.getInstance().gameRenderer).sodium$getProjectionMatrix();
		stored.set(projection);
	}

	static void extractBlockEntities(final Camera camera, final float partialTicks, final ClientLevel level, final LevelRenderState state) {
		SodiumWorldRenderer.instance().extractBlockEntities(camera, partialTicks, level.destructionProgress(), state);
	}
}
