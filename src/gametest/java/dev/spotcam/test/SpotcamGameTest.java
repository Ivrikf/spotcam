package dev.spotcam.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spotcam.Shape;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotWorld;
import dev.spotcam.SpotcamClient;
import dev.spotcam.gui.AimScreen;
import dev.spotcam.gui.LayoutScreen;
import dev.spotcam.gui.PhotoScreen;
import dev.spotcam.photo.PhotoStore;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.phys.Vec3;

/** Plays through the mod in a real game. Behaviour is asserted, looks are saved as screenshots. */
final class SpotcamGameTest {
	/** Eye position the heart was built for. Whole numbers, so near and far blocks line up exactly. */
	private static final int EYE_Y = -50;
	private static final String[] HEART = {".oo.oo.", "oRRoRRo", "oRPRRRo", "oRRRRRo", ".oRRRo.", "..oRo..", "...o..."};

	private SpotcamGameTest() {
	}

	static void run(final ClientGameTestContext context) {
		DataTest.run();
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule show_advancement_messages false");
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
			double eyeGap = context.computeOnClient(minecraft -> SpotcamClient.camera().pos().distanceTo(minecraft.player.getEyePosition()));
			check(eyeGap < 0.01, "The camera is placed at the player's eyes, gap=" + eyeGap);
			// Pinned to the exact spot the heart was built for, so the pictures can be compared between runs.
			context.runOnClient(minecraft -> {
				SpotcamClient.camera().moveTo(new Vec3(0, EYE_Y, 0), 0, 0);
				SpotcamClient.camera().fov = 40.0F;
			});
			server.runCommand("tp @a 26.5 -46 4.5 60 12");
			context.waitTicks(40);
			world.getConnection().waitForChunksRender();
			context.takeScreenshot("1-side-view");

			// Several cameras.
			context.getInput().pressKey(SpotcamClient.PLACE);
			context.waitTicks(3);
			server.runCommand("tp @a 26.5 -46 4.5 110 25");
			context.waitTicks(5);
			context.getInput().pressKey(SpotcamClient.PLACE);
			server.runCommand("tp @a 26.5 -46 4.5 60 12");
			context.waitTicks(5);
			check(world(context).cameras.size() == 3 && world(context).selected == 2, "Every press adds a camera and chooses it");
			context.getInput().pressKey(SpotcamClient.NEXT);
			context.waitTicks(3);
			check(world(context).selected == 0, "Next goes around to the first camera");
			check(world(context).windows().size() == 1, "Only the chosen camera has a window");
			SpotCamera heart = camera(context);

			context.getInput().pressKey(SpotcamClient.EDIT);
			context.waitForScreen(LayoutScreen.class);
			context.waitTicks(8);
			context.takeScreenshot("2-edit");
			click(context, "spotcam.pin");
			click(context, 1);
			check(camera(context) != heart, "A card chooses its camera");
			check(camera(context).anchorX != heart.anchorX || camera(context).anchorY != heart.anchorY, "A window never hides a pinned one");
			click(context, "spotcam.pin");
			click(context, 2);
			context.waitTicks(3);
			click(context, "spotcam.pin");
			check(!camera(context).pinned, "No more than three windows");
			click(context, "spotcam.done");
			context.waitTicks(6);
			check(world(context).windows().size() == 3, "Pinned windows stay next to the chosen one");
			check(context.computeOnClient(minecraft -> world().windows().stream().allMatch(c -> SpotcamClient.view(c) != null && SpotcamClient.view(c).image() != null)), "All three windows have a picture");
			context.takeScreenshot("3-three-windows");
			context.getInput().pressKey(SpotcamClient.TOGGLE);
			context.waitTicks(3);
			check(world(context).windows().isEmpty(), "Toggle hides every window");
			context.getInput().pressKey(SpotcamClient.TOGGLE);
			context.waitTicks(2);

			// Name, limit and removing.
			context.runOnClient(minecraft -> {
				world().cameras.forEach(c -> c.pinned = false);
				world().select(0);
				minecraft.gui.setScreen(new LayoutScreen(heart));
				for (var child : minecraft.gui.screen().children()) {
					if (child instanceof EditBox box) box.setValue("Heart\u00a7c front");
				}
			});
			check(heart.name.equals("Heartc front"), "Names are cleaned: " + heart.name);
			for (int i = 0; i < 5; i++) {
				context.runOnClient(minecraft -> SpotcamClient.addHere(minecraft));
			}

			check(world(context).cameras.size() == SpotWorld.MAX_CAMERAS, "There is a limit to the number of cameras");
			context.runOnClient(minecraft -> minecraft.gui.setScreen(new LayoutScreen(SpotcamClient.camera())));
			context.waitTicks(12);
			context.takeScreenshot("4-six-cameras");
			click(context, "spotcam.remove");
			check(world(context).cameras.size() == 6, "One press does not remove a camera");
			click(context, "spotcam.remove.sure");
			check(world(context).cameras.size() == 5, "The second press does");
			context.runOnClient(minecraft -> {
				while (world().cameras.size() > 1) SpotcamClient.removeCamera(world().cameras.getLast());
				world().select(0);
				minecraft.gui.setScreen(new LayoutScreen(heart));
			});

			// Moving, resizing and shapes.
			context.waitTicks(3);
			float sizeBefore = heart.size;
			context.getInput().scroll(3);
			context.waitTicks(2);
			check(heart.size > sizeBefore, "Scrolling makes the window bigger");
			drag(context, 1130, 150, 200, 260);
			check(heart.anchorX < 0.2F, "Dragging moves the window, anchorX=" + heart.anchorX);
			drag(context, 200, 260, 640, 640);
			check(heart.anchorY > 0.9F, "The window snaps to the bottom edge, anchorY=" + heart.anchorY);
			context.takeScreenshot("5-bottom");
			drag(context, 640, 560, 1130, 60);
			for (Shape shape : Shape.values()) {
				context.runOnClient(minecraft -> {
					heart.shape = shape;
					heart.size = 0.6F;
					heart.anchorX = 1;
					heart.anchorY = 0;
					minecraft.gui.setScreen(null);
				});
				context.waitTicks(4);
				context.takeScreenshot("shape-" + shape.name().toLowerCase());
				context.runOnClient(minecraft -> minecraft.gui.setScreen(new AimScreen(heart)));
				context.waitTicks(4);
				context.takeScreenshot("shape-aim-" + shape.name().toLowerCase());
				context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
			}

			context.runOnClient(minecraft -> minecraft.gui.setScreen(new LayoutScreen(heart)));
			context.runOnClient(minecraft -> heart.shape = Shape.HEART);
			click(context, "spotcam.shape");
			check(heart.shape == Shape.SQUARE, "The shape button goes around");
			context.runOnClient(minecraft -> heart.size = 0.45F);

			// The reference photo.
			Path photo = copyReference("reference.webp");
			Path lossless = copyReference("lossless.webp");
			context.runOnClient(minecraft -> minecraft.gui.screen().onFilesDrop(List.of(photo)));
			context.waitForScreen(PhotoScreen.class);
			context.waitTicks(4);
			check(heart.photo != null, "A dropped WebP becomes the photo");
			check(context.computeOnClient(minecraft -> PhotoStore.texture(heart.photo) != null), "The photo loads");
			context.takeScreenshot("6-photo");
			context.getInput().scroll(-4);
			drag(context, 640, 360, 660, 330);
			check(heart.photo.zoom < 1 && heart.photo.x > 0 && heart.photo.y < 0, "The photo moves and shrinks");
			click(context, "spotcam.photo.turn");
			check(heart.photo.turns == 1, "The photo turns");
			context.waitTicks(3);
			context.takeScreenshot("7-photo-turned");
			context.runOnClient(minecraft -> {
				heart.photo.turns = 0;
				heart.photo.x = 0.02F;
				heart.photo.y = -0.03F;
				heart.photo.zoom = 1.0F;
				heart.photo.opacity = 0.45F;
			});
			context.runOnClient(minecraft -> {
				for (Path other : List.of(lossless, copyReference("reference.jpg"), photo)) {
					minecraft.gui.screen().onFilesDrop(List.of(other));
					check(PhotoStore.texture(heart.photo) != null, "This picture opens too: " + other.getFileName().toString().replaceAll("\\d+", ""));
				}

				heart.photo.x = 0.02F;
				heart.photo.y = -0.03F;
				heart.photo.opacity = 0.45F;
			});
			Path stored = FabricLoader.getInstance().getConfigDir().resolve("spotcam-photos").resolve(heart.photo.file);
			check(Files.exists(stored), "A copy is kept in the mod's folder");
			context.runOnClient(minecraft -> minecraft.gui.screen().onFilesDrop(List.of(FabricLoader.getInstance().getConfigDir().resolve("spotcam.json"))));
			context.waitTicks(2);
			check(Files.exists(stored) && context.computeOnClient(minecraft -> heart.photo != null), "A file that is no picture changes nothing");
			context.takeScreenshot("8-photo-refused");
			context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
			context.waitTicks(4);
			context.takeScreenshot("9-photo-in-window");
			check(settings().contains(heart.photo.file), "The photo is remembered");
			context.runOnClient(minecraft -> SpotcamClient.setPhoto(heart, null));
			check(!Files.exists(stored), "Removing the photo deletes the copy");
			check(Files.exists(photo), "The player's own file is never touched");

			// Aiming.
			context.runOnClient(minecraft -> minecraft.gui.setScreen(new AimScreen(heart)));
			context.waitTicks(4);
			context.takeScreenshot("10-aim");
			type(context, 0, "192.11");
			type(context, 1, "64,5");
			check(heart.x == 192.11 && heart.y == 64.5, "Typed numbers are used exactly, " + heart.placeText());
			type(context, 1, "abc");
			type(context, 0, "99999999999");
			check(heart.x == 192.11 && heart.y == 64.5, "Nonsense changes nothing");
			context.takeScreenshot("10b-typing");
			context.getInput().pressKey(InputConstants.KEY_W);
			check(context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof AimScreen) && heart.x == 192.11, "Letters go to the box, not to the camera");
			type(context, 0, "/execute in minecraft:overworld run tp @s 1.25 -48.00 -3.50 12.0 5.0");
			check(heart.x == 1.25 && heart.y == -48 && heart.z == -3.5 && heart.yaw == 12 && heart.pitch == 5, "The place copied with F3 + C works");
			type(context, 0, "0 " + EYE_Y + " 0");
			type(context, 3, "0");
			type(context, 4, "0");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(2);
			check(context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof AimScreen), "Escape leaves the box first");
			check(heart.x == 0 && heart.y == EYE_Y && heart.z == 0 && heart.yaw == 0, "Three numbers at once set the place");
			SpotCamera before = copy(context);
			context.getInput().scroll(-3);
			drag(context, 640, 300, 740, 340);
			context.getInput().holdKeyFor(options -> options.keyUp, 10);
			context.waitTicks(2);
			SpotCamera moved = copy(context);
			check(moved.fov > before.fov, "Scrolling out widens the lens");
			check(moved.yaw != before.yaw && moved.pitch != before.pitch, "Dragging turns the camera");
			check(moved.z > before.z + 1, "Forward flies the camera forward, z=" + moved.z);
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitForScreen(LayoutScreen.class);
			SpotCamera cancelled = copy(context);
			check(cancelled.yaw == before.yaw && cancelled.fov == before.fov && cancelled.z == before.z, "Escape puts the camera back");
			context.runOnClient(minecraft -> minecraft.gui.setScreen(new AimScreen(heart)));
			context.waitTicks(2);
			context.getInput().scroll(2);
			context.waitTicks(1);
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitForScreen(LayoutScreen.class);
			float savedFov = heart.fov;
			check(savedFov < before.fov && settings().contains(Float.toString(savedFov)), "Enter keeps the new lens and saves it");
			click(context, "spotcam.done");
			context.waitTicks(2);

			// Dimensions and sharing.
			String code = context.computeOnClient(minecraft -> SpotcamClient.shareCode(minecraft, heart));
			server.runCommand("execute in minecraft:the_nether run tp @a 0 90 0");
			context.waitFor(minecraft -> minecraft.level != null && minecraft.level.dimension().identifier().getPath().equals("the_nether"), 400);
			context.waitTicks(20);
			check(camera(context) == null, "Each dimension has its own cameras");
			context.runOnClient(minecraft -> SpotcamClient.addShared(minecraft, "look here: " + code + " !"));
			check(camera(context) == null, "A shared camera goes to the dimension it was made in");
			server.runCommand("execute in minecraft:overworld run tp @a 26.5 -46 4.5 60 12");
			context.waitFor(minecraft -> minecraft.level != null && minecraft.level.dimension().identifier().getPath().equals("overworld"), 400);
			context.waitTicks(40);
			SpotCamera shared = camera(context);
			check(shared != heart && shared.x == heart.x && shared.fov == heart.fov && shared.name.equals(heart.name), "The shared camera is the same as the original");
			context.takeScreenshot("11-shared");

			// Entities, chests and see-through blocks, with the game's best transparency.
			context.runOnClient(minecraft -> minecraft.options.improvedTransparency().set(true));
			server.runCommand("fill -6 -58 20 6 -57 20 minecraft:light_blue_stained_glass");
			server.runCommand("summon minecraft:pig 1.2 -51.5 7 {NoAI:1b,NoGravity:1b,Rotation:[180f,0f]}");
			server.runCommand("setblock -2 -52 7 minecraft:chest");
			context.waitTicks(20);
			context.takeScreenshot("12-improved-transparency");
			context.runOnClient(minecraft -> minecraft.options.improvedTransparency().set(false));
			check(SpotcamClient.isHealthy(), "The cameras drew without errors");
			System.out.println("SPOTCAM-TEST all checks passed");
		}
	}

	private static Path copyReference(final String name) {
		try (InputStream in = SpotcamGameTest.class.getResourceAsStream("/" + name)) {
			Path file = Files.createTempFile("spotcam-", "-" + name);
			Files.write(file, in.readAllBytes());
			file.toFile().deleteOnExit();
			return file;
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	/** Types into one of the number boxes on the aim screen. */
	private static void type(final ClientGameTestContext context, final int box, final String text) {
		context.runOnClient(minecraft -> {
			var screen = minecraft.gui.screen();
			EditBox field = screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).skip(box).findFirst().orElseThrow();
			screen.setFocused(field);
			field.setValue(text);
		});
		context.waitTicks(2);
	}

	private static SpotWorld world() {
		return SpotcamClient.world();
	}

	private static SpotWorld world(final ClientGameTestContext context) {
		return context.computeOnClient(minecraft -> SpotcamClient.world());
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

	private static void click(final ClientGameTestContext context, final String label) {
		context.runOnClient(minecraft -> press(minecraft, label, button -> button.getMessage().getContents() instanceof TranslatableContents text && text.getKey().equals(label)));
		context.waitTicks(1);
	}

	/** Presses the card of a camera, counted from 0. */
	private static void click(final ClientGameTestContext context, final int card) {
		context.runOnClient(minecraft -> {
			Component name = SpotcamClient.nameOf(world().cameras.get(card));
			press(minecraft, "card " + card, button -> button.getMessage().equals(name));
		});
		context.waitTicks(1);
	}

	private static void press(final Minecraft minecraft, final String what, final Predicate<AbstractButton> wanted) {
		var screen = minecraft.gui.screen();
		for (var child : screen.children()) {
			if (child instanceof AbstractButton button && wanted.test(button)) {
				var event = new MouseButtonEvent(
					button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)
				);
				minecraft.setLastInputType(InputType.MOUSE);
				check(screen.mouseClicked(event, false), "Button takes the click: " + what);
				screen.mouseReleased(event);
				return;
			}
		}

		throw new AssertionError("No button " + what);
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

	static void check(final boolean ok, final String what) {
		if (!ok) {
			throw new AssertionError(what);
		}

		System.out.println("SPOTCAM-TEST ok: " + what);
	}
}
