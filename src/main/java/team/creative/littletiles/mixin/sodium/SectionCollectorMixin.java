package team.creative.littletiles.mixin.sodium;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.caffeinemc.mods.sodium.client.render.chunk.ChunkUpdateTypes;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import net.caffeinemc.mods.sodium.client.render.chunk.TaskQueueType;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.SectionCollector;
import team.creative.littletiles.client.render.cache.build.RenderingThread;
import team.creative.littletiles.client.render.level.transition.LevelTransition;
import team.creative.littletiles.client.render.mc.RenderChunkExtender;

@Mixin(SectionCollector.class)
public abstract class SectionCollectorMixin {

    @Unique
    private long littletiles$transitionDeadline;

    @ModifyVariable(method = "visit(Lnet/caffeinemc/mods/sodium/client/render/chunk/RenderSection;I)V", at = @At("STORE"), ordinal = 0, remap = false, require = 1)
    private TaskQueueType littletiles$translucentTransition(TaskQueueType queue, RenderSection section, int flags) {
        var chunk = (RenderChunkExtender) (Object) section;
        if (!ChunkUpdateTypes.isRebuild(section.getPendingUpdate()) || !LevelTransition.takeSodiumTransition(chunk))
            return queue;

        // Share the closing deadline across all sections in this pass.
        if (chunk.getAdditional() != null) {
            if (littletiles$transitionDeadline == 0)
                littletiles$transitionDeadline = System.nanoTime() + 2_000_000L;
            RenderingThread.QUEUE.awaitSection(RenderingThread.MC.level, section.getPosition().asLong(), littletiles$transitionDeadline);
        }
        return TaskQueueType.ZERO_FRAME_DEFER;
    }
}
