package team.creative.littletiles.client.render.block;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.annotation.Nullable;

import it.unimi.dsi.fastutil.ints.Int2ObjectArrayMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.Util;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import team.creative.creativecore.client.render.face.RenderBoxFace;
import team.creative.creativecore.client.render.face.RenderBoxFaceSpecial;
import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.creativecore.common.util.type.map.ChunkLayerMap;
import team.creative.creativecore.common.util.type.map.ChunkLayerMapList;
import team.creative.littletiles.client.render.cache.AdditionalBufferReceiver;
import team.creative.littletiles.client.render.cache.BlockBufferCache;
import team.creative.littletiles.client.render.cache.IBlockBufferCache;
import team.creative.littletiles.client.render.cache.buffer.BufferCache;
import team.creative.littletiles.client.render.cache.build.RenderingBlockContext;
import team.creative.littletiles.client.render.cache.build.RenderingThread;
import team.creative.littletiles.client.render.cache.build.RenderingThread.RenderingBlockedException;
import team.creative.littletiles.client.render.tile.LittleRenderBox;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.tile.LittleTile;
import team.creative.littletiles.common.block.little.tile.parent.IParentCollection;
import team.creative.littletiles.common.block.little.tile.parent.IStructureParentCollection;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.math.face.LittleFace;
import team.creative.littletiles.common.math.face.LittleFaceState;
import team.creative.littletiles.common.math.face.LittleServerFace;
import team.creative.littletiles.common.structure.LittleStructure;
import team.creative.littletiles.common.structure.attribute.LittleStructureAttribute;
import team.creative.littletiles.common.structure.exception.CorruptedConnectionException;
import team.creative.littletiles.common.structure.exception.NotYetConnectedException;
import team.creative.littletiles.common.structure.type.animation.LittleDoor;

@OnlyIn(Dist.CLIENT)
public class BERenderManager {
    
    private BETiles be;
    
    private volatile AtomicInteger blocked = new AtomicInteger(0);
    private volatile byte requestedIndex = -1;
    private int renderState = -1;
    
    private volatile boolean queued = false;
    private boolean eraseBoxCache = false;
    
    public boolean hasLightChanged = false;
    private boolean neighbourChanged = false;
    
    private double cachedRenderDistance = 0;
    private AABB cachedRenderBoundingBox = null;
    private boolean requireRenderingBoundingBoxUpdate = false;
    
    private final BlockBufferCache bufferCache = new BlockBufferCache();
    private Int2ObjectMap<ChunkLayerMapList<LittleRenderBox>> boxCache = null;
    
    public BERenderManager(BETiles be) {
        this.be = be;
    }
    
    public void setBe(BETiles be) {
        this.be = be;
    }
    
    public boolean isInQueue() {
        return queued;
    }
    
    public boolean isInQueueOrBeforeBuilding() {
        return queued || renderState == -1;
    }
    
    public int renderState() {
        return renderState;
    }
    
    public void sectionUpdate(long pos) {
        synchronized (this) {
            if (renderState == -1 && hasAdditionalBuffers() && be.isEmpty()) // Block has not received its content data
                return; // Skip section update entirely because block should retain additional buffers
                
            boolean doesNeedUpdate = neighbourChanged || hasLightChanged || requestedIndex == -1;
            if (renderState != -1 && renderState != RenderingThread.CURRENT_RENDERING_INDEX) { // Skip this for blocks which have never been rendered anyway
                eraseBoxCache = true;
                doesNeedUpdate = true;
                setBuffersEmpty();
            }
            
            hasLightChanged = false;
            
            if (doesNeedUpdate)
                queue(eraseBoxCache, true, pos);
        }
    }
    
    public boolean isBlocked() {
        return blocked.get() > 0;
    }
    
    public boolean getAndSetBlocked() {
        return blocked.getAndIncrement() > 0;
    }
    
    public void unsetBlocked() {
        blocked.decrementAndGet();
    }
    
    public void tilesChanged() {
        requireRenderingBoundingBoxUpdate = true;
        cachedRenderDistance = 0;
        queue(true, false, 0);
    }
    
    public void markRenderBoundingBoxDirty() {
        requireRenderingBoundingBoxUpdate = true;
    }
    
