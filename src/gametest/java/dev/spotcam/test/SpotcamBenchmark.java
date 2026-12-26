package dev.spotcam.test;

import dev.spotcam.SpotWorld;
import dev.spotcam.SpotcamClient;
import java.util.Arrays;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/** Measures what the window costs: the same view, drawn back to back with the window off and on. */
final class SpotcamBenchmark {
	private static final int FRAMES = 240;

	private SpotcamBenchmark() {
	}

	static void run(final ClientGameTestContext context) {
		context.runOnClient(minecraft -> {
			minecraft.options.enableVsync().set(false);
			minecraft.options.framerateLimit().set(260);
			minecraft.options.renderDistance().set(12);
		});
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> s.setSeed("spotcam")).create()) {
			world.getServer().runCommand("gamemode creative @a");
			world.getServer().runCommand("time set noon");
			context.waitTicks(400);
			for (int i = 0; i < 3; i++) {
				context.getInput().pressKey(SpotcamClient.PLACE);
				context.waitTicks(2);
			}

			context.waitTicks(40);
			context.takeScreenshot("bench-view");
			for (int round = 0; round < 3; round++) {
				for (int windows : new int[] {0, 1, 3}) {
					double[] result = context.computeOnClient(minecraft -> measure(minecraft, windows));
					System.out.printf("SPOTCAM-BENCH windows=%d median=%.2fms p99=%.2fms fps=%.0f%n", windows, result[0], result[1], 1000.0 / result[2]);
				}
			}
		}
	}

	private static double[] measure(final Minecraft minecraft, final int windows) {
		SpotWorld world = SpotcamClient.world();
		world.visible = windows > 0;
		world.cameras.forEach(camera -> camera.pinned = windows == 3);
		for (int i = 0; i < 40; i++) {
			minecraft.renderFrame(true);
		}

		double[] times = new double[FRAMES];
		long begin = System.nanoTime();
		long last = begin;
		for (int i = 0; i < FRAMES; i++) {
			minecraft.renderFrame(true);
			long now = System.nanoTime();
			times[i] = (now - last) / 1.0e6;
			last = now;
		}

		double mean = (last - begin) / 1.0e6 / FRAMES;
		Arrays.sort(times);
		return new double[] {times[FRAMES / 2], times[FRAMES * 99 / 100], mean};
	}
}
