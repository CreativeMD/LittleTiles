package team.creative.littletiles.common.structure;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import it.unimi.dsi.fastutil.ints.Int2ObjectArrayMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import team.creative.creativecore.common.network.CreativePacket;
import team.creative.creativecore.common.util.math.base.Axis;
import team.creative.creativecore.common.util.math.box.ABB;
import team.creative.creativecore.common.util.math.transformation.Rotation;
import team.creative.creativecore.common.util.math.vec.Vec3d;
import team.creative.creativecore.common.util.type.itr.IterableIterator;
import team.creative.creativecore.common.util.type.list.Pair;
import team.creative.creativecore.common.util.type.map.ChunkLayerMapList;
import team.creative.creativecore.common.util.type.map.HashMapList;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.api.common.tool.ILittleTool;
import team.creative.littletiles.client.render.tile.LittleRenderBox;
import team.creative.littletiles.common.action.exception.LittleActionException;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.tile.LittleTile;
import team.creative.littletiles.common.block.little.tile.LittleTileContext;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;
import team.creative.littletiles.common.block.little.tile.group.LittleGroupAbsolute;
import team.creative.littletiles.common.block.little.tile.group.LittleGroupHolder;
import team.creative.littletiles.common.block.little.tile.parent.IStructureParentCollection;
import team.creative.littletiles.common.block.little.tile.parent.StructureParentCollection;
import team.creative.littletiles.common.entity.animation.LittleAnimationEntity;
import team.creative.littletiles.common.entity.animation.LittleAnimationLevel;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.level.LittleUpdateCollector;
import team.creative.littletiles.common.level.little.LittleLevelTransitionManager;
import team.creative.littletiles.common.level.little.LittleSubLevel;
import team.creative.littletiles.common.math.box.SurroundingBox;
import team.creative.littletiles.common.math.location.StructureLocation;
import team.creative.littletiles.common.math.vec.LittleVec;
import team.creative.littletiles.common.math.vec.LittleVecAbsolute;
import team.creative.littletiles.common.math.vec.LittleVecGrid;
import team.creative.littletiles.common.packet.entity.animation.LittleAnimationBlocksPacket;
import team.creative.littletiles.common.packet.entity.animation.LittleBlockChange;
import team.creative.littletiles.common.packet.structure.StructureBlockToEntityPacket;
import team.creative.littletiles.common.packet.structure.StructureEntityToBlockPacket;
import team.creative.littletiles.common.packet.structure.StructureUpdate;
import team.creative.littletiles.common.placement.Placement;
import team.creative.littletiles.common.placement.PlacementPreview;
import team.creative.littletiles.common.placement.PlacementResult;
import team.creative.littletiles.common.placement.mode.PlacementMode;
import team.creative.littletiles.common.structure.connection.ILevelPositionProvider;
import team.creative.littletiles.common.structure.connection.LittleStructureRelationCache;
import team.creative.littletiles.common.structure.connection.block.StructureBlockConnector;
import team.creative.littletiles.common.structure.connection.children.LevelChildrenList;
import team.creative.littletiles.common.structure.connection.children.StructureChildConnection;
import team.creative.littletiles.common.structure.directional.StructureDirectionalField;
import team.creative.littletiles.common.structure.exception.CorruptedConnectionException;
import team.creative.littletiles.common.structure.exception.MissingChildException;
import team.creative.littletiles.common.structure.exception.MissingParentException;
import team.creative.littletiles.common.structure.exception.NotEnoughSpaceForStructureException;
import team.creative.littletiles.common.structure.exception.NotYetConnectedException;
import team.creative.littletiles.common.structure.exception.RemovedStructureException;
import team.creative.littletiles.common.structure.relative.StructureAbsolute;
import team.creative.littletiles.common.structure.signal.SignalContext;
import team.creative.littletiles.common.structure.signal.component.ISignalComponent;
import team.creative.littletiles.common.structure.signal.component.ISignalStructureComponent;
import team.creative.littletiles.common.structure.signal.component.SignalComponentType;
import team.creative.littletiles.common.structure.signal.input.InternalSignalInput;
import team.creative.littletiles.common.structure.signal.output.InternalSignalOutput;
import team.creative.littletiles.common.structure.signal.output.SignalExternalOutputHandler;
import team.creative.littletiles.common.structure.signal.schedule.ISignalSchedulable;
import team.creative.littletiles.server.LittleTilesServer;

public abstract class LittleStructure implements ISignalSchedulable, ILevelPositionProvider, SignalContext {
    
    public final LittleStructureType type;
    public final IStructureParentCollection mainBlock;
    private final List<StructureBlockConnector> blocks = new ArrayList<>();
    
    public String name;
    
    public final LevelChildrenList children = new LevelChildrenList(this);
    
    private Int2ObjectMap<SignalExternalOutputHandler> externalHandler;
    private final InternalSignalInput[] inputs;
    private final InternalSignalOutput[] outputs;
    
    private boolean signalChanged = false;
    private boolean queuedForNextTick = false;
    
    public LittleStructure(LittleStructureType type, IStructureParentCollection mainBlock) {
        this.type = type;
        this.mainBlock = mainBlock;
        this.inputs = type.createInputs(this);
        this.outputs = type.createOutputs(this);
    }
    
    // ================Basics================
    
    @Override
    public Level getStructureLevel() {
        if (mainBlock == null || mainBlock.isRemoved())
            return null;
        return mainBlock.getLevel();
    }
    
    @Override
    public Level getComponentLevel() {
        return getStructureLevel();
    }
    
