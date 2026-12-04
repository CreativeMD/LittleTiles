package team.creative.littletiles.mixin.client.render;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.lighting.LightPipelineAwareModelBlockRenderer;
import net.neoforged.neoforge.client.model.lighting.QuadLighter;
import team.creative.littletiles.client.mod.sable.SableLightingView;
import team.creative.littletiles.common.mod.sable.SableManager;

@Mixin(value = LightPipelineAwareModelBlockRenderer.class, remap = false)
public abstract class NeoForgeSableLightingMixin {

    @WrapMethod(method = "render", require = 1)
    private static boolean littletiles$sableDirectionalShading(VertexConsumer consumer, QuadLighter lighter, BlockAndTintGetter level, BakedModel model, BlockState state,
            BlockPos pos, PoseStack pose, boolean checkSides, RandomSource random, long seed, int overlay, ModelData modelData, RenderType renderType,
            Operation<Boolean> original) {
        Level renderLevel = level instanceof Level l ? l : level instanceof RenderChunkRegion region ? ((RenderChunkRegionAccessor) region).getLevel() : null;
        if (renderLevel != null && SableManager.isDynamic(renderLevel, pos)) {
            level = new SableLightingView(level);
            consumer = SableManager.wrap(consumer);
        }
        return original.call(consumer, lighter, level, model, state, pos, pose, checkSides, random, seed, overlay, modelData, renderType);
    }
}
