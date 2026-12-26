package dev.spotcam.mixin.sodium;

import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.UniformBufferManager;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = SodiumWorldRenderer.class, remap = false)
public interface SodiumWorldRendererAccessor {
	@Accessor("renderSectionManager")
	RenderSectionManager spotcam$getSectionManager();

	@Accessor("uniformBufferManager")
	UniformBufferManager spotcam$getUniforms();

	@Accessor("lastFogParameters")
	FogParameters spotcam$getFog();

	@Accessor("lastFogParameters")
	void spotcam$setFog(FogParameters fog);
}