    public boolean hasLevel() {
        return mainBlock != null && mainBlock.getLevel() != null && !mainBlock.isRemoved();
    }
    
    public boolean isClient() {
        return mainBlock != null && mainBlock.isClient();
    }
    
    @Override
    public BlockPos getStructurePos() {
        return mainBlock.getPos();
    }
    
    public int getIndex() {
        return mainBlock.getIndex();
    }
    
    public int getAttribute() {
        return type.attribute;
    }
    
    public StructureLocation getStructureLocation() {
        return new StructureLocation(this);
    }
    
    // ================Connections================
    
    public boolean hasParent() {
        return children.hasParent();
    }
    
    public StructureChildConnection getParent() {
        return children.getParent();
    }
    
    public void checkInternalConnections() throws CorruptedConnectionException, NotYetConnectedException {
        if (mainBlock.isRemoved())
            throw new RemovedStructureException();
        for (StructureBlockConnector block : blocks)
            block.checkConnection();
    }
    
    public void checkConnections() throws CorruptedConnectionException, NotYetConnectedException {
        if (mainBlock.isRemoved())
            throw new RemovedStructureException();
        
        for (StructureBlockConnector block : blocks)
            block.checkConnection();
        
        try {
            if (hasParent())
                getParent().checkConnection();
        } catch (CorruptedConnectionException e) {
            throw new MissingParentException(getParent(), e);
        }
        
        for (StructureChildConnection child : children.all())
            try {
                child.getStructureUncached().checkConnections();
            } catch (CorruptedConnectionException e) {
                throw new MissingChildException(child, e);
            }
    }
    
    public void updateConnectionToParent(StructureChildConnection parentConnection) throws CorruptedConnectionException, NotYetConnectedException {
        int childId = parentConnection.getChildId();
        LittleStructure parent = parentConnection.getStructure();
        parent.children.connectToChild(childId, this);
        this.children.connectToParentAsChild(childId, parent);
        parent.updateStructure();
    }
    
    /** use it at your own risk getAttribute() must return the new attribute */
    public void tryAttributeChangeForBlocks() throws CorruptedConnectionException, NotYetConnectedException {
        int attribute = getAttribute();
        mainBlock.setAttribute(attribute);
        for (StructureBlockConnector block : blocks)
            try {
                block.getList().setAttribute(attribute);
            } catch (CorruptedConnectionException | NotYetConnectedException e) {}
    }
    
    public int count() throws CorruptedConnectionException, NotYetConnectedException {
        int count = mainBlock.size();
        for (StructureBlockConnector block : blocks)
            count += block.count();
        return count;
    }
    
    public boolean isChildOf(LittleStructure structure) throws CorruptedConnectionException, NotYetConnectedException {
        if (structure == this)
            return true;
        if (hasParent())
            return getParent().getStructure().isChildOf(structure);
        return false;
    }
    
    public LittleStructure findTopStructure() throws CorruptedConnectionException, NotYetConnectedException {
        if (hasParent())
            return getParent().getStructure().findTopStructure();
        return this;
    }
    
    // ================Tiles================
    
    public IStructureParentCollection getBlock(BlockPos pos) {
        if (mainBlock.getPos().equals(pos))
            return mainBlock;
        for (StructureBlockConnector block : blocks)
            if (block.is(pos))
                try {
                    return block.getList();
                } catch (CorruptedConnectionException | NotYetConnectedException e) {
                    return null;
                }
        return null;
    }
    
    public void addBlock(StructureParentCollection block) {
        blocks.add(new StructureBlockConnector(this, block.getPos().subtract(getStructurePos())));
    }
    
    public void takeOverBlocks(LittleStructure structure) {
        for (StructureBlockConnector c : structure.blocks)
            blocks.add(new StructureBlockConnector(this, c.pos));
    }
    
    public Iterable<BlockPos> positions() {
        return new IterableIterator<BlockPos>() {
            
            boolean first = true;
            Iterator<StructureBlockConnector> iterator = blocks.iterator();
            
            @Override
            public boolean hasNext() {
                return first || iterator.hasNext();
            }
            
            @Override
            public BlockPos next() {
                if (first) {
                    first = false;
                    return mainBlock.getPos();
                }
                return iterator.next().getAbsolutePos();
            }
        };
    }
    
    public Iterable<BETiles> blocks() throws CorruptedConnectionException, NotYetConnectedException {
        checkInternalConnections();
        return new IterableIterator<BETiles>() {
            
            boolean first = true;
            Iterator<StructureBlockConnector> iterator = blocks.iterator();
            
            @Override
            public boolean hasNext() {
                return first || iterator.hasNext();
            }
            
            @Override
            public BETiles next() {
                if (first) {
                    first = false;
                    return mainBlock.getBE();
                }
                try {
                    return iterator.next().getBlockEntity();
                } catch (CorruptedConnectionException | NotYetConnectedException e) {
                    e.printStackTrace();
                    throw new RuntimeException(e);
                }
            }
        };
    }
    
    public Iterable<IStructureParentCollection> blocksList() throws CorruptedConnectionException, NotYetConnectedException {
        checkConnections();
        return new IterableIterator<IStructureParentCollection>() {
            
            boolean first = true;
            Iterator<StructureBlockConnector> iterator = blocks.iterator();
            
            @Override
            public boolean hasNext() {
                return first || iterator.hasNext();
            }
            
            @Override
            public IStructureParentCollection next() {
                if (first) {
                    first = false;
                    return mainBlock;
                }
                try {
                    return iterator.next().getList();
                } catch (CorruptedConnectionException | NotYetConnectedException e) {
                    e.printStackTrace();
                    throw new RuntimeException(e);
                }
            }
        };
    }
    
