package dev.spotcam.test;

import static dev.spotcam.test.SpotcamGameTest.check;

import dev.spotcam.Shape;
import dev.spotcam.ShareCode;
import dev.spotcam.SpotCamera;
import dev.spotcam.SpotStore;
import dev.spotcam.SpotWorld;
import dev.spotcam.photo.PhotoStore;
import dev.spotcam.photo.SpotPhoto;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Saved files and share codes: things that come from outside and must never be trusted. */
final class DataTest {
	private static final String KEY = "world/Test|minecraft:overworld";

	private DataTest() {
	}

	static void run() {
		try {
			Path folder = Files.createTempDirectory("spotcam-test");
			settings(folder);
			pictures(folder);
		} catch (IOException e) {
			throw new AssertionError(e);
		}

		codes();
	}

	private static void settings(final Path folder) throws IOException {
		Path file = folder.resolve("spotcam.json");
		Files.writeString(
			file,
			"{\"" + KEY + "\": {\"x\": 12.5, \"y\": 70.25, \"z\": -3.0, \"yaw\": 45.0, \"pitch\": 10.0, \"fov\": 33.0, \"enabled\": false, \"showPlayer\": true, "
				+ "\"size\": 0.55, \"anchorX\": 0.0, \"anchorY\": 1.0}}"
		);
		SpotStore store = new SpotStore(file);
		store.load();
		SpotWorld world = store.get(KEY);
		check(world != null && world.cameras.size() == 1, "A camera saved by 0.3 is still there");
		SpotCamera camera = world.cameras.getFirst();
		check(camera.x == 12.5 && camera.y == 70.25 && camera.fov == 33.0F && camera.size == 0.55F && camera.anchorY == 1.0F && camera.showPlayer, "It kept its place and window");
		check(!world.visible && camera.shape == Shape.SQUARE && camera.name.isEmpty(), "A hidden window stays hidden");
		check(Files.exists(folder.resolve("spotcam-0.3-backup.json")), "The old file is kept as a backup");

		camera.shape = Shape.WIDE;
		camera.photo = new SpotPhoto("0123456789abcdef.png");
		world.add(new SpotCamera());
		store.save();
		SpotStore again = new SpotStore(file);
		again.load();
		check(again.get(KEY).cameras.size() == 2 && again.get(KEY).selected == 1, "Several cameras are saved and loaded");
		check(again.get(KEY).cameras.getFirst().shape == Shape.WIDE && again.usesPhoto("0123456789abcdef.png"), "Shape and photo are saved");

		Files.writeString(
			file,
			"{\"version\": 2, \"worlds\": {\"" + KEY + "\": {\"selected\": 99, \"cameras\": [null, {\"x\": 1e300}, "
				+ "{\"x\": 1, \"fov\": 9999, \"shape\": \"BANANA\", \"photo\": {\"file\": \"../../secret.png\"}}]}}}"
		);
		SpotStore edited = new SpotStore(file);
		edited.load();
		SpotCamera repaired = edited.get(KEY).selected();
		check(edited.get(KEY).cameras.size() == 1 && repaired.fov == SpotCamera.MAX_FOV && repaired.shape == Shape.SQUARE, "Broken values are repaired");
		check(repaired.photo == null, "A photo path outside the mod's folder is refused");

		Files.writeString(file, "{ not json");
		SpotStore damaged = new SpotStore(file);
		damaged.load();
		check(damaged.get(KEY) == null && Files.exists(folder.resolve("spotcam-unreadable.json")), "A damaged file does not crash and is kept");
	}

	private static void pictures(final Path folder) throws IOException {
		Path file = folder.resolve("picture.png");
		Files.write(file, "0000ftypavif0000".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
		try {
			PhotoStore.add(file);
			throw new AssertionError("An AVIF picture must be refused");
		} catch (PhotoStore.UnsupportedPicture e) {
			check("AVIF".equals(e.format), "An unknown format is named in the message");
		}

		Files.write(file, "RIFF0000WEBPVP8 garbage".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
		try {
			PhotoStore.add(file);
			throw new AssertionError("A damaged WebP must be refused");
		} catch (IOException e) {
			check(true, "A damaged WebP is refused without a crash");
		}
	}

	private static void codes() {
		SpotCamera camera = new SpotCamera();
		camera.name = "לב";
		camera.x = -1234.567;
		camera.y = 80.5;
		camera.z = 9876.25;
		camera.yaw = -170.0F;
		camera.pitch = 12.0F;
		camera.fov = 36.0F;
		camera.shape = Shape.PORTRAIT;
		camera.photo = new SpotPhoto("0123456789abcdef.png");
		String code = ShareCode.write(camera, "minecraft:overworld");
		check(code.length() < 200, "A code fits in one chat message, length=" + code.length());
		ShareCode.Shared shared = ShareCode.read("<Friend> try " + code + " please");
		check(shared != null && shared.dimension().equals("minecraft:overworld"), "A code is found inside a sentence");
		SpotCamera copy = shared.camera();
		check(
			copy.x == camera.x && copy.y == camera.y && copy.z == camera.z && copy.yaw == camera.yaw && copy.fov == camera.fov
				&& copy.shape == camera.shape && copy.name.equals(camera.name),
			"A code brings back the same camera, Hebrew name included"
		);
		SpotCamera exact = new SpotCamera();
		exact.x = 192.11;
		exact.y = 64;
		exact.z = -8.5;
		check(exact.placeText().equals("192.11 / 64.00 / -8.50"), "Places are written exactly: " + exact.placeText());
		check(copy.photo == null, "The photo is not part of a code");
		int accepted = 0;
		for (int i = 6; i < code.length(); i++) {
			char other = code.charAt(i) == 'A' ? 'B' : 'A';
			if (ShareCode.read(code.substring(0, i) + other + code.substring(i + 1)) != null) accepted++;
		}

		check(accepted <= 1, "Codes with a typo are refused, let through: " + accepted);
		check(ShareCode.read(null) == null && ShareCode.read("") == null && ShareCode.read("SPOT1." + "A".repeat(300)) == null, "Nonsense is refused");
		SpotCamera far = new SpotCamera();
		far.x = Double.NaN;
		check(ShareCode.read(ShareCode.write(far, "minecraft:overworld")) == null, "Impossible places are refused");
	}
}