    public double getMaxRenderDistance() {
        if (cachedRenderDistance == 0) {
            double renderDistance = 64;
            for (LittleStructure structure : be.rendering())
                renderDistance = Math.max(renderDistance, structure.getMaxRenderDistance());
            cachedRenderDistance = renderDistance;
        }
        return cachedRenderDistance;
    }
    
    public AABB getRenderBoundingBox() {
        if (requireRenderingBoundingBoxUpdate || cachedRenderBoundingBox == null) {
            double minX = Double.MAX_VALUE;
            double minY = Double.MAX_VALUE;
            double minZ = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE;
            double maxY = -Double.MAX_VALUE;
            double maxZ = -Double.MAX_VALUE;
            boolean found = false;
            for (LittleStructure structure : be.rendering()) {
                AABB box = structure.getRenderBoundingBox();
                if (box == null)
                    continue;
                box = box.move(be.getBlockPos());
                minX = Math.min(box.minX, minX);
                minY = Math.min(box.minY, minY);
                minZ = Math.min(box.minZ, minZ);
                maxX = Math.max(box.maxX, maxX);
                maxY = Math.max(box.maxY, maxY);
                maxZ = Math.max(box.maxZ, maxZ);
                found = true;
            }
            if (found)
                cachedRenderBoundingBox = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
            else
                cachedRenderBoundingBox = new AABB(be.getBlockPos());
            
            requireRenderingBoundingBoxUpdate = false;
        }
        return cachedRenderBoundingBox;
    }
    
    public void onNeighbourChanged() {
        neighbourChanged = true;
        queue(false, false, 0);
    }
    
    public void queue(boolean eraseBoxCache, boolean hasPos, long pos) {
        synchronized (this) {
            requestedIndex++;
            
            this.eraseBoxCache |= eraseBoxCache;
            
            if (!queued && RenderingThread.queue(be, hasPos, pos))
                queued = true;
        }
    }
    
    public int startBuildingCache() throws RenderingBlockedException {
        synchronized (this) {
            if (blocked.getAndIncrement() > 0) {
                blocked.decrementAndGet(); // Make sure the increase is reset because blocking never worked
                throw new RenderingBlockedException();
            }
            if (eraseBoxCache) {
                boxCache = null;
                eraseBoxCache = false;
            }
            return requestedIndex;
        }
        
    }
    
    public boolean finishBuildingCache(int index, ChunkLayerMap<BufferCache> buffers, int renderState, boolean force) {
        synchronized (this) {
            this.renderState = renderState;
            boolean done = force || (index == requestedIndex && this.renderState == renderState);
            if (done)
                queued = false;
            this.hasLightChanged = false;
            bufferCache.setBuffers(buffers);
            return done;
        }
    }
    
    public void resetRenderingState() {
        queued = false;
        requestedIndex = -1;
    }
    
    public void eraseBoxCache() {
        boxCache = null;
    }
    
    public void chunkUnload() {
        synchronized (this) {
            bufferCache.setEmpty();
            boxCache = null;
            cachedRenderBoundingBox = null;
        }
    }
    
    public IBlockBufferCache buffers() {
        return bufferCache;
    }
    
    /** This method has to be called before block receives update and has possibly rendered. Otherwise problems will occur. If not sure rather use {@link BERenderManager.additionalBuffers()} */
    public void additionalBuffers(Consumer<AdditionalBufferReceiver> consumer) {
        bufferCache.executeAdditional(consumer);
    }
    
    public void setBuffersEmpty() {
        bufferCache.setEmpty();
    }
    
    public boolean hasAdditionalBuffers() {
        return bufferCache.hasAdditional();
    }
    
    public void clearAdditional() {
        bufferCache.clearAdditional();
    }
    
    public void beforeBuilding(RenderingBlockContext context) {
        if (neighbourChanged) {
            neighbourChanged = false;
            
            if (boxCache != null)
                for (var entry : boxCache.int2ObjectEntrySet()) {
                    var doors = doorCache(entry.getIntKey() == -1 ? null : be.getStructure(entry.getIntKey()));
                    for (LittleRenderBox cube : entry.getValue())
                        for (int k = 0; k < Facing.VALUES.length; k++) {
                            Facing facing = Facing.VALUES[k];
                            if (cube.box == null)
                                continue;
                            LittleFaceState state = cube.box.getFaceState(facing);
                            
                            if (state.outside())
                                calculateFaces(facing, state, context, (LittleTile) cube.customData, doors, cube, true);
                        }
                }
                    
        }
    }
    
