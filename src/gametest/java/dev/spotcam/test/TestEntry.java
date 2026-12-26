package dev.spotcam.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Picks what to run from the SPOTCAM_TEST environment variable. */
public class TestEntry implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		switch (String.valueOf(System.getenv("SPOTCAM_TEST"))) {
			case "resize-control" -> ResizeControl.run(context);
			case "hebrew" -> HebrewLook.run(context);
			case "title" -> AfterWorldTest.run(context);
			case "bench" -> SpotcamBenchmark.run(context);
			default -> SpotcamGameTest.run(context);
		}
	}
}
