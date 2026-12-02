package team.creative.littletiles.common.mod.sable;

import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinterface.dynamic_directional_shading.ModelBlockRendererCacheExtension;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicDirectionalShading;
import dev.ryanhcode.sable.render.dynamic_shade.SubLevelVertexConsumer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import team.creative.creativecore.common.level.ISubLevel;
import team.creative.creativecore.common.util.math.origin.IVecOrigin;
import team.creative.littletiles.client.render.mc.RenderChunkExtender;
import team.creative.littletiles.common.level.context.ILittleLevelContext;
import team.creative.littletiles.mixin.client.render.AoModelBlockRendererAccessor;

public class SableInteractor {
    
    public static ILittleLevelContext context(Level level, BlockPos pos) {
        if (level == null || pos == null)
            return ILittleLevelContext.STANDARD;
        if (level instanceof ISubLevel sub)
            level = sub.getRealLevel();
        var subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel != null)
            return new SableContext(subLevel);
        return ILittleLevelContext.STANDARD;
    }
    
    public static ILittleLevelContext context(Level level, ChunkPos pos) {
        if (level == null || pos == null)
            return ILittleLevelContext.STANDARD;
        if (level instanceof ISubLevel sub)
            level = sub.getRealLevel();
        var subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel != null)
            return new SableContext(subLevel);
        return ILittleLevelContext.STANDARD;
    }
    
    public static ILittleLevelContext context(Level level, SectionPos pos) {
        if (level == null || pos == null)
            return ILittleLevelContext.STANDARD;
        if (level instanceof ISubLevel sub)
            level = sub.getRealLevel();
        var subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel != null)
            return new SableContext(subLevel);
        return ILittleLevelContext.STANDARD;
    }
    
    public static ILittleLevelContext context(Level level, Vec3 pos) {
        if (level == null || pos == null)
            return ILittleLevelContext.STANDARD;
        if (level instanceof ISubLevel sub)
            level = sub.getRealLevel();
        var subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel != null)
            return new SableContext(subLevel);
        return ILittleLevelContext.STANDARD;
    }
    
    public static boolean isSubLevel(Level level, BlockPos pos) {
        return context(level, pos).isSubLevel();
    }
    
    @OnlyIn(Dist.CLIENT)
    public static @Nullable RenderChunkExtender getRenderChunk(Level level, long pos) {
        var context = context(level, SectionPos.of(pos));
        if (context instanceof SableContext sable && sable.level instanceof ClientSubLevel sub && sub.getRenderData() instanceof VanillaChunkedSubLevelRenderData data)
            return (RenderChunkExtender) data.getRenderSection(SectionPos.of(pos));
        return null;
    }
    
    @OnlyIn(Dist.CLIENT)
    public static void markDirty(Level level, BlockPos pos) {
        if (level instanceof ISubLevel)
            return;
        var c = context(level, pos);
        if (c instanceof SableContext s) {
            int sx = SectionPos.blockToSectionCoord(pos.getX());
            int sy = SectionPos.blockToSectionCoord(pos.getY());
            int sz = SectionPos.blockToSectionCoord(pos.getZ());
            Minecraft.getInstance().execute(() -> ((ClientSubLevel) s.level).getRenderData().setDirty(sx, sy, sz, true));
        }
    }
    
    public static @Nullable IVecOrigin originWrapper(Level level, Vec3 pos, IVecOrigin origin) {
        var c = context(level, pos);
        if (c != null && c.isSubLevel())
            return new VecOriginSable(origin, (SableContext) c);
        return origin;
    }
    
    @OnlyIn(Dist.CLIENT)
    public static boolean isDynamic(Level level, BlockPos pos) {
        return SableDynamicDirectionalShading.isEnabled() && isSubLevel(level, pos);
    }
    
    @OnlyIn(Dist.CLIENT)
    public static boolean isChunkBuildDynamic() {
        return SableDynamicDirectionalShading.isEnabled() && ((ModelBlockRendererCacheExtension) AoModelBlockRendererAccessor.getLightingCache().get()).sable$getOnSubLevel();
    }

    @OnlyIn(Dist.CLIENT)
    public static VertexConsumer wrap(VertexConsumer consumer) {
        // Match Sable's treatment of explicitly unshaded quads as well as normals.
        return new SubLevelVertexConsumer(consumer);
    }
    
}