    public Iterable<Pair<IStructureParentCollection, LittleTile>> tiles() throws CorruptedConnectionException, NotYetConnectedException {
        Iterator<IStructureParentCollection> iterator = blocksList().iterator();
        return new IterableIterator<Pair<IStructureParentCollection, LittleTile>>() {
            
            Iterator<LittleTile> inBlock = null;
            Pair<IStructureParentCollection, LittleTile> pair = null;
            
            @Override
            public boolean hasNext() {
                while (inBlock == null || !inBlock.hasNext()) {
                    if (!iterator.hasNext())
                        return false;
                    IStructureParentCollection list = iterator.next();
                    pair = new Pair<>(list, null);
                    inBlock = list.iterator();
                }
                return true;
            }
            
            @Override
            public Pair<IStructureParentCollection, LittleTile> next() {
                pair.setValue(inBlock.next());
                return pair;
            }
        };
    }
    
    public HashMapList<BlockPos, IStructureParentCollection> collectAllBlocksListSameWorld() throws CorruptedConnectionException, NotYetConnectedException {
        return collectAllBlocksListSameWorld(new HashMapList<>());
    }
    
    protected HashMapList<BlockPos, IStructureParentCollection> collectAllBlocksListSameWorld(
            HashMapList<BlockPos, IStructureParentCollection> map) throws CorruptedConnectionException, NotYetConnectedException {
        for (IStructureParentCollection list : blocksList())
            map.add(list.getPos(), list);
        for (StructureChildConnection child : children.all())
            if (!child.isLinkToAnotherWorld())
                child.getStructure().collectAllBlocksListSameWorld(map);
        return map;
    }
    
    // ================Placing================
    
    /** takes name of stack and connects the structure to its children (does so recursively)
     * 
     * @param stack */
    public void placedStructure(@Nullable ItemStack stack) {
        if (name == null && stack != null && stack.has(DataComponents.ITEM_NAME))
            name = stack.get(DataComponents.ITEM_NAME).tryCollapseToString();
    }
    
    public void afterPlaced() {
        if (!isClient())
            schedule();
    }
    
    public void finishedPlacement(Placement placement) {}
    
    // ================Save and loading================
    
    public void load(CompoundTag nbt, HolderLookup.Provider provider) {
        blocks.clear();
        
        // LoadTiles
        if (nbt.contains("b")) {
            blocks.clear();
            int[] array = nbt.getIntArray("b");
            for (int i = 0; i + 2 < array.length; i += 3)
                blocks.add(new StructureBlockConnector(this, new BlockPos(array[i], array[i + 1], array[i + 2])));
        }
        
        if (nbt.contains("n"))
            name = nbt.getString("n");
        else
            name = null;
        
        children.load(nbt);
        
        for (StructureDirectionalField field : type.directional) {
            if (nbt.contains(field.saveKey))
                field.createAndSet(this, nbt);
            else
                field.set(this, failedLoadingRelative(nbt, field));
        }
        
        if (nbt.contains("ex")) {
            ListTag list = nbt.getList("ex", Tag.TAG_COMPOUND);
            externalHandler = new Int2ObjectArrayMap<>();
            for (int i = 0; i < list.size(); i++) {
                try {
                    SignalExternalOutputHandler handler = new SignalExternalOutputHandler(this, list.getCompound(i));
                    externalHandler.put(handler.index, handler);
                } catch (ParseException e) {
                    e.printStackTrace();
                }
            }
        }
        loadExtra(nbt, provider);
        if (inputs != null)
            for (int i = 0; i < inputs.length; i++)
                inputs[i].load(nbt);
        if (outputs != null)
            for (int i = 0; i < outputs.length; i++)
                outputs[i].load(nbt.getCompound(outputs[i].component.identifier));
    }
    
    @OnlyIn(Dist.CLIENT)
    public void loadUpdatePacket(CompoundTag nbt, HolderLookup.Provider provider) {
        load(nbt, provider);
    }
    
    /** called after the block has fully loaded. Can be used to schedule structure for tick */
    public void postLoad() {}
    
    protected Object failedLoadingRelative(CompoundTag nbt, StructureDirectionalField field) {
        return field.getDefault(this);
    }
    
    protected abstract void loadExtra(CompoundTag nbt, HolderLookup.Provider provider);
    
    public CompoundTag savePreview(CompoundTag nbt, HolderLookup.Provider provider, BlockPos newCenter) {
        LittleVecGrid vec = new LittleVecGrid(new LittleVec(mainBlock.getGrid(), getStructurePos().subtract(newCenter)), mainBlock.getGrid());
        
        LittleVecGrid inverted = vec.copy();
        inverted.invert();
        
        for (StructureDirectionalField field : type.directional) {
            Object value = field.get(this);
            field.set(this, field.move(value, vec));
            field.save(nbt, value);
            field.set(this, field.move(value, inverted));
        }
        
        saveInternalExtra(nbt, provider, true);
        return nbt;
    }
    
