package team.creative.littletiles.common.mod.sable;

import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.ModList;
import team.creative.creativecore.common.util.math.origin.IVecOrigin;
import team.creative.littletiles.client.render.mc.RenderChunkExtender;
import team.creative.littletiles.common.level.context.ILittleLevelContext;

public class SableManager {
    
    public static final String MODID = "sable";
    public static final boolean INSTALLED = ModList.get().isLoaded(MODID);
    
    public static @Nullable ILittleLevelContext context(LevelAccessor level, BlockPos pos) {
        if (INSTALLED)
            return SableInteractor.context((Level) level, pos);
        return ILittleLevelContext.STANDARD;
    }
    
    public static @Nullable ILittleLevelContext context(LevelAccessor level, ChunkPos pos) {
        if (INSTALLED)
            return SableInteractor.context((Level) level, pos);
        return ILittleLevelContext.STANDARD;
    }
    
    public static @Nullable ILittleLevelContext context(LevelAccessor level, Vec3 pos) {
        if (INSTALLED)
            return SableInteractor.context((Level) level, pos);
        return ILittleLevelContext.STANDARD;
    }
    
    public static boolean isSubLevel(LevelAccessor level, BlockPos pos) {
        if (INSTALLED)
            return SableInteractor.isSubLevel((Level) level, pos);
        return false;
    }
    
    @OnlyIn(Dist.CLIENT)
    public static @Nullable RenderChunkExtender getRenderChunk(Level level, long pos) {
        return INSTALLED ? SableInteractor.getRenderChunk(level, pos) : null;
    }
    
    @OnlyIn(Dist.CLIENT)
    public static void markDirty(LevelAccessor level, BlockPos pos) {
        if (INSTALLED)
            SableInteractor.markDirty((Level) level, pos);
    }
    
    public static @Nullable IVecOrigin originWrapper(LevelAccessor level, Vec3 pos, IVecOrigin origin) {
        if (INSTALLED)
            return SableInteractor.originWrapper((Level) level, pos, origin);
        return origin;
    }
    
    @OnlyIn(Dist.CLIENT)
    public static boolean isDynamic(Level level, BlockPos pos) {
        if (INSTALLED)
            return SableInteractor.isDynamic(level, pos);
        return false;
    }
    
    @OnlyIn(Dist.CLIENT)
    public static boolean isChunkBuildDynamic() {
        if (INSTALLED)
            return SableInteractor.isChunkBuildDynamic();
        return false;
    }

    @OnlyIn(Dist.CLIENT)
    public static VertexConsumer wrap(VertexConsumer consumer) {
        if (INSTALLED)
            return SableInteractor.wrap(consumer);
        return consumer;
    }
}
