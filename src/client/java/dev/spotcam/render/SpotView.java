package dev.spotcam.render;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.spotcam.SpotCamera;
import dev.spotcam.compat.SodiumCompat;
import dev.spotcam.mixin.CameraAccessor;
import dev.spotcam.mixin.LevelExtractorAccessor;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SectionUpdateRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * Draws the world a second time, from a locked camera, into its own texture.
 *
 * <p>Runs right after the game finished its own frame. The game's shared render state is borrowed for the duration
 * of the pass and handed back, and everything that is tied to the player's position (the loaded section grid, the
 * occlusion graph, translucency sorting) is left untouched through {@link #isRendering()} checks in the mixins.
 */
public final class SpotView implements AutoCloseable {
	private static final float NEAR = 0.05F;
	private static final int MAX_SECTION_UPDATES_PER_FRAME = 8;
	private static @Nullable SpotView active;

	private final Minecraft minecraft;
	private final Camera camera = new Camera();
	private final CameraRenderState cameraState = new CameraRenderState();
	private final Projection projection = new Projection();
	private final ProjectionMatrixBuffer projectionBuffer = new ProjectionMatrixBuffer("spotcam");
	private final GlobalSettingsUniform globals = new GlobalSettingsUniform();
	private final FogRenderer fogRenderer = createFogRenderer();
	private final CrossFrameResourcePool resourcePool = new CrossFrameResourcePool(3);
	private final List<SectionRenderDispatcher.RenderSection> savedVisible = new ArrayList<>();
	private final List<SectionRenderDispatcher.RenderSection> savedNearby = new ArrayList<>();
	private final RenderTarget target;
	private boolean hasImage;
	private boolean fullScreen;

	private static FogRenderer createFogRenderer() {
		// The constructor points the game's fog at the new renderer, which is not ours to keep.
		GpuBufferSlice gameFog = RenderSystem.getShaderFog();
		FogRenderer renderer = new FogRenderer();
		RenderSystem.setShaderFog(gameFog);
		return renderer;
	}

	public SpotView(final Minecraft minecraft, final int width, final int height) {
		this.minecraft = minecraft;
		this.target = new TextureTarget("spotcam", width, height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
	}

	/** True only while the locked camera's picture is being drawn. */
	public static boolean isRendering() {
		return active != null;
	}

	public static @Nullable RenderTarget activeTarget() {
		return active == null ? null : active.target;
	}

	public @Nullable GpuTextureView image() {
		return this.hasImage ? this.target.getColorTextureView() : null;
	}

	/** True when the picture was made for the whole screen, false when it was made for the window. */
	public boolean isFullScreen() {
		return this.fullScreen;
	}

	public void tick(final ClientLevel level, final SpotCamera spot) {
		this.camera.attributeProbe().tick(level, spot.pos());
	}

	public void render(final SpotCamera spot, final int width, final int height, final float fov, final boolean fullScreen, final DeltaTracker deltaTracker) {
		ClientLevel level = this.minecraft.level;
		LevelRenderer levelRenderer = this.minecraft.levelRenderer;
		if (level == null || this.minecraft.player == null || active != null) {
			return;
		}

		// The sky renderer and the section grid only exist once the game has drawn its first frame of the level.
		if (levelRenderer.skyRenderer() == null || levelRenderer.viewArea() == null) {
			return;
		}

		if (this.target.width != width || this.target.height != height) {
			this.resourcePool.clear();
			this.target.resize(width, height);
		}

		LevelRenderState state = this.minecraft.gameRenderer.gameRenderState().levelRenderState;
		CameraRenderState mainCameraState = state.cameraRenderState;
		boolean sodium = SodiumCompat.isActive();
		active = this;
		// Everything set for this pass belongs to this view and dies with it, so the game gets its own values back.
		// Without that, things drawn after leaving the world (a player on the title screen) read freed memory.
		GpuBufferSlice gameFog = RenderSystem.getShaderFog();
		GpuBufferSlice gameLights = RenderSystem.getShaderLights();
		GpuBuffer gameSettings = RenderSystem.getGlobalSettingsUniform();
		RenderSystem.backupProjectionMatrix();

		try {
			this.setupCamera(level, spot, width, height, fov, deltaTracker);
			state.reset();
			state.cameraRenderState = this.cameraState;
			if (sodium) {
				SodiumCompat.begin(this.cameraState);
			} else {
				this.swapVisibleSections(level, state, levelRenderer);
			}

			this.extract(level, state, levelRenderer, spot, deltaTracker, sodium);
			this.draw(state, levelRenderer, width, height);
			this.hasImage = true;
			this.fullScreen = fullScreen;
		} finally {
			if (sodium) {
				SodiumCompat.end();
			} else {
				restore(levelRenderer.visibleSections(), this.savedVisible);
				restore(levelRenderer.nearbyVisibleSections(), this.savedNearby);
			}

			state.reset();
			state.cameraRenderState = mainCameraState;
			Camera mainCamera = this.minecraft.gameRenderer.mainCamera();
			levelRenderer.entityRenderDispatcher().prepare(mainCamera, this.minecraft.crosshairPickEntity);
			levelRenderer.blockEntityRenderDispatcher().prepare(mainCamera.position());
			RenderSystem.restoreProjectionMatrix();
			RenderSystem.setShaderFog(gameFog);
			RenderSystem.setShaderLights(gameLights);
			RenderSystem.setGlobalSettingsUniform(gameSettings);
			this.fogRenderer.endFrame();
			this.resourcePool.endFrame();
			active = null;
		}
	}

	private void setupCamera(
		final ClientLevel level, final SpotCamera spot, final int width, final int height, final float fov, final DeltaTracker deltaTracker
	) {
		CameraAccessor access = (CameraAccessor)this.camera;
		float depthFar = Math.max(this.minecraft.options.getEffectiveRenderDistance() * 64.0F, 512.0F);
		this.camera.setLevel(level);
		this.camera.setEntity(this.minecraft.player);
		access.spotcam$setPosition(spot.pos());
		access.spotcam$setRotation(spot.yaw, spot.pitch);
		access.spotcam$setFov(fov);
		access.spotcam$setFogType(FogType.NONE);
		access.spotcam$setDetached(true);
		access.spotcam$setInitialized(true);
		this.projection.setupPerspective(NEAR, depthFar, fov, width, height);

		CameraRenderState out = this.cameraState;
		out.pos = this.camera.position();
		out.blockPos = this.camera.blockPosition().immutable();
		out.xRot = this.camera.xRot();
		out.yRot = this.camera.yRot();
		out.initialized = true;
		out.isPanoramicMode = false;
		out.isFrustumCaptured = false;
		out.isFirstPerson = false;
		out.smartCull = false;
		out.orientation.set(this.camera.rotation());
		out.cameraEntityPartialTicks = this.camera.getCameraEntityPartialTicks(deltaTracker);
		out.depthFar = depthFar;
		out.hudFov = fov;
		out.fogType = FogType.NONE;
		this.projection.getMatrix(out.projectionMatrix);
		this.camera.getViewRotationMatrix(out.viewRotationMatrix);
		Frustum frustum = new Frustum(
			out.viewRotationMatrix, new Matrix4f().perspective(fov * (float)(Math.PI / 180.0), (float)width / height, NEAR, depthFar, false)
		);
		frustum.prepare(out.pos.x, out.pos.y, out.pos.z);
		out.cullFrustum.set(frustum);
		out.fogData = this.fogRenderer
			.setupFog(this.camera, this.minecraft.options.getEffectiveRenderDistance(), deltaTracker, 0.0F, level, false);
	}

	/** Vanilla terrain: draw every section inside this camera's view, nearest first. */
	private void swapVisibleSections(final ClientLevel level, final LevelRenderState state, final LevelRenderer levelRenderer) {
		ObjectArrayList<SectionRenderDispatcher.RenderSection> visible = levelRenderer.visibleSections();
		save(visible, this.savedVisible);
		save(levelRenderer.nearbyVisibleSections(), this.savedNearby);
		Frustum frustum = this.cameraState.cullFrustum;
		SectionUpdateTracker tracker = ((LevelExtractorAccessor)this.minecraft.levelExtractor).spotcam$getSectionUpdateTracker();
		RenderRegionCache regionCache = new RenderRegionCache();
		int[] updates = {0};
		levelRenderer.viewArea().getSections().forEach(section -> {
			if (!frustum.isVisible(section.getBoundingBox())) {
				return;
			}

			long node = section.getSectionNode();
			SectionUpdateTracker.SectionDirtyState dirty = tracker == null ? null : tracker.getDirtyState(node);
			if (dirty != null
				&& dirty.isDirty()
				&& updates[0] < MAX_SECTION_UPDATES_PER_FRAME
				&& tracker.hasAllNeighbors(level, node)) {
				state.sectionUpdateRenderStates.add(new SectionUpdateRenderState(node, dirty.isDirtyFromPlayer(), regionCache.createRegion(level, node)));
				dirty.setNotDirty();
				updates[0]++;
			}

			if (section.getSectionMesh() != CompiledSectionMesh.UNCOMPILED) {
				visible.add(section);
			}
		});
		Vec3 pos = this.cameraState.pos;
		visible.sort(Comparator.comparingDouble(section -> section.getBoundingBox().distanceToSqr(pos)));
	}

	private void extract(
		final ClientLevel level,
		final LevelRenderState state,
		final LevelRenderer levelRenderer,
		final SpotCamera spot,
		final DeltaTracker deltaTracker,
		final boolean sodium
	) {
		float partialTicks = deltaTracker.getGameTimeDeltaPartialTick(false);
		Vec3 pos = this.cameraState.pos;
		Frustum frustum = this.cameraState.cullFrustum;
		state.gameTime = level.getGameTime();
		state.worldPartialTicks = partialTicks;
		state.playerCompiledSectionCallback = null;
		state.shouldResetChunkLayerSampler = false;
		state.shouldResetSkyRenderer = false;
		state.shouldShowEntityOutlines = false;
		state.render3dCrosshair = false;
		state.cloudColor = 0;
		levelRenderer.entityRenderDispatcher().prepare(this.camera, this.minecraft.crosshairPickEntity);
		levelRenderer.blockEntityRenderDispatcher().prepare(pos);

		for (Entity entity : level.entitiesForRendering()) {
			if (entity == this.minecraft.player && !spot.showPlayer) {
				continue;
			}

			float entityTicks = deltaTracker.getGameTimeDeltaPartialTick(!level.tickRateManager().isEntityFrozen(entity));
			if (levelRenderer.entityRenderDispatcher().shouldRender(entity, frustum, pos.x, pos.y, pos.z, entityTicks)) {
				state.entityRenderStates.add(levelRenderer.entityRenderDispatcher().extractEntity(entity, entityTicks));
			}
		}

		if (sodium) {
			SodiumCompat.extractBlockEntities(this.camera, partialTicks, level, state);
		} else {
			for (SectionRenderDispatcher.RenderSection section : levelRenderer.visibleSections()) {
				for (BlockEntity blockEntity : section.getSectionMesh().getRenderableBlockEntities()) {
					addBlockEntity(levelRenderer, blockEntity, partialTicks, false, state);
				}
			}

			for (BlockEntity blockEntity : level.getGloballyRenderedBlockEntities()) {
				if (!blockEntity.isRemoved()) {
					addBlockEntity(levelRenderer, blockEntity, partialTicks, true, state);
				}
			}
		}

		levelRenderer.skyRenderer().extractRenderState(level, partialTicks, this.camera, state.skyRenderState);
		this.minecraft.particleEngine.extract(state.particlesRenderState, new Frustum(frustum).offset(-3.0F), this.camera, partialTicks);
	}

	private static void addBlockEntity(
		final LevelRenderer levelRenderer, final BlockEntity blockEntity, final float partialTicks, final boolean global, final LevelRenderState state
	) {
		var extracted = levelRenderer.blockEntityRenderDispatcher().tryExtractRenderState(blockEntity, partialTicks, null, global);
		if (extracted != null) {
			state.blockEntityRenderStates.add(extracted);
		}
	}

	private void draw(final LevelRenderState state, final LevelRenderer levelRenderer, final int width, final int height) {
		var options = this.minecraft.gameRenderer.gameRenderState().optionsRenderState;
		this.globals.update(width, height, options.glintStrength, state.gameTime, state.worldPartialTicks, 0, this.cameraState.pos, false);
		RenderSystem.setProjectionMatrix(this.projectionBuffer.getBuffer(this.cameraState.projectionMatrix), ProjectionType.PERSPECTIVE);
		if (SodiumCompat.isActive()) {
			SodiumCompat.setProjection(this.cameraState.projectionMatrix);
		}

		this.fogRenderer.updateBuffer(this.cameraState.fogData);
		levelRenderer.render(this.resourcePool, false, this.cameraState, this.fogRenderer.getBuffer(FogRenderer.FogMode.WORLD), false);
	}

	private static <T> void save(final ObjectArrayList<T> live, final List<T> saved) {
		saved.clear();
		saved.addAll(live);
		live.clear();
	}

	private static <T> void restore(final ObjectArrayList<T> live, final List<T> saved) {
		live.clear();
		live.addAll(saved);
		saved.clear();
	}

	@Override
	public void close() {
		this.target.destroyBuffers();
		this.projectionBuffer.close();
		this.globals.close();
		this.fogRenderer.close();
		this.resourcePool.close();
	}
}
