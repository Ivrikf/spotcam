package dev.spotcam.mixin;

import dev.spotcam.render.SpotView;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The occlusion graph describes what the player can see, so the locked camera must not feed it. */
@Mixin(SectionOcclusionGraph.class)
public class SectionOcclusionGraphMixin {
	@Inject(method = "update", at = @At("HEAD"), cancellable = true)
	private void spotcam$skipUpdate(final CallbackInfo ci) {
		if (SpotView.isRendering()) {
			ci.cancel();
		}
	}
}
