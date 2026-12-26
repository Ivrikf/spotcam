package dev.spotcam;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Remembers one camera for every world and dimension, on this computer only. */
public final class SpotStore {
	private static final Logger LOGGER = LoggerFactory.getLogger("spotcam");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private final Path file = FabricLoader.getInstance().getConfigDir().resolve("spotcam.json");
	private final Map<String, SpotCamera> cameras = new HashMap<>();

	public void load() {
		if (!Files.exists(this.file)) {
			return;
		}

		try {
			Map<String, SpotCamera> read = GSON.fromJson(Files.readString(this.file), new TypeToken<Map<String, SpotCamera>>() {}.getType());
			if (read != null) {
				read.forEach((key, camera) -> {
					if (camera != null && camera.isValid()) {
						this.cameras.put(key, camera.sanitize());
					}
				});
			}
		} catch (IOException | JsonParseException e) {
			LOGGER.warn("Could not read {}, starting without saved cameras", this.file, e);
		}
	}

	public void save() {
		Path temporary = this.file.resolveSibling("spotcam.json.tmp");
		try {
			Files.createDirectories(this.file.getParent());
			Files.writeString(temporary, GSON.toJson(this.cameras));
			Files.move(temporary, this.file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOGGER.warn("Could not save {}", this.file, e);
		}
	}

	public @Nullable SpotCamera get(final @Nullable String key) {
		return key == null ? null : this.cameras.get(key);
	}

	public void put(final String key, final SpotCamera camera) {
		this.cameras.put(key, camera);
	}

	public void remove(final String key) {
		this.cameras.remove(key);
	}

	/** Identifies the world and dimension the player is in. */
	public static @Nullable String keyFor(final Minecraft minecraft) {
		if (minecraft.level == null) {
			return null;
		}

		String world;
		if (minecraft.getSingleplayerServer() != null) {
			world = "world/" + minecraft.getSingleplayerServer().getWorldPath(LevelResource.ROOT).normalize().getFileName();
		} else {
			ServerData server = minecraft.getCurrentServer();
			world = "server/" + (server == null ? "unknown" : server.ip);
		}

		return world + "|" + minecraft.level.dimension().identifier();
	}
}