    public void save(CompoundTag nbt, HolderLookup.Provider provider) {
        children.save(nbt);
        
        int[] array = new int[blocks.size() * 3];
        for (int i = 0; i < blocks.size(); i++) {
            StructureBlockConnector block = blocks.get(i);
            array[i * 3] = block.pos.getX();
            array[i * 3 + 1] = block.pos.getY();
            array[i * 3 + 2] = block.pos.getZ();
        }
        if (array.length > 0)
            nbt.putIntArray("b", array);
        
        for (StructureDirectionalField field : type.directional) {
            Object value = field.get(this);
            field.save(nbt, value);
        }
        
        saveInternalExtra(nbt, provider, false);
    }
    
    protected void saveInternalExtra(CompoundTag nbt, HolderLookup.Provider provider, boolean preview) {
        nbt.putString("id", type.id);
        if (name != null)
            nbt.putString("n", name);
        else
            nbt.remove("n");
        
        if (externalHandler != null && !externalHandler.isEmpty()) {
            ListTag list = new ListTag();
            for (SignalExternalOutputHandler handler : externalHandler.values())
                list.add(handler.write(preview));
            nbt.put("ex", list);
        } else
            nbt.remove("ex");
        if (inputs != null)
            for (int i = 0; i < inputs.length; i++)
                inputs[i].save(preview, nbt);
        if (outputs != null)
            for (int i = 0; i < outputs.length; i++)
                nbt.put(outputs[i].component.identifier, outputs[i].save(preview, new CompoundTag()));
            
        saveExtra(nbt, provider);
    }
    
    protected abstract void saveExtra(CompoundTag nbt, HolderLookup.Provider provider);
    
    public void unload() {}
    
    // ====================Destroy====================
    
    public void tileDestroyed() throws CorruptedConnectionException, NotYetConnectedException {
        if (hasParent()) {
            getParent().getStructure().tileDestroyed();
            return;
        }
        
        checkConnections();
        LittleUpdateCollector neighbor = new LittleUpdateCollector();
        removeStructure(neighbor);
        neighbor.process();
    }
    
    public void removeStructure(LittleUpdateCollector neighbor) throws CorruptedConnectionException, NotYetConnectedException {
        checkConnections();
        structureDestroyed();
        
        for (StructureChildConnection child : children.all())
            child.destroyStructure(neighbor);
        
        Level level = mainBlock.getLevel();
        neighbor.add(level, mainBlock.getPos());
        for (StructureBlockConnector block : blocks) {
            neighbor.add(level, block.getAbsolutePos());
            block.remove();
        }
        mainBlock.getBE().updateTilesSecretly((x) -> x.removeStructure(getIndex()));
    }
    
    public void removeStructureSameLevelWithoutCheck(LittleUpdateCollector neighbor) throws CorruptedConnectionException, NotYetConnectedException {
        structureDestroyed();
        
        for (StructureChildConnection child : children.all())
            if (!child.isLinkToAnotherWorld())
                child.destroyStructureSameLevel(neighbor);
            
        Level level = mainBlock.getLevel();
        neighbor.add(level, mainBlock.getPos());
        for (StructureBlockConnector block : blocks) {
            neighbor.add(level, block.getAbsolutePos());
            block.remove();
        }
        mainBlock.getBE().updateTilesSecretly((x) -> x.removeStructure(getIndex()));
    }
    
    protected void callStructureDestroyedToSameWorld() {
        for (StructureChildConnection child : children.all())
            if (!child.isLinkToAnotherWorld())
                try {
                    child.getStructure().callStructureDestroyedToSameWorld();
                } catch (CorruptedConnectionException | NotYetConnectedException e) {}
        structureDestroyed();
    }
    
    /** Is called before the structure is removed */
    @Override
    public void structureDestroyed() {
        unload();
    }
    
    // ================Animation================
    
    public boolean isAnimated() {
        return getStructureLevel() instanceof LittleSubLevel sub && sub.getHolder() instanceof LittleAnimationEntity entity && !entity.isRemoved() && entity.is(this);
    }
    
    public LittleAnimationEntity getAnimationEntity() {
        if (getStructureLevel() instanceof LittleSubLevel sub && sub.getHolder() instanceof LittleAnimationEntity entity && entity.getStructureOrNull() == this)
            return entity;
        return null;
    }
    
    public StructureAbsolute createAnimationCenter(BlockPos pos, LittleGrid grid) {
        return null;
    }
    
    public boolean playSoundWhenChangingState() {
        return true;
    }
    
    /** Called before structure is removed. New structure already exists. Can be used to transfer information, that are not saved or loaded.
     *
     * @param newStructure
     *            to continue to exist */
    protected void transferOverFormChange(LittleStructure newStructure) {}
    
    /** for this method to work <code>createAnimationCenter()</code> needs to be overridden */
    public LittleAnimationEntity changeToEntityForm() throws LittleActionException {
        if (isAnimated())
            return null;
        
        checkConnections();
        LittleStructureRelationCache cache = new LittleStructureRelationCache(this);
        
        StructureLocation location = getStructureLocation();
        Level level = getStructureLevel();
        LittleAnimationLevel subLevel = new LittleAnimationLevel(level);
        
        BlockPos pos = getStructurePos();
        Placement placement = new Placement(null, subLevel, PlacementPreview.load(null, PlacementMode.ALL, getAbsolutePreviewsSameLevelOnly(pos))).setPlaySounds(
            playSoundWhenChangingState());
        LittleUpdateCollector collector = new LittleUpdateCollector();
        
        LittleAnimationEntity entity = new LittleAnimationEntity(level, subLevel, createAnimationCenter(mainBlock.getPos(), mainBlock.getGrid()), placement);
        if (getParent() != null)
            entity.getStructure().updateConnectionToParent(getParent());
        level.addFreshEntity(entity);
        LittleTiles.NETWORK.sendToClientTracking(new StructureBlockToEntityPacket(location, entity), entity);
        
        transferOverFormChange(entity.getStructure());
        
        removeStructureSameLevelWithoutCheck(collector);
        entity.getStructure().transferChildrenToAnimation(entity);
        
        LittleTilesServer.NEIGHBOR.schedule(collector);
        entity.clearTrackingChanges();
        entity.initialTick();
        
        cache.forEachSameLevel(entity.getStructure(), (old, current) -> {
            if (old.isQueuedForNextTick())
                current.queueForNextTick();
        });
        
        return entity;
    }
    
