package dev.spotcam;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Remembers the cameras of every world and dimension, on this computer only. */
public final class SpotStore {
	private static final Logger LOGGER = LoggerFactory.getLogger("spotcam");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int VERSION = 2;
	private final Path file;
	private final Map<String, SpotWorld> worlds = new HashMap<>();

	public SpotStore() {
		this(FabricLoader.getInstance().getConfigDir().resolve("spotcam.json"));
	}

	public SpotStore(final Path file) {
		this.file = file;
	}

	public void load() {
		if (!Files.exists(this.file)) {
			return;
		}

		try {
			JsonObject root = JsonParser.parseString(Files.readString(this.file)).getAsJsonObject();
			if (root.has("version")) {
				root.getAsJsonObject("worlds").asMap().forEach((key, value) -> this.worlds.put(key, GSON.fromJson(value, SpotWorld.class).sanitize()));
			} else {
				// Up to 0.3 a world had exactly one camera, stored right under its name.
				Files.copy(this.file, this.file.resolveSibling("spotcam-0.3-backup.json"), StandardCopyOption.REPLACE_EXISTING);
				root.asMap().forEach((key, value) -> this.worlds.put(key, fromSingleCamera(value)));
			}

			this.worlds.values().removeIf(world -> world.cameras.isEmpty());
		} catch (IOException | JsonParseException | IllegalStateException | NullPointerException | ClassCastException e) {
			LOGGER.warn("Could not read {}, starting without saved cameras. The file is kept as spotcam-unreadable.json", this.file, e);
			this.worlds.clear();
			try {
				Files.copy(this.file, this.file.resolveSibling("spotcam-unreadable.json"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException copy) {
				LOGGER.warn("Could not keep a copy", copy);
			}
		}
	}

	private static SpotWorld fromSingleCamera(final JsonElement value) {
		SpotWorld world = new SpotWorld();
		world.cameras.add(GSON.fromJson(value, SpotCamera.class));
		JsonElement enabled = value.getAsJsonObject().get("enabled");
		world.visible = enabled == null || enabled.getAsBoolean();
		return world.sanitize();
	}

	public void save() {
		Path temporary = this.file.resolveSibling(this.file.getFileName() + ".tmp");
		JsonObject root = new JsonObject();
		root.addProperty("version", VERSION);
		root.add("worlds", GSON.toJsonTree(this.worlds));
		try {
			Files.createDirectories(this.file.getParent());
			Files.writeString(temporary, GSON.toJson(root));
			Files.move(temporary, this.file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOGGER.warn("Could not save {}", this.file, e);
		}
	}

	public @Nullable SpotWorld get(final @Nullable String key) {
		return key == null ? null : this.worlds.get(key);
	}

	public SpotWorld getOrCreate(final String key) {
		return this.worlds.computeIfAbsent(key, k -> new SpotWorld());
	}

	/** Whether any camera anywhere still shows this picture file. */
	public boolean usesPhoto(final String photoFile) {
		return this.worlds.values().stream().map(world -> world.cameras).flatMap(List::stream).anyMatch(c -> c.photo != null && photoFile.equals(c.photo.file));
	}

	/** Identifies the world and dimension the player is in. */
	public static @Nullable String keyFor(final Minecraft minecraft) {
		return minecraft.level == null ? null : keyFor(minecraft, minecraft.level.dimension().identifier().toString());
	}

	/** Identifies another dimension of the world the player is in. */
	public static String keyFor(final Minecraft minecraft, final String dimension) {
		String world;
		if (minecraft.getSingleplayerServer() != null) {
			world = "world/" + minecraft.getSingleplayerServer().getWorldPath(LevelResource.ROOT).normalize().getFileName();
		} else {
			ServerData server = minecraft.getCurrentServer();
			world = "server/" + (server == null ? "unknown" : server.ip);
		}

		return world + "|" + dimension;
	}
}
