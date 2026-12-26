package dev.spotcam.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.spotcam.render.SpotView;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Points the level renderer at the locked camera's texture while its picture is drawn. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Inject(method = "mainRenderTarget", at = @At("HEAD"), cancellable = true)
	private void spotcam$redirectTarget(final CallbackInfoReturnable<RenderTarget> cir) {
		RenderTarget target = SpotView.activeTarget();
		if (target != null) {
			cir.setReturnValue(target);
		}
	}
}