    protected void transferChildrenToAnimation(LittleAnimationEntity entity) throws CorruptedConnectionException, NotYetConnectedException {
        for (StructureChildConnection child : children.all()) {
            LittleStructure childStructure = child.getStructure();
            if (child.isLinkToAnotherWorld()) {
                LittleAnimationEntity subAnimation = childStructure.getAnimationEntity();
                LittleLevelTransitionManager.moveTo(subAnimation, entity.getSubLevel());
                subAnimation.initialTick();
            } else
                childStructure.transferChildrenToAnimation(entity);
        }
    }
    
    public void changeToBlockForm() throws LittleActionException {
        if (!isAnimated() || !isStillAvailable())
            return;
        
        checkConnections();
        LittleStructureRelationCache cache = new LittleStructureRelationCache(this);
        
        LittleAnimationEntity entity = getAnimationEntity();
        var previous = entity.getStructure();
        Level level = entity.level();
        
        BlockPos pos = getStructurePos();
        Placement placement = new Placement(null, level, PlacementPreview.load(null, PlacementMode.ALL, getAbsolutePreviewsSameLevelOnly(pos))).setPlaySounds(
            playSoundWhenChangingState());
        LittleUpdateCollector collector = new LittleUpdateCollector();
        PlacementResult result = placement.place();
        
        if (result == null)
            throw new NotEnoughSpaceForStructureException();
        
        LittleTiles.NETWORK.sendToClientTracking(new StructureEntityToBlockPacket(entity), entity);
        
        if (level instanceof ServerLevel s)
            result.broadcastChangesImmediately(s);
        else if (level instanceof LittleAnimationLevel sub && sub.getHolder() instanceof LittleAnimationEntity parent)
            // Send replacement tiles before removing the child, rather than waiting for the parent's next tick.
            LittleTiles.NETWORK.sendToClientTracking(new LittleAnimationBlocksPacket(parent, result.blocks.stream().map(LittleBlockChange::new).toList()), parent);
        
        result.parentStructure.transferChildrenFromAnimation(level);
        if (getParent() != null)
            result.parentStructure.updateConnectionToParent(getParent());
        
        transferOverFormChange(result.parentStructure);
        
        removeStructureSameLevelWithoutCheck(collector);
        LittleTilesServer.NEIGHBOR.schedule(collector);
        
        entity.setRemoved(RemovalReason.KILLED);
        
        cache.forEachSameLevel(previous, (old, current) -> {
            if (old.isQueuedForNextTick())
                current.queueForNextTick();
        });
    }
    
    protected void transferChildrenFromAnimation(Level level) throws CorruptedConnectionException, NotYetConnectedException {
        for (StructureChildConnection child : children.all()) {
            LittleStructure childStructure = child.getStructure();
            if (child.isLinkToAnotherWorld()) {
                LittleAnimationEntity subAnimation = childStructure.getAnimationEntity();
                LittleLevelTransitionManager.moveTo(subAnimation, level);
                subAnimation.initialTick();
            } else
                childStructure.transferChildrenFromAnimation(level);
        }
    }
    
    public boolean entityNoClip() {
        return false;
    }
    
    // ================Signal================
    
    public Iterable<ISignalStructureComponent> inputs() {
        return new IterableIterator<ISignalStructureComponent>() {
            
            Iterator<StructureChildConnection> iterator = children.all().iterator();
            ISignalStructureComponent next;
            
            @Override
            public boolean hasNext() {
                if (next == null) {
                    while (iterator.hasNext()) {
                        StructureChildConnection connection = iterator.next();
                        try {
                            if (connection.getStructure() instanceof ISignalStructureComponent && ((ISignalStructureComponent) connection.getStructure())
                                    .getComponentType() == SignalComponentType.INPUT) {
                                next = (ISignalStructureComponent) connection.getStructure();
                                break;
                            }
                        } catch (CorruptedConnectionException | NotYetConnectedException e) {}
                    }
                }
                return next != null;
            }
            
            @Override
            public ISignalStructureComponent next() {
                ISignalStructureComponent result = next;
                next = null;
                return result;
            }
        };
    }
    
    public Iterable<ISignalStructureComponent> outputs() {
        return new IterableIterator<ISignalStructureComponent>() {
            
            Iterator<StructureChildConnection> iterator = children.all().iterator();
            ISignalStructureComponent next;
            
            @Override
            public boolean hasNext() {
                if (next == null) {
                    while (iterator.hasNext()) {
                        StructureChildConnection connection = iterator.next();
                        try {
                            if (connection.getStructure() instanceof ISignalStructureComponent && ((ISignalStructureComponent) connection.getStructure())
                                    .getComponentType() == SignalComponentType.OUTPUT) {
                                next = (ISignalStructureComponent) connection.getStructure();
                                break;
                            }
                        } catch (CorruptedConnectionException | NotYetConnectedException e) {}
                    }
                }
                return next != null;
            }
            
            @Override
            public ISignalStructureComponent next() {
                ISignalStructureComponent result = next;
                next = null;
                return result;
            }
        };
    }
    
