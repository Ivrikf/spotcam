package dev.spotcam.mixin.sodium;

import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.DeferredTaskList;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.SortedRenderLists;
import net.caffeinemc.mods.sodium.client.render.chunk.occlusion.SectionTree;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = RenderSectionManager.class, remap = false)
public interface RenderSectionManagerAccessor {
	@Invoker("renderOutOfGraph")
	void spotcam$collectVisible(Viewport viewport, FogParameters fog);

	@Accessor("renderLists")
	SortedRenderLists spotcam$getRenderLists();

	@Accessor("renderLists")
	void spotcam$setRenderLists(SortedRenderLists lists);

	@Accessor("taskLists")
	DeferredTaskList spotcam$getTaskLists();

	@Accessor("taskLists")
	void spotcam$setTaskLists(DeferredTaskList lists);

	@Accessor("renderTree")
	SectionTree spotcam$getRenderTree();

	@Accessor("renderTree")
	void spotcam$setRenderTree(SectionTree tree);

	@Accessor("frame")
	int spotcam$getFrame();

	@Accessor("frame")
	void spotcam$setFrame(int frame);

	@Accessor("needsRenderListUpdate")
	void spotcam$setNeedsRenderListUpdate(boolean needsUpdate);
}
