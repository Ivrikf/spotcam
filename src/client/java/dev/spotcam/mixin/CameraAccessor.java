package dev.spotcam.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Camera.class)
public interface CameraAccessor {
	@Invoker("setPosition")
	void spotcam$setPosition(Vec3 position);

	@Invoker("setRotation")
	void spotcam$setRotation(float yRot, float xRot);

	@Accessor("fov")
	void spotcam$setFov(float fov);

	@Accessor("fogType")
	void spotcam$setFogType(FogType fogType);

	@Accessor("detached")
	void spotcam$setDetached(boolean detached);

	@Accessor("initialized")
	void spotcam$setInitialized(boolean initialized);
}
