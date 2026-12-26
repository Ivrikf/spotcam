package dev.spotcam.mixin;

import dev.spotcam.render.SpotView;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the loaded section grid and translucency order centred on the player, not on the locked camera. */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
	@Inject(method = "repositionCamera", at = @At("HEAD"), cancellable = true)
	private void spotcam$keepGrid(final CameraRenderState camera, final CallbackInfo ci) {
		if (SpotView.isRendering()) {
			ci.cancel();
		}
	}

	@Inject(method = "scheduleTranslucentSectionResort", at = @At("HEAD"), cancellable = true)
	private void spotcam$keepTranslucentOrder(final Vec3 cameraPos, final CallbackInfo ci) {
		if (SpotView.isRendering()) {
			ci.cancel();
		}
	}
}
