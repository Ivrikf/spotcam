package dev.spotcam.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotcamClient;
import dev.spotcam.gui.AimScreen;
import dev.spotcam.gui.LayoutScreen;
import java.io.IOException;
import java.nio.file.Files;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.InputType;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

/** Plays through the mod in a real game. Behaviour is asserted, looks are saved as screenshots. */
final class SpotcamGameTest {
	/** Eye position the heart was built for. Whole numbers, so near and far blocks line up exactly. */
	private static final int EYE_Y = -50;
	private static final String[] HEART = {".oo.oo.", "oRRoRRo", "oRPRRRo", "oRRRRRo", ".oRRRo.", "..oRo..", "...o..."};

	private SpotcamGameTest() {
	}

	static void run(final ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("time set noon");
			server.runCommand("gamemode creative @a");
			context.getInput().pressKey(SpotcamClient.EDIT);
			context.waitTicks(3);
			check(context.computeOnClient(minecraft -> minecraft.gui.screen() == null), "Edit without a camera must not open a screen");

			buildHeart(server);
			server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
			// Invisible blocks to stand on, so nobody is falling while the test looks around.
			server.runCommand("setblock 0 -53 0 minecraft:barrier");
			server.runCommand("fill 25 -47 3 27 -47 5 minecraft:barrier");
			server.runCommand("tp @a 0.5 -52 0.5 0 0");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			context.getInput().pressKey(SpotcamClient.PLACE);
			context.waitTicks(5);
			check(camera(context) != null, "Placing creates a camera");
			double eyeGap = context.computeOnClient(minecraft -> SpotcamClient.camera().pos().distanceTo(minecraft.player.getEyePosition()));
			check(eyeGap < 0.01, "The camera is placed at the player's eyes, gap=" + eyeGap);
			// Pinned to the exact spot the heart was built for, so the pictures can be compared between runs.
			context.runOnClient(minecraft -> SpotcamClient.camera().moveTo(new net.minecraft.world.phys.Vec3(0, EYE_Y, 0), 0, 0));
			context.runOnClient(minecraft -> SpotcamClient.camera().fov = 40.0F);
			server.runCommand("tp @a 26.5 -46 4.5 60 12");
			context.waitTicks(70);
			world.getConnection().waitForChunksRender();
			context.takeScreenshot("1-side-view");

			context.getInput().pressKey(minecraft -> minecraft.keyInventory);
			context.waitTicks(5);
			context.takeScreenshot("2-inventory");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(3);

			context.getInput().pressKey(SpotcamClient.EDIT);
			context.waitForScreen(LayoutScreen.class);
			context.waitTicks(3);
			context.takeScreenshot("3-edit");
			float sizeBefore = camera(context).size;
			context.getInput().scroll(3);
			context.waitTicks(2);
			check(camera(context).size > sizeBefore, "Scrolling makes the window bigger");
			context.runOnClient(minecraft -> {
				minecraft.setLastInputType(InputType.MOUSE);
				SpotcamClient.camera().showPlayer = true;
				minecraft.gui.setScreen(new LayoutScreen(SpotcamClient.camera()));
			});
			context.waitTicks(2);
			hold(context, "spotcam.aim");
			context.waitTicks(2);
			context.takeScreenshot("3b-held");
			context.runOnClient(minecraft -> {
				SpotcamClient.camera().showPlayer = false;
				minecraft.gui.setScreen(new LayoutScreen(SpotcamClient.camera()));
			});
			drag(context, 1130, 150, 200, 260);
			check(camera(context).anchorX < 0.2F, "Dragging moves the window, anchorX=" + camera(context).anchorX);
			context.takeScreenshot("4-moved");

			drag(context, 200, 260, 640, 620);
			check(camera(context).anchorY > 0.9F, "The window snaps to the bottom edge, anchorY=" + camera(context).anchorY);
			context.takeScreenshot("4b-bottom");
			context.runOnClient(minecraft -> minecraft.gui.setScreen(new AimScreen(SpotcamClient.camera())));
			context.waitTicks(5);
			context.takeScreenshot("5-aim");
			// The same view through the player's own eyes, to compare the two pictures.
			context.runOnClient(minecraft -> {
				minecraft.gui.setScreen(null);
				SpotcamClient.camera().enabled = false;
				minecraft.options.fov().set(Math.round(AimScreen.screenFov(40.0F)));
			});
			server.runCommand("execute as @a run attribute @s minecraft:gravity base set 0");
			server.runCommand("setblock 0 -53 0 minecraft:air");
			server.runCommand("tp @a 0.0 " + (EYE_Y - 1.62) + " 0.0 0 0");
			context.waitTicks(20);
			context.takeScreenshot("5b-own-eyes");
			server.runCommand("tp @a 26.5 -46 4.5 60 12");
			server.runCommand("execute as @a run attribute @s minecraft:gravity base reset");
			context.waitTicks(20);
			context.runOnClient(minecraft -> {
				minecraft.options.fov().set(70);
				SpotcamClient.camera().enabled = true;
				minecraft.gui.setScreen(new AimScreen(SpotcamClient.camera()));
			});
			context.waitTicks(3);
			SpotCamera before = copy(context);
			context.getInput().scroll(-3);
			drag(context, 640, 300, 740, 340);
			context.getInput().holdKeyFor(options -> options.keyUp, 10);
			context.waitTicks(2);
			SpotCamera moved = copy(context);
			check(moved.fov > before.fov, "Scrolling out widens the lens");
			check(moved.yaw != before.yaw && moved.pitch != before.pitch, "Dragging turns the camera");
			check(moved.z > before.z + 1, "Forward flies the camera forward, z=" + moved.z);
			context.takeScreenshot("6-aim-changed");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitForScreen(LayoutScreen.class);
			SpotCamera cancelled = copy(context);
			check(cancelled.yaw == before.yaw && cancelled.fov == before.fov && cancelled.z == before.z, "Escape puts the camera back");

			context.runOnClient(minecraft -> minecraft.gui.setScreen(new AimScreen(SpotcamClient.camera())));
			context.waitTicks(2);
			context.getInput().scroll(2);
			context.waitTicks(1);
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitForScreen(LayoutScreen.class);
			float savedFov = camera(context).fov;
			check(savedFov < before.fov, "Enter keeps the new lens");
			check(settings().contains(Float.toString(savedFov)), "Saving writes the settings file");

			click(context, "spotcam.done");
			context.waitTicks(3);
			context.getInput().pressKey(SpotcamClient.TOGGLE);
			context.waitTicks(3);
			check(!camera(context).enabled, "Toggle hides the window");
			context.takeScreenshot("7-hidden");
			context.getInput().pressKey(SpotcamClient.TOGGLE);
			context.waitTicks(3);

			server.runCommand("execute in minecraft:the_nether run tp @a 0 90 0");
			context.waitFor(minecraft -> minecraft.level != null && minecraft.level.dimension().identifier().getPath().equals("the_nether"), 400);
			context.waitTicks(20);
			check(camera(context) == null, "Each dimension has its own camera");
			context.getInput().pressKey(SpotcamClient.PLACE);
			context.waitTicks(20);
			context.takeScreenshot("8-nether");
			server.runCommand("execute in minecraft:overworld run tp @a 26.5 -46 4.5 60 12");
			context.waitFor(minecraft -> minecraft.level != null && minecraft.level.dimension().identifier().getPath().equals("overworld"), 400);
			context.waitTicks(40);
			check(camera(context).fov == savedFov, "Coming back finds the first camera again");
			context.takeScreenshot("9-back");

			context.runOnClient(minecraft -> minecraft.options.improvedTransparency().set(true));
			server.runCommand("fill -6 -58 20 6 -57 20 minecraft:light_blue_stained_glass");
			server.runCommand("summon minecraft:pig 1.2 -51.5 7 {NoAI:1b,NoGravity:1b,Rotation:[180f,0f]}");
			server.runCommand("setblock -2 -52 7 minecraft:chest");
			context.waitTicks(20);
			context.takeScreenshot("9b-improved-transparency");
			context.runOnClient(minecraft -> minecraft.options.improvedTransparency().set(false));
			if (System.getenv("SPOTCAM_RESIZE") != null) {
				for (int[] size : new int[][] {{900, 700}, {640, 480}, {1280, 720}}) {
					context.getInput().resizeWindow(size[0], size[1]);
					context.waitTicks(5);
					check(SpotcamClient.isHealthy(), "Still drawing at " + size[0] + "x" + size[1]);
					context.takeScreenshot("resize-" + size[0]);
					context.runOnClient(minecraft -> minecraft.gui.setScreen(new AimScreen(SpotcamClient.camera())));
					context.waitTicks(3);
					context.takeScreenshot("resize-aim-" + size[0]);
					context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
					context.waitTicks(3);
				}
			}

			context.getInput().pressKey(SpotcamClient.EDIT);
			context.waitForScreen(LayoutScreen.class);
			click(context, "spotcam.remove");
			context.waitTicks(5);
			check(camera(context) == null, "Remove deletes the camera");
			context.takeScreenshot("10-removed");
			check(SpotcamClient.isHealthy(), "The camera drew without errors");
			System.out.println("SPOTCAM-TEST all checks passed");
		}
	}

	/** A heart that only lines up from one spot: some pieces are single blocks nearby, others are doubled and twice as far. */
	private static void buildHeart(final TestServerContext server) {
		for (int row = 0; row < HEART.length; row++) {
			for (int column = 0; column < HEART[row].length(); column++) {
				char piece = HEART[row].charAt(column);
				if (piece == '.') {
					continue;
				}

				String block = piece == 'o' ? "black_concrete" : piece == 'P' ? "pink_concrete" : "red_concrete";
				int x = 3 - column;
				int y = 3 - row;
				int scale = 1 + (row * 5 + column * 3) % 3;
				int z = 12 * scale;
				server.runCommand(
					"fill %d %d %d %d %d %d minecraft:%s"
						.formatted(x * scale, EYE_Y + y * scale, z, x * scale + scale - 1, EYE_Y + y * scale + scale - 1, z, block)
				);
			}
		}
	}

	/** Points at a button and keeps the mouse down on it. */
	private static void hold(final ClientGameTestContext context, final String label) {
		double[] at = context.computeOnClient(minecraft -> {
			double scale = minecraft.getWindow().getGuiScale();
			for (var child : minecraft.gui.screen().children()) {
				if (child instanceof AbstractButton button && button.getMessage().equals(Component.translatable(label))) {
					return new double[] {(button.getX() + button.getWidth() / 2.0) * scale, (button.getY() + 10) * scale};
				}
			}

			throw new AssertionError("No button " + label);
		});
		context.getInput().setCursorPos(at[0], at[1] - 1);
		context.waitTicks(1);
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(1);
		context.runOnClient(minecraft -> {
			double scale = minecraft.getWindow().getGuiScale();
			minecraft.setLastInputType(InputType.MOUSE);
			minecraft.gui.screen().mouseClicked(new MouseButtonEvent(at[0] / scale, at[1] / scale, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
		});
	}

	private static void click(final ClientGameTestContext context, final String label) {
		context.runOnClient(minecraft -> {
			for (var child : minecraft.gui.screen().children()) {
				if (child instanceof AbstractButton button && button.getMessage().equals(Component.translatable(label))) {
					var event = new MouseButtonEvent(
						button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)
					);
					minecraft.setLastInputType(InputType.MOUSE);
					var screen = minecraft.gui.screen();
					check(screen.mouseClicked(event, false), "Button takes the click: " + label);
					check(minecraft.gui.screen() == screen, "Nothing happens before the button is let go: " + label);
					screen.mouseReleased(event);
					return;
				}
			}

			throw new AssertionError("No button " + label);
		});
	}

	/** Drags in window pixels. Sent straight to the screen, because the game ignores drags while its window has no focus. */
	private static void drag(final ClientGameTestContext context, final double x0, final double y0, final double x1, final double y1) {
		context.runOnClient(minecraft -> {
			double scale = minecraft.getWindow().getGuiScale();
			MouseButtonInfo left = new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0);
			var screen = minecraft.gui.screen();
			check(screen.mouseClicked(new MouseButtonEvent(x0 / scale, y0 / scale, left), false), "The drag starts on something");
			for (int i = 1; i <= 4; i++) {
				double x = x0 + (x1 - x0) * i / 4;
				double y = y0 + (y1 - y0) * i / 4;
				screen.mouseDragged(new MouseButtonEvent(x / scale, y / scale, left), (x1 - x0) / 4 / scale, (y1 - y0) / 4 / scale);
			}

			screen.mouseReleased(new MouseButtonEvent(x1 / scale, y1 / scale, left));
		});
		context.waitTicks(2);
	}

	private static SpotCamera camera(final ClientGameTestContext context) {
		return context.computeOnClient(minecraft -> SpotcamClient.camera());
	}

	private static SpotCamera copy(final ClientGameTestContext context) {
		return context.computeOnClient(minecraft -> {
			SpotCamera from = SpotcamClient.camera();
			SpotCamera to = new SpotCamera();
			to.moveTo(from.pos(), from.yaw, from.pitch);
			to.fov = from.fov;
			return to;
		});
	}

	private static String settings() {
		try {
			return Files.readString(FabricLoader.getInstance().getConfigDir().resolve("spotcam.json"));
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static void check(final boolean ok, final String what) {
		if (!ok) {
			throw new AssertionError(what);
		}

		System.out.println("SPOTCAM-TEST ok: " + what);
	}
}
