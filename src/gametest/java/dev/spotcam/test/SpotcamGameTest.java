package dev.spotcam.test;

import dev.spotcam.SpotcamClient;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class SpotcamGameTest implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode creative @a");
			// A statue with a different colour on each side: the window must show the side the camera faces.
			server.runCommand("fill -3 -60 8 3 -54 10 minecraft:white_concrete");
			server.runCommand("fill -3 -60 8 3 -54 8 minecraft:red_concrete");
			server.runCommand("fill 3 -60 8 3 -54 10 minecraft:blue_concrete");
			server.runCommand("setblock 0 -53 9 minecraft:chest");
			server.runCommand("tp @a 0.5 -58 0.5 0 0");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			context.takeScreenshot("0-before");
			context.getInput().pressKey(SpotcamClient.PLACE);
			context.waitTicks(10);
			context.takeScreenshot("1-placed");
			server.runCommand("tp @a 14.5 -57 9.5 90 5");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			context.takeScreenshot("2-from-the-side");
			server.runCommand("fill -1 -58 7 1 -56 7 minecraft:lime_concrete");
			context.waitTicks(15);
			context.takeScreenshot("3-block-change");
			server.runCommand("tp @a 14.5 -57 9.5 -90 5");
			context.waitTicks(15);
			context.takeScreenshot("4-looking-away");
		}
	}
}