    @Override
    public void notifyChange() {
        if (hasParent())
            try {
                getParent().getStructure().processSignalChanges();
                return;
            } catch (CorruptedConnectionException | NotYetConnectedException e) {}
        processSignalChanges();
    }
    
    /** called after outputs have been processed and before children are notified */
    protected void processSignalChangesInternal() {}
    
    protected void processSignalChanges() {
        if (externalHandler != null && !externalHandler.isEmpty())
            for (SignalExternalOutputHandler handler : externalHandler.values())
                handler.update();
        if (outputs != null)
            for (int i = 0; i < outputs.length; i++)
                outputs[i].update();
            
        processSignalChangesInternal();
        for (StructureChildConnection child : children.all())
            try {
                child.getStructure().processSignalChanges();
            } catch (CorruptedConnectionException | NotYetConnectedException e) {}
    }
    
    @Override
    public boolean isStillAvailable() {
        if (mainBlock == null || mainBlock.isRemoved())
            return false;
        BETiles be = mainBlock.getBE();
        if (be == null || be.isRemoved() || be.unloaded())
            return false;
        Level level = mainBlock.getLevel();
        while (level instanceof LittleSubLevel sub) {
            Entity holder = sub.getHolder();
            if (holder == null || holder.isRemoved())
                return false;
            level = sub.getParent();
        }
        return level != null;
    }
    
    public void markDirty() {
        getStructureLevel().blockEntityChanged(mainBlock.getPos());
    }
    
    @Override
    public boolean hasChanged() {
        return signalChanged;
    }
    
    @Override
    public void markChanged() {
        signalChanged = true;
    }
    
    @Override
    public void markUnchanged() {
        signalChanged = false;
    }
    
    public void changed(ISignalComponent changed) {
        schedule();
    }
    
    public InternalSignalInput getInput(int id) {
        if (inputs != null && id < inputs.length)
            return inputs[id];
        return null;
    }
    
    public int internalInputCount() {
        return inputs == null ? 0 : inputs.length;
    }
    
    public InternalSignalOutput getOutput(int id) {
        if (outputs != null && id < outputs.length)
            return outputs[id];
        return null;
    }
    
    public int internalOutputCount() {
        return outputs == null ? 0 : outputs.length;
    }
    
    public SignalExternalOutputHandler getExternalOutput(int index) {
        if (externalHandler == null)
            return null;
        return externalHandler.get(index);
    }
    
    public boolean tryGetExternalOutput(int index, Consumer<SignalExternalOutputHandler> consumer) {
        if (externalHandler != null) {
            var output = externalHandler.get(index);
            if (output != null) {
                consumer.accept(output);
                return true;
            }
        }
        return false;
    }
    
    public boolean hasExternalOutputs() {
        return externalHandler != null && !externalHandler.isEmpty();
    }
    
    public Iterable<SignalExternalOutputHandler> externalOutputs() {
        return externalHandler.values();
    }
    
    public void setExternalOutputs(Int2ObjectMap<SignalExternalOutputHandler> handlers) {
        this.externalHandler = handlers;
    }
    
    public void performInternalOutputChange(InternalSignalOutput output) {}
    
    public void receiveInternalOutputChange(InternalSignalOutput output) {}
    
    @Override
    public SignalContext getNestedSignalContext(int child) throws CorruptedConnectionException, NotYetConnectedException {
        return children.getChild(child).getStructure();
    }
    
    @Override
    public boolean hasSignalContextParent() {
        return getParent() != null;
    }
    
    @Override
    public SignalContext getParentSignalContext() throws CorruptedConnectionException, NotYetConnectedException {
        return getParent().getStructure();
    }
    
    @Override
    public ISignalComponent getInput(int id, boolean external) {
        if (external) {
            try {
                LittleStructure child = children.getChild(id).getStructure();
                if (child instanceof ISignalStructureComponent c && c.getComponentType() == SignalComponentType.INPUT)
                    return c;
            } catch (CorruptedConnectionException | NotYetConnectedException e) {}
            return null;
        }
        
        if (id >= 0)
            return getInput(id);
        return null;
    }
    
    @Override
    public ISignalComponent getOutput(int id, boolean external) {
        if (external) {
            try {
                LittleStructure child = children.getChild(id).getStructure();
                if (child instanceof ISignalStructureComponent c && c.getComponentType() == SignalComponentType.OUTPUT)
                    return c;
            } catch (CorruptedConnectionException | NotYetConnectedException e) {}
            return null;
        }
        
        if (id >= 0)
            return getOutput(id);
        return null;
    }
    
    // ====================Previews====================
    
    public LittleGroupAbsolute getAbsolutePreviews(BlockPos pos) throws CorruptedConnectionException, NotYetConnectedException {
        return new LittleGroupAbsolute(pos, getPreviews(pos));
    }
    
    public LittleGroup getPreviews(BlockPos pos) throws CorruptedConnectionException, NotYetConnectedException {
        CompoundTag structureNBT = new CompoundTag();
        HolderLookup.Provider provider = getStructureLevel().registryAccess();
        this.savePreview(structureNBT, provider, pos);
        
        List<LittleGroup> childrenGroup = new ArrayList<>();
        for (StructureChildConnection child : children.children())
            childrenGroup.add(child.getStructure().getPreviews(pos));
        
        LittleGroup previews = new LittleGroup(structureNBT, childrenGroup);
        
        for (Pair<IStructureParentCollection, LittleTile> pair : tiles())
            LittleGroupAbsolute.add(previews, pos, pair.key, pair.value);
        
        for (Entry<String, StructureChildConnection> entry : children.extensionEntries())
            previews.children.addExtension(entry.getKey(), entry.getValue().getStructure().getPreviews(pos));
        
        previews.convertToSmallest();
        return previews;
    }
    
