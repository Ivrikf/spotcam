package dev.spotcam.test;

import static dev.spotcam.test.SpotcamGameTest.check;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import dev.spotcam.SpotcamClient;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;

/** Other mods draw players on the title screen. Leaving a world with a camera in it must not spoil that. */
final class AfterWorldTest {
	private static final class SkinScreen extends Screen {
		private SkinScreen() {
			super(Component.literal("skin"));
		}

		@Override
		protected void init() {
			PlayerSkinWidget skin = new PlayerSkinWidget(120, 180, this.minecraft.getEntityModels(), DefaultPlayerSkin::getDefaultSkin);
			skin.setPosition(this.width / 2 - 60, this.height / 2 - 90);
			this.addRenderableWidget(skin);
		}
	}

	private AfterWorldTest() {
	}

	static void run(final ClientGameTestContext context) {
		int before = colours(context, "title-before");
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.waitTicks(10);
			for (int i = 0; i < 3; i++) {
				context.getInput().pressKey(SpotcamClient.PLACE);
				context.waitTicks(3);
			}

			context.runOnClient(minecraft -> SpotcamClient.world().cameras.forEach(camera -> camera.pinned = true));
			context.waitTicks(20);
		}

		context.waitTicks(20);
		context.runOnClient(minecraft -> fillFreedMemory());
		context.waitTicks(3);
		int after = colours(context, "title-after");
		System.out.println("SPOTCAM-TEST skin colours before=" + before + " after=" + after);
		check(context.computeOnClient(minecraft -> !RenderSystem.getShaderFog().buffer().isClosed()), "The game's fog does not point at a freed buffer");
		check(context.computeOnClient(minecraft -> !RenderSystem.getGlobalSettingsUniform().isClosed()), "The game's settings do not point at a freed buffer");
		check(after > before / 2, "A player on the title screen keeps its colours");
		System.out.println("SPOTCAM-TEST all checks passed");
	}

	/** Fills small pieces of graphics memory with bright yellow "fog", the way a busy game with many mods soon would. */
	private static void fillFreedMemory() {
		for (int i = 0; i < 3000; i++) {
			ByteBuffer data = ByteBuffer.allocateDirect(FogRenderer.FOG_UBO_SIZE).order(ByteOrder.nativeOrder());
			for (float value : new float[] {1, 1, 0, 1, -2, -1, -2, -1, -1, -1}) {
				data.putFloat(value);
			}

			RenderSystem.getDevice().createBuffer(() -> "spotcam test", GpuBuffer.USAGE_UNIFORM, data.rewind());
		}
	}

	/** Counts the colours of the player model in the middle of the screen. A spoiled model has only one or two. */
	private static int colours(final ClientGameTestContext context, final String name) {
		context.setScreen(SkinScreen::new);
		context.waitTicks(5);
		Path file = context.takeScreenshot(name);
		context.setScreen(() -> new net.minecraft.client.gui.screens.TitleScreen());
		try (var image = com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(file))) {
			Map<Integer, Integer> seen = new HashMap<>();
			for (int y = image.getHeight() / 4; y < image.getHeight() * 3 / 4; y++) {
				for (int x = image.getWidth() * 45 / 100; x < image.getWidth() * 55 / 100; x++) {
					seen.merge(image.getPixel(x, y), 1, Integer::sum);
				}
			}

			return (int)seen.values().stream().filter(count -> count > 40).count();
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}
}
