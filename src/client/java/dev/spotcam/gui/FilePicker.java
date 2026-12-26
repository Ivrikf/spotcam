package dev.spotcam.gui;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.LoggerFactory;

/** Opens the system's own "choose a file" window, for players in full screen who cannot drag a file in. */
final class FilePicker {
	/** Held until the answer arrives, because the system calls it back later and on its own thread. */
	private static @Nullable SDL_DialogFileCallback waiting;

	private FilePicker() {
	}

	static void open(final Minecraft minecraft, final Consumer<Path> chosen) {
		if (waiting != null) {
			return;
		}

		waiting = SDL_DialogFileCallback.create((userData, files, filter) -> {
			long first = files == 0L ? 0L : MemoryUtil.memGetAddress(files);
			String name = first == 0L ? null : MemoryUtil.memUTF8(first);
			minecraft.execute(() -> {
				if (waiting != null) {
					waiting.free();
					waiting = null;
				}

				if (name != null) {
					try {
						chosen.accept(Path.of(name));
					} catch (InvalidPathException e) {
						LoggerFactory.getLogger("spotcam").warn("Unusable file name", e);
					}
				}
			});
		});
		SDLDialog.SDL_ShowOpenFileDialog(waiting, 0L, minecraft.getWindow().handle(), null, (CharSequence)null, false);
	}
}