    public LittleGroupAbsolute getAbsolutePreviewsSameLevelOnly(BlockPos pos) throws CorruptedConnectionException, NotYetConnectedException {
        return new LittleGroupAbsolute(pos, getPreviewsSameLevelOnly(pos));
    }
    
    public LittleGroup getPreviewsSameLevelOnly(BlockPos pos) throws CorruptedConnectionException, NotYetConnectedException {
        CompoundTag structureNBT = new CompoundTag();
        HolderLookup.Provider provider = getStructureLevel().registryAccess();
        this.savePreview(structureNBT, provider, pos);
        
        List<LittleGroup> childrenGroup = new ArrayList<>();
        for (StructureChildConnection child : children.children())
            if (child.isLinkToAnotherWorld())
                childrenGroup.add(new LittleGroupHolder(child.getStructure()));
            else
                childrenGroup.add(child.getStructure().getPreviewsSameLevelOnly(pos));
            
        LittleGroup previews = new LittleGroup(structureNBT, childrenGroup);
        
        for (Pair<IStructureParentCollection, LittleTile> pair : tiles())
            LittleGroupAbsolute.add(previews, pos, pair.key, pair.value);
        
        for (Entry<String, StructureChildConnection> entry : children.extensionEntries())
            if (entry.getValue().isLinkToAnotherWorld())
                previews.children.addExtension(entry.getKey(), new LittleGroupHolder(entry.getValue().getStructure()));
            else
                previews.children.addExtension(entry.getKey(), entry.getValue().getStructure().getPreviewsSameLevelOnly(pos));
            
        previews.convertToSmallest();
        return previews;
    }
    
    public MutableBlockPos getMinPos(MutableBlockPos pos) throws CorruptedConnectionException, NotYetConnectedException {
        for (BlockPos tePos : positions())
            pos.set(Math.min(pos.getX(), tePos.getX()), Math.min(pos.getY(), tePos.getY()), Math.min(pos.getZ(), tePos.getZ()));
        
        for (StructureChildConnection child : children.all())
            child.getStructure().getMinPos(pos);
        
        return pos;
    }
    
    // ====================Helpers====================
    
    public SurroundingBox getSurroundingBox() throws CorruptedConnectionException, NotYetConnectedException {
        SurroundingBox box = new SurroundingBox(true, getStructureLevel());
        box.add(mainBlock);
        for (StructureBlockConnector block : blocks)
            box.add(block.getList());
        return box;
    }
    
    public double getPercentVolume() throws CorruptedConnectionException, NotYetConnectedException {
        return getSurroundingBox().getPercentVolume();
    }
    
    public Vec3d getHighestCenterVec() throws CorruptedConnectionException, NotYetConnectedException {
        return getSurroundingBox().getHighestCenterVec();
    }
    
    public LittleVecAbsolute getHighestCenterPoint() throws CorruptedConnectionException, NotYetConnectedException {
        return getSurroundingBox().getHighestCenterPoint();
    }
    
    // ====================Packets====================
    
    public void updateStructure() {
        updateStructure(false);
    }
    
    public void updateStructure(boolean notifyNeighbours) {
        if (getStructureLevel() == null || isClient())
            return;
        markDirty();
        LittleTiles.TICKERS.markUpdate(this, notifyNeighbours);
    }
    
    public CreativePacket generateUpdatePacket(boolean notifyNeighbours) {
        CompoundTag nbt = new CompoundTag();
        HolderLookup.Provider provider = getStructureLevel().registryAccess();
        save(nbt, provider);
        return new StructureUpdate(getStructureLocation(), nbt, notifyNeighbours);
    }
    
    public void broadcastPacket(CreativePacket packet) {
        LittleTiles.NETWORK.sendToClient(packet, getStructureLevel(), getStructurePos());
    }
    
    // ====================Extra====================
    
    public boolean shouldForceDrop() {
        if (forceDrop())
            return true;
        for (StructureChildConnection c : children.all())
            try {
                if (c.getStructure().shouldForceDrop())
                    return true;
            } catch (CorruptedConnectionException | NotYetConnectedException e) {}
        return false;
    }
    
    protected boolean forceDrop() {
        return false;
    }
    
    public ItemStack getStructureDrop() throws CorruptedConnectionException, NotYetConnectedException {
        if (hasParent())
            return findTopStructure().getStructureDrop();
        
        checkConnections();
        BlockPos pos = getMinPos(getStructurePos().mutable());
        
        ItemStack stack = new ItemStack(LittleTilesRegistry.ITEM_TILES.value());
        ILittleTool.setData(stack, LittleGroup.save(getPreviews(pos)));
        
        if (name != null)
            stack.set(DataComponents.ITEM_NAME, Component.literal(name));
        return stack;
    }
    
    public boolean canInteract() {
        return false;
    }
    
    public InteractionResult use(Level level, LittleTileContext context, BlockPos pos, Player player, BlockHitResult result) {
        return InteractionResult.PASS;
    }
    
    public boolean isBed(LivingEntity player) {
        return false;
    }
    