    // Glass behind a separate door must be ready before the first neighbour update.
    private static Function<BETiles, Set<IParentCollection>> doorCache(@Nullable IParentCollection parent) {
        return Util.memoize(other -> {
            Set<IParentCollection> doors = Set.of();
            for (IStructureParentCollection group : other.structures())
                try {
                    if (group != parent && group.getStructure() instanceof LittleDoor door && (parent == null || !parent.isStructureChildSafe(door))) {
                        if (doors.isEmpty())
                            doors = new HashSet<>();
                        doors.add(group);
                    }
                } catch (CorruptedConnectionException | NotYetConnectedException e) {}
            return doors;
        });
    }

    private void calculateFaces(Facing facing, LittleFaceState state, RenderingBlockContext context, @Nullable LittleTile tile, Function<BETiles, Set<IParentCollection>> doors,
            LittleRenderBox cube, boolean recheck) {
        
        LittleFace face = null;
        if (recheck) {
            face = cube.box.generateFace(be.getGrid(), facing);
            
            if (face == null) {
                cube.setFace(facing, RenderBoxFace.NOT_RENDER);
                return;
            }
            
            state = face.calculateOutsideClient(tile, context);
        } else if (state.outside())
            cube.customData = tile;
        
        boolean clip = (state.partially() || state.coveredFully()) && tile != null && tile.isTranslucent();
        BETiles toCheck = clip && state.outside() ? context.getNeighbour(facing) : be;
        Set<IParentCollection> ignored = clip && toCheck != null ? doors.apply(toCheck) : Set.of();
        if (state.coveredFully() && ignored.isEmpty()) {
            cube.setFace(facing, RenderBoxFace.NOT_RENDER);
            return;
        }
        
        if (clip) {
            if (face == null || !ignored.isEmpty()) {
                face = cube.box.generateFace(be.getGrid(), facing);
                if (face != null && state.outside())
                    face.move(facing);
            }
            if (face != null && toCheck != null && toCheck.shouldFaceBeRendered(face, tile, ignored))
                cube.setFace(facing, new RenderBoxFaceSpecial(face.generateFans(), (float) face.grid.pixelLength));
            else
                cube.setFace(facing, RenderBoxFace.NOT_RENDER);
        } else
            cube.setFace(facing, RenderBoxFace.RENDER);
    }
    
    public Int2ObjectMap<ChunkLayerMapList<LittleRenderBox>> cachedBoxes() {
        return boxCache;
    }
    
    public Int2ObjectMap<ChunkLayerMapList<LittleRenderBox>> getRenderingBoxes(RenderingBlockContext context) {
        if (boxCache != null)
            return boxCache;
        
        boxCache = new Int2ObjectArrayMap<>();
        LittleServerFace serverFace = new LittleServerFace(be);
        
        for (IParentCollection parent : be.groups()) {
            ChunkLayerMapList<LittleRenderBox> boxes = new ChunkLayerMapList<>();
            
            var doors = doorCache(parent);
            boxes.consumeEachLayer((layer, list) -> {
                for (LittleTile tile : parent) {
                    if (!tile.canRenderInLayer(layer))
                        continue;
                    
                    for (LittleBox box : tile) {
                        box.hasOrCreateFaceState(parent, tile, serverFace);
                        
                        LittleRenderBox cube = parent.getRenderingBox(tile, box, layer);
                        if (cube == null)
                            continue;
                        
                        // Check for sides which does not need to be rendered
                        for (int k = 0; k < Facing.VALUES.length; k++)
                            calculateFaces(Facing.VALUES[k], cube.box.getFaceState(Facing.VALUES[k]), context, tile, doors, cube, false);
                        
                        list.add(cube);
                    }
                    
                }
            });
            
            if (LittleStructureAttribute.extraRendering(parent.getAttribute())) {
                try {
                    LittleStructure structure = parent.getStructure();
                    structure.checkConnections();
                    structure.getRenderingBoxes(be.getBlockPos(), boxes);
                } catch (CorruptedConnectionException | NotYetConnectedException e) {}
                
            }
            
            if (!boxes.isEmpty())
                boxCache.put(parent instanceof IStructureParentCollection s ? s.getIndex() : -1, boxes);
        }
        return boxCache;
    }
    
}
