package dev.spotcam.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Resizes the title screen and nothing else. Run with the mod disabled to tell game crashes from ours. */
final class ResizeControl {
	private ResizeControl() {
	}

	static void run(final ClientGameTestContext context) {
		context.waitTicks(20);
		context.getInput().resizeWindow(1280, 720);
		context.waitTicks(40);
		System.out.println("SPOTCAM-TEST control finished, mod loaded: " + net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("spotcam"));
	}
}