    public Direction getBedDirection() {
        return null;
    }
    
    public void onEntityCollidedWithBlock(Level level, IStructureParentCollection parent, BlockPos pos, Entity entityIn) {}
    
    public int getLightValue(BlockPos pos) {
        return 0;
    }
    
    public float getExplosionResistance() {
        return 0;
    }
    
    public Container getInventory() {
        return null;
    }
    
    public boolean wrenchInteract(Player player) {
        return false;
    }
    
    // ====================Active====================
    
    public boolean hasStructureColor() {
        return false;
    }
    
    public int getStructureColor() {
        return -1;
    }
    
    public int getDefaultColor() {
        return -1;
    }
    
    public void paint(int color) {}
    
    public void tick() {}
    
    public boolean isQueuedForNextTick() {
        return queuedForNextTick;
    }
    
    /** only server side **/
    public void queueForNextTick() {
        if (queuedForNextTick)
            return;
        queuedForNextTick = true;
        LittleTiles.TICKERS.queueNexTick(this);
    }
    
    public void clearNextTick() {
        queuedForNextTick = false;
    }
    
    /** only server side **/
    public boolean queuedTick() {
        return false;
    }
    
    @OnlyIn(Dist.CLIENT)
    public void renderTick(PoseStack pose, MultiBufferSource buffer, BlockPos pos, float partialTickTime) {}
    
    @OnlyIn(Dist.CLIENT)
    public double getMaxRenderDistance() {
        return 0;
    }
    
    @OnlyIn(Dist.CLIENT)
    public AABB getRenderBoundingBox() {
        return null;
    }
    
    @OnlyIn(Dist.CLIENT)
    public void getRenderingBoxes(BlockPos pos, ChunkLayerMapList<LittleRenderBox> boxes) {}
    
    public void collectExtraBoxes(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context, List<ABB> boxes) {}
    
    public void neighbourChanged() {}
    
    // ====================Mods====================
    
    @Deprecated
    public void mirrorForWarpDrive(LittleGrid context, Axis axis) {
        List<StructureBlockConnector> newBlocks = new ArrayList<>(blocks.size());
        for (StructureBlockConnector block : blocks)
            newBlocks.add(new StructureBlockConnector(this, axis.mirror(block.pos)));
        
        blocks.clear();
        blocks.addAll(newBlocks);
        
        for (StructureDirectionalField relative : type.directional)
            relative.set(this, relative.transform(relative.get(this), context, axis.getMatrix(), context.rotationCenter));
    }
    
    @Deprecated
    public void rotateForWarpDrive(LittleGrid context, Rotation rotation, int steps) {
        List<StructureBlockConnector> newBlocks = new ArrayList<>(blocks.size());
        for (StructureBlockConnector block : blocks) {
            BlockPos pos = block.pos;
            for (int rotationStep = 0; rotationStep < steps; rotationStep++)
                pos = rotation.transform(pos);
            newBlocks.add(new StructureBlockConnector(this, pos));
        }
        
        blocks.clear();
        blocks.addAll(newBlocks);
        
        for (StructureDirectionalField relative : type.directional)
            relative.set(this, relative.transform(relative.get(this), context, rotation.getMatrix(), context.rotationCenter));
    }
    
    // ====================WRENCH====================
    
    public boolean hasWrenchInfo() {
        if (inputs != null && inputs.length > 0)
            return true;
        if (outputs != null && outputs.length > 0)
            return true;
        return false;
    }
    
    public List<Component> wrenchInfo() {
        List<Component> infos = new ArrayList<>();
        if (name != null && !name.isBlank())
            infos.add(Component.literal(name));
        if (inputs != null)
            for (int i = 0; i < inputs.length; i++)
                infos.add(Component.literal("a" + i + ":" + inputs[i].getState().print(inputs[i].getBandwidth())));
        if (outputs != null)
            for (int i = 0; i < outputs.length; i++)
                infos.add(Component.literal("b" + i + ":" + outputs[i].getState().print(outputs[i].getBandwidth())));
        return infos;
    }
    
    public String info() {
        List<String> infos = new ArrayList<>();
        if (inputs != null)
            for (int i = 0; i < inputs.length; i++)
                infos.add("a" + i + ":" + inputs[i].getState().print(inputs[i].getBandwidth()));
        for (ISignalStructureComponent component : inputs())
            try {
                infos.add("i" + component.getId() + ":" + component.getState().print(component.getBandwidth()));
            } catch (CorruptedConnectionException | NotYetConnectedException e) {
                infos.add("i" + component.getId() + ":broken");
            }
        if (outputs != null)
            for (int i = 0; i < outputs.length; i++)
                infos.add("b" + i + ":" + outputs[i].getState().print(outputs[i].getBandwidth()));
        for (ISignalStructureComponent component : outputs())
            try {
                infos.add("o" + component.getId() + ":" + component.getState().print(component.getBandwidth()));
            } catch (CorruptedConnectionException | NotYetConnectedException e) {
                infos.add("o" + component.getId() + ":broken");
            }
        return String.join(",", infos);
    }
    
    // ====================EXTRA====================
    
    public void playSound(SoundEvent event) {
        playSound(event, SoundSource.BLOCKS, 1, 1);
    }
    
    public void playSound(SoundEvent event, SoundSource source) {
        playSound(event, source, 1, 1);
    }
    
    public void playSound(SoundEvent event, SoundSource source, float volume, float pitch) {
        getStructureLevel().playSound(null, getStructurePos(), event, source, volume, pitch);
    }
    
}
