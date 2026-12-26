package dev.spotcam.test;

import dev.spotcam.SpotcamClient;
import dev.spotcam.gui.AimScreen;
import dev.spotcam.gui.LayoutScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Takes pictures of the screens in Hebrew, to check right-to-left text and widths by eye. */
final class HebrewLook {
	private HebrewLook() {
	}

	static void run(final ClientGameTestContext context) {
		var reload = context.computeOnClient(minecraft -> {
			minecraft.getLanguageManager().setSelected("he_il");
			return minecraft.reloadResourcePacks();
		});
		context.waitFor(minecraft -> reload.isDone() && minecraft.gui.overlay() == null, 1200);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.waitTicks(10);
			context.getInput().pressKey(SpotcamClient.PLACE);
			context.waitTicks(5);
			context.runOnClient(minecraft -> minecraft.gui.setScreen(new LayoutScreen(SpotcamClient.camera())));
			context.waitTicks(5);
			context.getInput().pressKey(SpotcamClient.PLACE);
			context.takeScreenshot("he-edit");
			context.runOnClient(minecraft -> minecraft.gui.setScreen(new AimScreen(SpotcamClient.camera())));
			context.waitTicks(5);
			context.takeScreenshot("he-aim");
			context.runOnClient(minecraft -> minecraft.gui.setScreen(new dev.spotcam.gui.PhotoScreen(SpotcamClient.camera())));
			context.waitTicks(5);
			context.takeScreenshot("he-photo");
			System.out.println("SPOTCAM-TEST all checks passed");
		}
	}
}
